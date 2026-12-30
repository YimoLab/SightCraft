package com.sightcraft.app

import android.app.Application
import android.os.Process
import com.sightcraft.app.analytics.Analytics
import com.sightcraft.core.overlay.OverlayExitReason
import com.sightcraft.core.overlay.OverlayGuard
import com.sightcraft.core.overlay.OverlayRuntime
import com.sightcraft.core.overlay.OverlayService
import kotlin.system.exitProcess

class SightCraftApplication : Application() {

    /** 应用级依赖容器（手动 DI：单人项目不引入 Hilt，构建更简单、可预测）。 */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        installOverlayCrashRecorder()
    }

    /**
     * M4-04 崩溃记录器（FR-05-05）：未捕获异常发生时，若悬浮服务正在运行（或服务实例存在），
     * 同步写入原因码 [OverlayExitReason.CRASH]（含形状，供系统重建后的自重启限频与「一键重启」展示）并记录
     * `overlay_crash` 埋点；随后交还给原处理器（保持系统默认的崩溃处理行为不变）。
     */
    private fun installOverlayCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { recordOverlayCrashIfRunning() }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    private fun recordOverlayCrashIfRunning() {
        val status = OverlayRuntime.status.value
        if (!status.running && OverlayService.activeInstance == null) return
        val shape = status.content?.shape?.wireName
        OverlayGuard(this).recordExit(OverlayExitReason.CRASH, shape)
        Analytics.record(
            Analytics.EVENT_OVERLAY_CRASH,
            mapOf(
                Analytics.PARAM_ERROR_CODE to OverlayExitReason.CRASH.code,
                Analytics.PARAM_PRESET_SHAPE to (shape ?: "unknown"),
            ),
        )
    }
}
