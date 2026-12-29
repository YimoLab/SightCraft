package com.sightcraft.core.model

import kotlinx.serialization.Serializable

/**
 * 悬浮层运行状态（PRD 8.3）。全部字段可在进程重启后恢复；服务是否在运行由系统状态决定，不持久化。
 *
 * @property enabled 准星是否开启（对应「显示准星」开关、一键开关、通知栏开关）
 * @property activePresetId 当前生效预设的 id；null 表示尚未选择
 * @property offsetXRatio 准星相对屏幕中心的横向偏移，按「相对屏幕最短边的比例」存储（PRD 5.1.2）
 * @property offsetYRatio 准星相对屏幕中心的纵向偏移，同上
 * @property ballX 悬浮小窗中心相对屏幕中心的横向偏移比例（按最短边，M2-01；吸边后同样按比例记忆）
 * @property ballY 悬浮小窗中心相对屏幕中心的纵向偏移比例，同上
 * @property ballVisible 悬浮小窗是否显示（关闭后仅保留通知栏入口，FR-02-01）
 */
@Serializable
data class OverlayState(
    val enabled: Boolean = false,
    val activePresetId: String? = null,
    val offsetXRatio: Float = 0f,
    val offsetYRatio: Float = 0f,
    val ballX: Float = DEFAULT_BALL_X,
    val ballY: Float = DEFAULT_BALL_Y,
    val ballVisible: Boolean = true,
) {
    companion object {
        /** 小窗默认位置：右上（对应 design/quick-controls.html 初始 `right: 18px / top: 16px`）。 */
        const val DEFAULT_BALL_X = 0.38f
        const val DEFAULT_BALL_Y = -0.96f
    }
}
