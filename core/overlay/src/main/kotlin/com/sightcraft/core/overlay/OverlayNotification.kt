package com.sightcraft.core.overlay

/**
 * 通知栏常驻通知的文案与「下一套预设」计算（M2-03，PRD FR-02-05，D9）。
 *
 * 纯函数，便于单测：标题展示「当前准星名 · 开关状态」，正文随准星显隐 / 锁屏暂停变化；
 * 「下一套」在「我的预设」里按展示顺序循环（当前生效的是官方模板或已不在列表时从第一套开始）。
 */
object OverlayNotification {

    const val DEFAULT_PRESET_NAME = "当前准星"

    const val ACTION_TOGGLE_LABEL_ON = "关闭准星"
    const val ACTION_TOGGLE_LABEL_OFF = "开启准星"
    const val ACTION_NEXT_LABEL = "下一套"
    const val ACTION_OPEN_APP_LABEL = "打开 App"

    /** 关闭「常驻通知」快捷控制（M5-04 设置页 `AppSettings.notificationEnabled = false`）后的精简通知文案。 */
    const val MINIMAL_TITLE = "准星运行中"
    const val MINIMAL_BODY = "通知栏快捷控制已关闭 · 可在 App 设置中重新开启"

    /** 通知标题与正文（[OverlayNotification.text] 的返回值）。 */
    data class NotificationText(val title: String, val body: String)

    /**
     * 通知标题 / 正文：快捷控制开启时随预设名与准星显隐变化；关闭时只保留前台服务必需的精简文案
     * （不展示预设状态，也不提示通知栏操作）。动作按钮是否显示由服务按同一开关决定。
     */
    fun text(presetName: String, reticleVisible: Boolean, paused: Boolean, controlsEnabled: Boolean): NotificationText =
        if (controlsEnabled) {
            NotificationText(title(presetName, reticleVisible), body(reticleVisible, paused))
        } else {
            NotificationText(MINIMAL_TITLE, MINIMAL_BODY)
        }

    /** 当前准星展示名：优先当前生效预设名称（含官方模板），其次可切换列表，最后兜底。 */
    fun displayName(feed: OverlayPresetFeed): String =
        feed.activePresetName?.takeIf { it.isNotBlank() }
            ?: feed.presets.firstOrNull { it.id == feed.activePresetId }?.name
            ?: feed.presets.firstOrNull()?.name
            ?: DEFAULT_PRESET_NAME

    /** 通知标题：「预设名 · 运行中 / 已关闭」。 */
    fun title(presetName: String, reticleVisible: Boolean): String =
        "$presetName · ${if (reticleVisible) "运行中" else "已关闭"}"

    /** 通知正文（开关状态 + 下一步提示；锁屏暂停时说明暂停原因）。 */
    fun body(reticleVisible: Boolean, paused: Boolean): String = when {
        paused -> "已暂停（锁屏中）· 亮屏后自动恢复"
        reticleVisible -> "准星显示中 · 可在此开关或切换下一套"
        else -> "准星已关闭 · 悬浮小窗与通知仍可控制"
    }

    /** 「开关」按钮文案：准星显示中显示「关闭准星」，隐藏中显示「开启准星」。 */
    fun toggleActionLabel(reticleVisible: Boolean): String =
        if (reticleVisible) ACTION_TOGGLE_LABEL_ON else ACTION_TOGGLE_LABEL_OFF

    /** 下一套预设：按 [presets] 顺序取 [activePresetId] 的下一项并循环；列表为空返回 null。 */
    fun nextPreset(presets: List<OverlayPreset>, activePresetId: String?): OverlayPreset? {
        if (presets.isEmpty()) return null
        val current = presets.indexOfFirst { it.id == activePresetId }
        return presets[(current + 1) % presets.size]
    }
}
