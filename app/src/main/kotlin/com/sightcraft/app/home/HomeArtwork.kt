package com.sightcraft.app.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * 首页与准星库共用的装饰性画稿（M0-03 起；W8 / M5-01、M5-02 复用）：
 * 品牌标、Hero 光学测试台仪器参考线、准星卡片画布背景。
 *
 * 注意：Hero 测试台中央的准星与精选模板 / 准星库卡片里的准星已改为 [ReticleFitCanvas]（真实渲染器几何，
 * 即悬浮准星的实际样式），本文件只保留不带准星的「仪器」与「画布」装饰。
 */

/** 品牌标（home.html `.brand__mark`，viewBox 0 0 36 36）。 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFFF6A1F),
) {
    Canvas(modifier = modifier) {
        val k = size.minDimension / 36f
        val ox = (size.width - 36f * k) / 2f
        val oy = (size.height - 36f * k) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val center = p(18f, 18f)
        val sw = 2.4f * k
        drawCircle(color = color, radius = 10.5f * k, center = center, style = Stroke(width = sw))
        drawCircle(color = color, radius = 3f * k, center = center)
        drawLine(color, p(18f, 2.5f), p(18f, 7.5f), sw, StrokeCap.Round)
        drawLine(color, p(18f, 28.5f), p(18f, 33.5f), sw, StrokeCap.Round)
        drawLine(color, p(2.5f, 18f), p(7.5f, 18f), sw, StrokeCap.Round)
        drawLine(color, p(28.5f, 18f), p(33.5f, 18f), sw, StrokeCap.Round)
    }
}

/**
 * Hero 光学测试台仪器参考线（home.html `.hero__stage svg` 去掉准星后的部分，viewBox 0 0 224 168）：
 * 参考十字线 + 虚线圆 r64 + 四向刻度。准星本身由 [HeroStage] 用 [ReticleFitCanvas] 实时绘制。
 */
@Composable
fun HeroStageInstrument(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val k = min(size.width / 224f, size.height / 168f)
        val ox = (size.width - 224f * k) / 2f
        val oy = (size.height - 168f * k) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val center = p(112f, 84f)

        // 仪器参考线 rgba(255,255,255,.16)
        val ref = Color(0x29FFFFFF)
        drawLine(ref, p(14f, 84f), p(210f, 84f), 1f * k)
        drawLine(ref, p(112f, 10f), p(112f, 158f), 1f * k)
        drawCircle(
            color = ref,
            radius = 64f * k,
            center = center,
            style = Stroke(width = 1f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f * k, 7f * k), 0f)),
        )
        // 四向刻度 rgba(255,255,255,.45)
        val tick = Color(0x73FFFFFF)
        val tickWidth = 1.4f * k
        drawLine(tick, p(112f, 15f), p(112f, 21f), tickWidth, StrokeCap.Round)
        drawLine(tick, p(112f, 147f), p(112f, 153f), tickWidth, StrokeCap.Round)
        drawLine(tick, p(43f, 84f), p(49f, 84f), tickWidth, StrokeCap.Round)
        drawLine(tick, p(175f, 84f), p(181f, 84f), tickWidth, StrokeCap.Round)
    }
}

/** Hero 测试台四角取景框（home.html `.corner--*`：14×14dp，1.5dp 线，rgba(255,255,255,.22)，外角圆角 3dp）。 */
@Composable
fun HeroStageCorners(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val len = 14.dp.toPx()
        val strokeWidth = 1.5.dp.toPx()
        val radius = 3.dp.toPx()
        val color = Color(0x38FFFFFF)
        val left = 4.dp.toPx()
        val right = size.width - 4.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 8.dp.toPx()

        fun bracket(x: Float, y: Float, dirX: Float, dirY: Float) {
            val path = Path().apply {
                moveTo(x + dirX * len, y)
                lineTo(x + dirX * radius, y)
                quadraticTo(x, y, x, y + dirY * radius)
                lineTo(x, y + dirY * len)
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt, join = StrokeJoin.Round),
            )
        }
        bracket(left, top, 1f, 1f)
        bracket(right, top, -1f, 1f)
        bracket(left, bottom, 1f, -1f)
        bracket(right, bottom, -1f, -1f)
    }
}

/**
 * 准星卡片画布背景（home `.feat__canvas` / presets `.pcard__canvas` / templates `.tcard__canvas` 同构）：
 * 径向深蓝底（#101C2D → #080D16 68% → #05080E）+ 网格（白 4.5%）+ 径向渐隐遮罩。
 *
 * @param gridStep 网格间距（首页 22dp / 预设卡 22dp / 模板卡 21dp）
 */
fun Modifier.reticleCanvasBackdrop(
    gridStep: Dp = 22.dp,
    gridAlpha: Float = 0.045f,
): Modifier = drawBehind {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = max(size.width * 0.82f, size.height * 0.9f)
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0xFF101C2D),
                0.68f to Color(0xFF080D16),
                1f to Color(0xFF05080E),
            ),
            center = center,
            radius = radius,
        ),
    )
    val grid = Color.White.copy(alpha = gridAlpha)
    val step = gridStep.toPx()
    val lineWidth = 1.dp.toPx()
    var x = 0f
    while (x <= size.width) {
        drawLine(grid, Offset(x, 0f), Offset(x, size.height), lineWidth)
        x += step
    }
    var y = 0f
    while (y <= size.height) {
        drawLine(grid, Offset(0f, y), Offset(size.width, y), lineWidth)
        y += step
    }
    // 遮罩：中心透明 → 边缘渐变回底色（等效 mask-image: radial-gradient(70% 80%, #000, transparent)）
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0.45f to Color.Transparent,
                1f to Color(0xFF05080E),
            ),
            center = center,
            radius = max(size.width, size.height) * 0.72f,
        ),
    )
}
