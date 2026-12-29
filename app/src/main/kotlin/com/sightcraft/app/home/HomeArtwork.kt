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
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * 首页原型的装饰性画稿（M0-03）：逐坐标复刻 `design/home.html` 的内联 SVG，
 * 包括品牌标、Hero 光学测试台仪器、精选模板卡片画稿。
 * 这些是设计稿里的「示意插画」，与 [ReticleCanvas]（真实渲染器几何）区分开。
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
 * Hero 光学测试台插画（home.html `.hero__stage svg`，viewBox 0 0 224 168）：
 * 参考十字线 + 虚线圆 r64 + 四刻度 + 红点圈（环 r44 / 粗 5.6 / 黑描边 8.5 + 黑底点 r11 / 红点 r8.2 / 高光 r2.2）。
 */
@Composable
fun HeroStageIllustration(modifier: Modifier = Modifier) {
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

        // 红色柔光：近似 design 的 drop-shadow(0 0 10px rgba(255,59,48,.65))，用径向渐变描边避免色阶断层
        val glowRadius = 58f * k
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.72f to Color.Transparent,
                    0.80f to Color(0x33FF3B30),
                    0.85f to Color(0x4DFF3B30),
                    0.91f to Color(0x21FF6A5E),
                    1f to Color.Transparent,
                ),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
            style = Stroke(width = 30f * k),
        )

        // 红点圈 18dp / 粗 3 / 描边 1（插画比例）
        drawCircle(Color.Black, radius = 44f * k, center = center, style = Stroke(width = 8.5f * k))
        drawCircle(Color(0xFFFF3B30), radius = 44f * k, center = center, style = Stroke(width = 5.6f * k))
        drawCircle(Color.Black, radius = 11f * k, center = center)
        drawCircle(Color(0xFFFF3B30), radius = 8.2f * k, center = center)
        drawCircle(Color(0xFFFF8A80).copy(alpha = 0.9f), radius = 2.2f * k, center = center)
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
 * 精选模板卡片画布背景（home.html `.feat__canvas`）：
 * 径向底 #101D2E → #070C14（75%）+ 22dp 网格（白 4%）+ 径向渐隐遮罩。
 */
fun Modifier.featCanvasBackdrop(): Modifier = drawBehind {
    val center = Offset(size.width / 2f, size.height / 2f)
    val radius = max(size.width * 0.8f, size.height * 0.9f)
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0xFF101D2E),
                0.75f to Color(0xFF070C14),
                1f to Color(0xFF070C14),
            ),
            center = center,
            radius = radius,
        ),
    )
    val grid = Color(0x0AFFFFFF)
    val step = 22.dp.toPx()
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
                1f to Color(0xFF070C14),
            ),
            center = center,
            radius = max(size.width, size.height) * 0.72f,
        ),
    )
}

/** 精选模板「极光双环」插画（home.html 卡片 1，viewBox 0 0 72 56，青色 #00E5FF）。 */
@Composable
fun FeatAuroraArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val k = min(size.width / 72f, size.height / 56f)
        val ox = (size.width - 72f * k) / 2f
        val oy = (size.height - 56f * k) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val center = p(36f, 28f)
        val cyan = Color(0xFF00E5FF)
        val black = Color.Black
        val armPairs = listOf(
            p(36f, 4f) to p(36f, 13f),
            p(36f, 43f) to p(36f, 52f),
            p(12f, 28f) to p(21f, 28f),
            p(51f, 28f) to p(60f, 28f),
        )
        // 青色柔光
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to Color(0x4D00E5FF), 0.6f to Color(0x2600E5FF), 1f to Color(0x0000E5FF)),
                center = center,
                radius = 30f * k,
            ),
            radius = 30f * k,
            center = center,
        )
        drawCircle(black, radius = 15f * k, center = center, style = Stroke(width = 5f * k))
        drawCircle(cyan, radius = 15f * k, center = center, style = Stroke(width = 2.6f * k))
        armPairs.forEach { (start, end) -> drawLine(black, start, end, 4f * k, StrokeCap.Round) }
        armPairs.forEach { (start, end) -> drawLine(cyan, start, end, 2.2f * k, StrokeCap.Round) }
        drawCircle(cyan, radius = 2f * k, center = center)
    }
}

/** 精选模板「夜航四角」插画（home.html 卡片 2，viewBox 0 0 72 56，白色，路径带 translate(0 4)）。 */
@Composable
fun FeatCornerArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val k = min(size.width / 72f, size.height / 56f)
        val ox = (size.width - 72f * k) / 2f
        val oy = (size.height - 56f * k) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
        val white = Color.White
        val strokeWidth = 2.4f * k
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to Color(0x24FFFFFF), 1f to Color(0x00FFFFFF)),
                center = p(36f, 30f),
                radius = 30f * k,
            ),
            radius = 30f * k,
            center = p(36f, 30f),
        )
        // 8 段角括号（设计稿路径 + translate(0 4)）
        val segments = listOf(
            p(20f, 26f) to p(32f, 26f),
            p(20f, 26f) to p(20f, 34f),
            p(52f, 26f) to p(40f, 26f),
            p(52f, 26f) to p(52f, 34f),
            p(20f, 38f) to p(32f, 38f),
            p(20f, 38f) to p(20f, 30f),
            p(52f, 38f) to p(40f, 38f),
            p(52f, 38f) to p(52f, 30f),
        )
        segments.forEach { (start, end) -> drawLine(white, start, end, strokeWidth, StrokeCap.Round) }
        drawCircle(white, radius = 1.6f * k, center = p(36f, 30f))
    }
}
