package com.sightcraft.core.overlay

import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.OverlayState

/**
 * 悬浮小窗（M2-01）运行时配置。
 *
 * @property visible 是否显示小窗（关闭后仅保留通知栏入口，FR-02-01）
 * @property size 三档尺寸：小 48 / 中 60 / 大 72dp（默认中，D10）
 * @property locked 固定小窗位置：锁定后触摸不触发拖动，仍会恢复静置变淡的不透明度
 * @property xRatio / yRatio 小窗中心相对屏幕中心的偏移比例（按最短边，与 [OverlayState.ballX] / [OverlayState.ballY] 一致）
 */
data class BallConfig(
    val visible: Boolean = true,
    val size: BallSize = BallSize.DEFAULT,
    val locked: Boolean = false,
    val xRatio: Float = OverlayState.DEFAULT_BALL_X,
    val yRatio: Float = OverlayState.DEFAULT_BALL_Y,
)
