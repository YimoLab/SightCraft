package com.sightcraft.core.overlay

/**
 * 悬浮小窗菜单（M2-02，FR-02-03）的预设条目：点选即切换当前准星。
 *
 * @property id 预设 id（[com.sightcraft.core.model.Preset.id]）
 * @property name 预设名称（菜单卡片与预览下方展示）
 * @property content 形状 + 参数（用于菜单内预览与切换后的实时更新）
 */
data class OverlayPreset(
    val id: String,
    val name: String,
    val content: OverlayContent,
)

/**
 * 悬浮小窗菜单里需要 App 侧落盘 / 响应的动作（M2-02）：
 * 服务本身已完成即时生效（隐藏 / 显示准星、切换预设、隐藏小窗、停止服务），
 * 事件经 [OverlayRuntime.menuEvents] 发给 App 进程内的持久化桥（[OverlayController.menuEvents]），
 * 由 App 把结果写回 DataStore（`OverlayState.enabled / activePresetId / ballVisible`）。
 */
sealed interface OverlayMenuEvent {
    /** 「显示准星」开关：false = 仅隐藏准星，悬浮小窗与前台服务保持运行；true = 重新显示。 */
    data class ReticleVisibilityChanged(val visible: Boolean) : OverlayMenuEvent

    /** 横向预设列表点选：当前预设已切换为 [presetId]。 */
    data class PresetSelected(val presetId: String) : OverlayMenuEvent

    /** 「隐藏悬浮小窗」：小窗已隐藏（服务与准星继续运行，通知入口仍在）。 */
    data object BallHidden : OverlayMenuEvent

    /** 「停止准星」：悬浮窗、小窗与常驻通知已全部停止（FR-05-06）。 */
    data object StopRequested : OverlayMenuEvent
}
