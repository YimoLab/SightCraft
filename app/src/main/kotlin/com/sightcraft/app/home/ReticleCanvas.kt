package com.sightcraft.app.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.CrosshairRenderer
import com.sightcraft.core.overlay.ReticlePrimitive
import kotlin.math.max

/** 自适应缩放预览的最小 / 默认最大缩放：小参数放大展示细节，超大参数缩小到目标直径内（不低于下限保证可见）。 */
const val RETICLE_FIT_MIN_ZOOM = 0.1f
const val RETICLE_FIT_DEFAULT_MAX_ZOOM = 3.2f

/**
 * Compose 版准星预览（M0-03 首页原型 / 后续编辑器复用）：
 * 复用 [CrosshairRenderer.computeGeometry] 的纯几何，把 [ReticlePrimitive] 映射为 DrawScope 的
 * drawCircle / drawCircle(Stroke) / drawLine，保证应用内预览与悬浮窗渲染同一套几何。
 * 画布按 dp 1:1 绘制再乘 [zoom]（默认 1×），准星居中。
 */
@Composable
fun ReticleCanvas(
    shape: ReticleShape,
    params: ReticleParams,
    modifier: Modifier = Modifier,
    zoom: Float = 1f,
) {
    val geometry = remember(shape, params) { CrosshairRenderer.computeGeometry(shape, params) }
    val fillColor = remember(params.color) {
        Color(CrosshairRenderer.colorArgb(params.color, ReticleParams.DEFAULT_COLOR))
    }
    val outlineColor = remember(params.outlineColor) {
        Color(CrosshairRenderer.colorArgb(params.outlineColor, ReticleParams.DEFAULT_OUTLINE_COLOR))
    }
    Canvas(modifier = modifier) {
        val alpha = params.alpha.coerceIn(0, 100) / 100f
        val cx = size.width / 2f
        val cy = size.height / 2f
        rotate(degrees = (params.rotation % 360).toFloat(), pivot = Offset(cx, cy)) {
            drawReticlePrimitives(geometry.outlinePrimitives, outlineColor.copy(alpha = alpha), cx, cy, zoom)
            drawReticlePrimitives(geometry.fillPrimitives, fillColor.copy(alpha = alpha), cx, cy, zoom)
        }
    }
}

/**
 * 自适应缩放预览（M5-01 首页 Hero / M5-02 准星库卡片 / M5-06 快捷控制预览用）：
 * 把准星外接框（含描边，`2 × halfExtentDp`）缩放到 [outerDiameter]，画布本身可大于目标直径（准星居中）。
 * 缩放钳制在 [RETICLE_FIT_MIN_ZOOM]..[maxZoom]，避免极小尺寸参数（如 8dp 细线）放大到失真溢出。
 */
@Composable
fun ReticleFitCanvas(
    shape: ReticleShape,
    params: ReticleParams,
    outerDiameter: Dp,
    modifier: Modifier = Modifier,
    maxZoom: Float = RETICLE_FIT_DEFAULT_MAX_ZOOM,
) {
    val geometry = remember(shape, params) { CrosshairRenderer.computeGeometry(shape, params) }
    val halfExtent = max(geometry.halfExtentDp, 0.5f)
    val zoom = (outerDiameter.value / (2f * halfExtent)).coerceIn(RETICLE_FIT_MIN_ZOOM, maxZoom)
    ReticleCanvas(shape = shape, params = params, modifier = modifier, zoom = zoom)
}

private fun DrawScope.drawReticlePrimitives(
    primitives: List<ReticlePrimitive>,
    color: Color,
    centerX: Float,
    centerY: Float,
    zoom: Float,
) {
    val pxPerDp = density * zoom
    for (primitive in primitives) {
        when (primitive) {
            is ReticlePrimitive.Dot -> drawCircle(
                color = color,
                radius = primitive.radius * pxPerDp,
                center = Offset(centerX + primitive.cx * pxPerDp, centerY + primitive.cy * pxPerDp),
            )

            is ReticlePrimitive.Ring -> drawCircle(
                color = color,
                radius = primitive.radius * pxPerDp,
                center = Offset(centerX + primitive.cx * pxPerDp, centerY + primitive.cy * pxPerDp),
                style = Stroke(width = primitive.strokeWidth * pxPerDp, cap = StrokeCap.Round),
            )

            is ReticlePrimitive.Line -> drawLine(
                color = color,
                start = Offset(centerX + primitive.x1 * pxPerDp, centerY + primitive.y1 * pxPerDp),
                end = Offset(centerX + primitive.x2 * pxPerDp, centerY + primitive.y2 * pxPerDp),
                strokeWidth = primitive.strokeWidth * pxPerDp,
                cap = StrokeCap.Round,
            )
        }
    }
}
