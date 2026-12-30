package com.sightcraft.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sightcraft.core.designsystem.theme.SightCraftTheme
import kotlin.math.roundToInt

/**
 * 参数滑杆（编辑器用，M0-03）。
 *
 * 视觉：4dp 轨道（`--surface-3`，已选段品牌色）+ 24dp 滑块（5dp 品牌色环 + `#F6F9FD` 白芯），
 * 触控高度 48dp（M5-05 起由 44dp 提升至 48dp 以满足 PRD 6.4；轨道 / 滑块视觉位置不变）；
 * 支持点按定位与横向拖动，[steps] > 0 时吸附到离散档位（两端 + 中间 steps 档）。
 * 语义：不依赖 Material Slider，颜色 / 圆角完全走设计令牌。
 */
@Composable
fun ScSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = SightCraftTheme.colors
    val range = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)

    fun snap(raw: Float): Float {
        val clamped = raw.coerceIn(valueRange.start, valueRange.endInclusive)
        if (steps <= 0) return clamped
        val step = range / (steps + 1)
        val index = ((clamped - valueRange.start) / step).roundToInt().coerceIn(0, steps + 1)
        return (valueRange.start + index * step).coerceIn(valueRange.start, valueRange.endInclusive)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    fun update(x: Float) {
                        val width = size.width.coerceAtLeast(1).toFloat()
                        val fraction = (x.coerceIn(0f, width)) / width
                        currentOnValueChange(snap(valueRange.start + fraction * range))
                    }
                    val down = awaitFirstDown(requireUnconsumed = false)
                    update(down.position.x)
                    down.consume()
                    drag(down.id) { change ->
                        update(change.position.x)
                        change.consume()
                    }
                    currentOnFinished?.invoke()
                }
            },
    ) {
        val trackHeight = 4.dp.toPx()
        val thumbRadius = 12.dp.toPx()
        val innerRadius = thumbRadius - 5.dp.toPx()
        val centerY = size.height / 2f
        val fraction = ((value - valueRange.start) / range).coerceIn(0f, 1f)
        val thumbX = thumbRadius + (size.width - thumbRadius * 2f) * fraction
        val trackTop = centerY - trackHeight / 2f
        drawRoundRect(
            color = colors.surface3,
            topLeft = Offset(0f, trackTop),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f),
        )
        if (fraction > 0f) {
            drawRoundRect(
                color = if (enabled) colors.accent else colors.subtle,
                topLeft = Offset(0f, trackTop),
                size = Size(thumbX.coerceAtLeast(trackHeight / 2f), trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f),
            )
        }
        drawCircle(color = colors.accent, radius = thumbRadius, center = Offset(thumbX, centerY))
        drawCircle(color = Color(0xFFF6F9FD), radius = innerRadius, center = Offset(thumbX, centerY))
    }
}
