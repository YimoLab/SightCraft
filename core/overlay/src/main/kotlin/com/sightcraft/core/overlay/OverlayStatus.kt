package com.sightcraft.core.overlay

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * 悬浮准星 / 悬浮小窗运行状态（M1-03 / M1-04 / M1-05 / M2-01），供首页、调试面板与后续通知 / 快捷控制页共用。
 *
 * @property running 前台服务在运行
 * @property visible 准星窗口已成功添加到 WindowManager
 * @property paused 灭屏 / 锁屏暂停中（窗口隐藏，不持有 WakeLock）
 * @property content 当前生效的形状与参数
 * @property lastError 最近一次失败原因（如悬浮窗权限被回收导致 addView 失败）；成功应用内容后清空
 * @property lastErrorCode 最近一次失败的原因码（[OverlayExitReason.code]，M4-04）；与 [lastError] 同时写入 / 清空
 * @property lastUpdatePath 最近一次参数更新的路径：`invalidate`（仅重绘）或 `updateViewLayout`（窗口尺寸 / 位置变化）
 * @property lastScheduleMs 参数变更到完成调度（invalidate / updateViewLayout 返回）的耗时（ms）
 * @property lastDrawMs 参数变更到实际完成一帧绘制（onDraw）的耗时（ms）
 * @property windowX / windowY / windowSidePx 当前准星悬浮窗在屏幕坐标中的位置与边长（px），用于自检与验收
 * @property positionAdjusting 是否处于位置调整模式（窗口临时可触摸、最小 48dp 触控区、显示虚线引导环）
 * @property offsetXRatio / offsetYRatio 当前偏移比例：拖动中实时更新，松手（或归中）时按 1dp 量化后提交
 * @property offsetCommitSeq 偏移提交序号：每次松手 / 归中 +1，UI 观察到变化后把 [offsetXRatio] / [offsetYRatio] 落盘
 * @property ballVisible 小窗窗口当前实际显示中
 * @property ballX / ballY / ballSidePx 当前小窗在屏幕坐标中的左上角与边长（px）
 * @property ballDimmed 小窗静置 3 秒后已降至 40% 不透明度
 * @property ballLocked 固定小窗位置（锁定后不可拖动）
 * @property ballDragging 小窗拖动中
 * @property ballSnapEdge 最近一次松手吸附的边缘：LEFT / RIGHT / TOP / BOTTOM；null 表示尚未吸边
 * @property ballXRatio / ballYRatio 小窗位置比例：拖动中实时更新，松手吸边量化后提交
 * @property ballCommitSeq 小窗位置提交序号：每次松手吸边 +1，UI 观察到变化后把 [ballXRatio] / [ballYRatio] 落盘
 * @property reticleVisible 准星是否可见（M2-02 小窗菜单「显示准星」开关；隐藏时服务与小窗继续运行）
 * @property menuOpen 悬浮小窗菜单当前是否展开（M2-02）
 * @property lastHeartbeatAtMs 前台服务最近一次心跳（`SystemClock.elapsedRealtime()` 时基，ms；0 = 无心跳）；
 *   服务运行期间每 [OverlayHeartbeat.INTERVAL_MS] 刷新一次，供「权限与保活自检」页「最近一次心跳」展示（M4-02，W7）
 */
data class OverlayStatus(
    val running: Boolean = false,
    val visible: Boolean = false,
    val paused: Boolean = false,
    val content: OverlayContent? = null,
    val lastError: String? = null,
    val lastErrorCode: String? = null,
    val lastUpdatePath: String? = null,
    val lastScheduleMs: Float? = null,
    val lastDrawMs: Float? = null,
    val windowX: Int = 0,
    val windowY: Int = 0,
    val windowSidePx: Int = 0,
    val positionAdjusting: Boolean = false,
    val offsetXRatio: Float = 0f,
    val offsetYRatio: Float = 0f,
    val offsetCommitSeq: Int = 0,
    val ballVisible: Boolean = false,
    val ballX: Int = 0,
    val ballY: Int = 0,
    val ballSidePx: Int = 0,
    val ballDimmed: Boolean = false,
    val ballLocked: Boolean = false,
    val ballDragging: Boolean = false,
    val ballSnapEdge: String? = null,
    val ballXRatio: Float = 0f,
    val ballYRatio: Float = 0f,
    val ballCommitSeq: Int = 0,
    val reticleVisible: Boolean = true,
    val menuOpen: Boolean = false,
    val lastHeartbeatAtMs: Long = 0L,
)

/**
 * 进程内唯一的悬浮准星状态容器：服务写、UI 读。
 * 应用与服务同进程（无 `android:process`），因此无需跨进程通信；状态不持久化，进程重启后归零（由 DataStore 恢复持久化状态）。
 */
object OverlayRuntime {

    private val _status = MutableStateFlow(OverlayStatus())

    val status: StateFlow<OverlayStatus> = _status.asStateFlow()

    /** 小窗菜单动作事件（M2-02）：服务发出，App 侧持久化桥消费（写回 DataStore）。 */
    private val _menuEvents = MutableSharedFlow<OverlayMenuEvent>(extraBufferCapacity = 16)

    val menuEvents: SharedFlow<OverlayMenuEvent> = _menuEvents.asSharedFlow()

    internal fun update(transform: (OverlayStatus) -> OverlayStatus) {
        _status.update(transform)
    }

    internal fun emitMenuEvent(event: OverlayMenuEvent) {
        _menuEvents.tryEmit(event)
    }
}
