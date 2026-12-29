package com.sightcraft.core.model

import kotlinx.serialization.Serializable

/**
 * 准星可调参数（PRD 5.1.1）。默认值与取值范围见 [ReticleParams] 常量与 [ReticleLimits]。
 * 字段名与准星码 `p` 节点前缀一致：color↔c、thickness↔t、outline↔o、outlineColor↔oc、gap↔g、alpha↔a；
 * rotation / animation 属 V1 参数，不进 v1 准星码。
 *
 * @property color 主颜色，`#RRGGBB`
 * @property size 外接尺寸 dp，默认 24，8–200
 * @property thickness 线与环宽度 dp，默认 3，1–20
 * @property outline 外描边宽度 dp，默认 1，0–6（0 = 关闭）
 * @property outlineColor 描边颜色，`#RRGGBB`，默认 `#000000`
 * @property gap 中心留空半径占比（%），默认 30，0–50
 * @property alpha 整体不透明度（%），默认 100，20–100
 * @property rotation 旋转角度（度），默认 0，0–360（V1）
 * @property animation 动态效果，默认 NONE（V1）
 */
@Serializable
data class ReticleParams(
    val color: String = DEFAULT_COLOR,
    val size: Int = DEFAULT_SIZE,
    val thickness: Int = DEFAULT_THICKNESS,
    val outline: Int = DEFAULT_OUTLINE,
    val outlineColor: String = DEFAULT_OUTLINE_COLOR,
    val gap: Int = DEFAULT_GAP,
    val alpha: Int = DEFAULT_ALPHA,
    val rotation: Int = DEFAULT_ROTATION,
    val animation: ReticleAnimation = DEFAULT_ANIMATION,
) {
    companion object {
        const val DEFAULT_COLOR = "#FF3B30"
        const val DEFAULT_SIZE = 24
        const val DEFAULT_THICKNESS = 3
        const val DEFAULT_OUTLINE = 1
        const val DEFAULT_OUTLINE_COLOR = "#000000"
        const val DEFAULT_GAP = 30
        const val DEFAULT_ALPHA = 100
        const val DEFAULT_ROTATION = 0
        val DEFAULT_ANIMATION = ReticleAnimation.NONE
    }
}
