package com.sightcraft.core.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 悬浮准星运行状态（M1-03 / M1-04），供首页开关、调试面板与后续通知 / 小窗共用。
 *
 * @property running 前台服务在运行
 * @property visible 准星窗口已成功添加到 WindowManager
 * @property paused 灭屏 / 锁屏暂停中（窗口隐藏，不持有 WakeLock）
 * @property content 当前生效的形状与参数
 * @property lastError 最近一次失败原因（如悬浮窗权限被回收导致 addView 失败）；成功应用内容后清空
 * @property lastUpdatePath 最近一次参数更新的路径：`invalidate`（仅重绘）或 `updateViewLayout`（窗口尺寸变化）
 * @property lastScheduleMs 参数变更到完成调度（invalidate / updateViewLayout 返回）的耗时（ms）
 * @property lastDrawMs 参数变更到实际完成一帧绘制（onDraw）的耗时（ms）
 * @property windowX / windowY / windowSidePx 当前悬浮窗在屏幕坐标中的位置与边长（px），用于自检与验收
 */
data class OverlayStatus(
    val running: Boolean = false,
    val visible: Boolean = false,
    val paused: Boolean = false,
    val content: OverlayContent? = null,
    val lastError: String? = null,
    val lastUpdatePath: String? = null,
    val lastScheduleMs: Float? = null,
    val lastDrawMs: Float? = null,
    val windowX: Int = 0,
    val windowY: Int = 0,
    val windowSidePx: Int = 0,
)

/**
 * 进程内唯一的悬浮准星状态容器：服务写、UI 读。
 * 应用与服务同进程（无 `android:process`），因此无需跨进程通信；状态不持久化，进程重启后归零（由 DataStore 恢复持久化状态）。
 */
object OverlayRuntime {

    private val _status = MutableStateFlow(OverlayStatus())

    val status: StateFlow<OverlayStatus> = _status.asStateFlow()

    internal fun update(transform: (OverlayStatus) -> OverlayStatus) {
        _status.update(transform)
    }
}
