package com.sightcraft.app.home

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.OverlayContent

/**
 * 首页「快捷预设」三格（PRD 附录 15.1 首装推荐参数）。
 *
 * W3 临时内置：首页开关 / 点选预设即用这里的真实形状与参数驱动悬浮准星（[com.sightcraft.core.overlay.OverlayService]）；
 * M3-01（W4）起由数据层的内置预设（[com.sightcraft.core.model.Preset] + 默认模板）接管，id 与参数保持一致。
 *
 * @property id 稳定标识（写入 `OverlayState.activePresetId`）
 * @property description Hero 卡片副标题
 */
data class QuickPreset(
    val id: String,
    val name: String,
    val description: String,
    val shape: ReticleShape,
    val params: ReticleParams,
) {
    val content: OverlayContent get() = OverlayContent(shape, params)
}

object QuickPresets {

    val items: List<QuickPreset> = listOf(
        QuickPreset(
            id = "recommend-dot-ring",
            name = "红点圈",
            description = "点 + 环 · 双端通用 · 预设 01",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(
                color = "#FF3B30",
                size = 18,
                thickness = 3,
                outline = 1,
                outlineColor = "#000000",
                gap = 30,
                alpha = 100,
            ),
        ),
        QuickPreset(
            id = "recommend-cross",
            name = "竞技十字",
            description = "十字 · 远距离对枪 · 预设 02",
            shape = ReticleShape.CROSS,
            params = ReticleParams(
                color = "#00E5FF",
                size = 28,
                thickness = 2,
                outline = 1,
                outlineColor = "#000000",
                gap = 25,
                alpha = 100,
            ),
        ),
        QuickPreset(
            id = "recommend-ring",
            name = "高对比圆环",
            description = "圆环 · 复杂场景 · 预设 03",
            shape = ReticleShape.RING,
            params = ReticleParams(
                color = "#FFFFFF",
                size = 26,
                thickness = 3,
                outline = 1,
                outlineColor = "#000000",
                gap = 20,
                alpha = 100,
            ),
        ),
    )

    /** 按 id 查预设；未命中（首次启动 / 旧 id）时回退到默认「红点圈」。 */
    fun indexOfId(id: String?): Int = items.indexOfFirst { it.id == id }.let { if (it >= 0) it else 0 }
}
