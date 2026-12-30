package com.sightcraft.app.analytics

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 埋点记录（W5，PRD 9.2）：**仅内存 + Logcat**。
 *
 * D8（是否接入本地统计 SDK / 统计口径）尚未拍板：本对象不落盘、不联网、不采集任何设备或账号信息，
 * 只保留最近 [MAX_EVENTS] 条事件供 UI / 调试面板回看，并输出 `SightCraftAnalytics` 日志。
 * 后续 D8 结论落地时只需替换 [record] 的接收端，调用点（`preset_export` 等）保持不变。
 */
object Analytics {

    private const val TAG = "SightCraftAnalytics"
    private const val MAX_EVENTS = 50

    /** 一条埋点事件。 */
    data class Event(
        val name: String,
        val params: Map<String, String>,
        val timestampMs: Long,
    )

    private val _events = MutableStateFlow<List<Event>>(emptyList())

    /** 最近事件（新的在后），仅当前进程有效。 */
    val events: StateFlow<List<Event>> = _events.asStateFlow()

    fun record(name: String, params: Map<String, String> = emptyMap()) {
        val event = Event(name = name, params = params, timestampMs = System.currentTimeMillis())
        _events.update { (it + event).takeLast(MAX_EVENTS) }
        Log.i(TAG, "event=$name params=$params")
    }

    fun clear() {
        _events.value = emptyList()
    }

    // ---- 事件名 / 参数常量（PRD 9.2） ----

    const val EVENT_PRESET_EXPORT = "preset_export"

    /** M3-05 导入准星码：method = paste / scan / album，result = ok / fail。 */
    const val EVENT_CROSSCODE_IMPORT = "crosscode_import"

    /** W7 / M4-01 应用启动：launch_type = cold / warm，first_open = true / false，version = versionName。 */
    const val EVENT_APP_OPEN = "app_open"

    /** W7 / M4-01 首启引导：step = 1..3，action = view（每屏曝光）/ next / skip。 */
    const val EVENT_ONBOARDING_STEP = "onboarding_step"

    /** W7 / M4-02 权限结果：permission = overlay / battery / notification，granted = true / false（从系统权限页返回时记录）。 */
    const val EVENT_PERMISSION_GRANT_RESULT = "permission_grant_result"

    /** M4-04 服务异常退出（崩溃记录器写入）：error_code = OverlayExitReason.code，preset_shape = 形状 wireName。 */
    const val EVENT_OVERLAY_CRASH = "overlay_crash"

    /**
     * W10 / AC-01 冷启动埋点：本次进程从启动页进入首个页面（首页 / 引导）并完成首帧合成的耗时。
     * 参数：screen = home / onboarding（[PARAM_SCREEN]），since_process_start_ms = 距进程启动毫秒数
     * （[PARAM_SINCE_PROCESS_START_MS]，`SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()`）；每进程一次。
     */
    const val EVENT_FIRST_SCREEN_READY = "first_screen_ready"
    const val PARAM_SCREEN = "screen"
    const val PARAM_SINCE_PROCESS_START_MS = "since_process_start_ms"
    const val SCREEN_HOME = "home"
    const val SCREEN_ONBOARDING = "onboarding"

    const val PARAM_ERROR_CODE = "error_code"
    const val PARAM_PRESET_SHAPE = "preset_shape"

    const val METHOD_COPY = "copy"
    const val METHOD_QR = "qr"
    const val METHOD_SHARE = "share"
    const val METHOD_PASTE = "paste"
    const val METHOD_SCAN = "scan"
    const val METHOD_ALBUM = "album"
    const val PARAM_METHOD = "method"
    const val PARAM_RESULT = "result"
    const val RESULT_OK = "ok"
    const val RESULT_FAIL = "fail"

    const val PARAM_LAUNCH_TYPE = "launch_type"
    const val LAUNCH_COLD = "cold"
    const val LAUNCH_WARM = "warm"
    const val PARAM_FIRST_OPEN = "first_open"
    const val PARAM_VERSION = "version"
    const val PARAM_STEP = "step"
    const val PARAM_ACTION = "action"
    const val ACTION_VIEW = "view"
    const val ACTION_NEXT = "next"
    const val ACTION_SKIP = "skip"
    const val PARAM_PERMISSION = "permission"
    const val PARAM_GRANTED = "granted"
    const val PERMISSION_OVERLAY = "overlay"
    const val PERMISSION_BATTERY = "battery"
    const val PERMISSION_NOTIFICATION = "notification"
}
