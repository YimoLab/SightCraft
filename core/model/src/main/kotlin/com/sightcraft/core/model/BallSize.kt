package com.sightcraft.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 悬浮小窗三档尺寸（D10 / `design/quick-controls.html` `.floatwin`）。
 *
 * 尺寸、圆角与准星预览图标均为 dp（设计稿 CSS px 1:1 对应 dp 基准）：
 * - 小 48 / 圆角 15 / 图标 23（小尺寸隐藏拖动手柄三点）
 * - 中 60 / 圆角 19 / 图标 30（默认，FC-02-02）
 * - 大 72 / 圆角 22 / 图标 38
 */
@Serializable
enum class BallSize(val sizeDp: Int, val cornerRadiusDp: Int, val iconSizeDp: Int) {
    @SerialName("small") SMALL(48, 15, 23),
    @SerialName("medium") MEDIUM(60, 19, 30),
    @SerialName("large") LARGE(72, 22, 38);

    companion object {
        val DEFAULT: BallSize = MEDIUM

        fun fromNameOrNull(name: String?): BallSize? = entries.firstOrNull { it.name == name }
    }
}
