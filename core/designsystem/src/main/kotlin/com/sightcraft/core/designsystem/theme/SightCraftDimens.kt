package com.sightcraft.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.dp

/** 圆角令牌（tokens.css `--radius-*`）。 */
object SightCraftRadius {
    val frame = 24.dp
    val card = 18.dp
    val button = 14.dp
    val chip = 10.dp
    val pill = 999.dp
}

/**
 * 间距令牌（tokens.css `--pad: 20px`、`--gap: 12px` + 4dp 栅格）。
 *
 * 说明：PRD 7.3 写「页面左右边距 16dp」，而设计稿 `tokens.css` / `home.html` 实际为 20px；
 * 按 D3「视觉以 design/ + tokens.css 为准」采用 20dp（[pad]），其余沿用 4dp 栅格。
 */
object SightCraftSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp

    /** 页面左右边距（`--pad`）。 */
    val pad = 20.dp

    /** 常规间距（`--gap`）。 */
    val gap = 12.dp
}

/** 动效令牌（tokens.css `--dur-*`、`--ease`；遵循系统「减少动画」由 Compose 动画系统处理）。 */
object SightCraftMotion {
    const val DUR_FAST_MS = 150
    const val DUR_BASE_MS = 220
    val Ease: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
}
