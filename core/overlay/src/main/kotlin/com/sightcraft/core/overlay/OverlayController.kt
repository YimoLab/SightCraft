package com.sightcraft.core.overlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.flow.StateFlow

/**
 * 悬浮准星对外的唯一入口（M1-03 / M1-04）：启动 / 停止前台服务、实时更新参数、读取运行状态。
 *
 * 由应用级容器单例持有。与 [OverlayService] 同进程：
 * - [start] 通过 `startForegroundService` 启动（首帧内容与偏移比例随 Intent 传入）；
 * - [update] 直接调用运行中的服务实例（同进程、主线程同步生效，无 Intent 排队开销，满足 ≤100ms 目标）；
 * - [stop] 通过 `stopService` 触发服务 `onDestroy` 清理窗口与通知；
 * - 权限不足时 [start] 不抛异常，服务在 `addView` 失败时写入 `status.lastError`（UI 应在调用前用 [canDrawOverlays] 引导授权）。
 */
class OverlayController(context: Context) {

    private val appContext: Context = context.applicationContext

    /** 运行状态（进程内共享，见 [OverlayRuntime]）。 */
    val status: StateFlow<OverlayStatus> = OverlayRuntime.status

    /** 是否已获得「显示在其他应用上层」权限（`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`）。 */
    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(appContext)

    /** 跳转系统「显示在其他应用上层」授权页（带包名直达本应用）。 */
    fun overlayPermissionIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${appContext.packageName}"))

    /**
     * 启动（或更新）悬浮准星。
     * @param offsetXRatio 相对屏幕最短边的横向偏移比例（来自 `OverlayState.offsetXRatio`）
     * @param offsetYRatio 相对屏幕最短边的纵向偏移比例（来自 `OverlayState.offsetYRatio`）
     */
    fun start(content: OverlayContent, offsetXRatio: Float = 0f, offsetYRatio: Float = 0f) {
        val intent = OverlayService.startIntent(appContext, content, offsetXRatio, offsetYRatio)
        appContext.startForegroundService(intent)
    }

    /**
     * 实时更新形状 / 参数（M1-04）。仅在服务运行时生效；未运行时为 no-op（返回 false）。
     * 可在任意线程调用：服务内部会切回主线程执行。
     */
    fun update(content: OverlayContent): Boolean {
        val service = OverlayService.activeInstance ?: return false
        service.applyContent(content)
        return true
    }

    /** 停止悬浮准星：移除悬浮窗并撤掉前台通知（FR-05-06 不残留）。 */
    fun stop() {
        appContext.stopService(Intent(appContext, OverlayService::class.java))
    }
}
