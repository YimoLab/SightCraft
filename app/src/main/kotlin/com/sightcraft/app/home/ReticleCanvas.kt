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
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.CrosshairRenderer
import com.sightcraft.core.overlay.ReticlePrimitive

/**
 * Compose 版准星预览（M0-03 首页原型 / 后续编辑器复用）：
 * 复用 [CrosshairRenderer.computeGeometry] 的纯几何，把 [ReticlePrimitive] 映射为 DrawScope 的
 * drawCircle / drawCircle(Stroke) / drawLine，保证应用内预览与悬浮窗渲染同一套几何。
 * 画布按 dp 1:1 绘制，准星居中。
 */
@Composable
fun ReticleCanvas(
    shape: ReticleShape,
    params: ReticleParams,
    modifier: Modifier = Modifier,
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
            drawReticlePrimitives(geometry.outlinePrimitives, outlineColor.copy(alpha = alpha), cx, cy)
            drawReticlePrimitives(geometry.fillPrimitives, fillColor.copy(alpha = alpha), cx, cy)
        }
    }
}

private fun DrawScope.drawReticlePrimitives(
    primitives: List<ReticlePrimitive>,
    color: Color,
    centerX: Float,
    centerY: Float,
) {
    val pxPerDp = density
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
