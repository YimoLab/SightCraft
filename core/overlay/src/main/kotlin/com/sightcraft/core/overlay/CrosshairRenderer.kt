package com.sightcraft.core.overlay

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 悬浮准星渲染器（M1-01，PRD 5.1.1 / 5.1.2 / 8.2）。
 *
 * 分两层：
 * 1. [computeGeometry]：纯函数，`ReticleParams` → [ReticleGeometry]（dp 坐标系，原点居中）。可在 JVM 单测中完整验证；
 * 2. [draw]：把几何按 [中心点, pxPerDp] 画到 Android [Canvas]：点用 `drawCircle`、圆环用 `drawArc`（整圆 360°）、
 *    线用 `drawLine`（圆头端点），全部 `Paint.ANTI_ALIAS_FLAG`；先画外扩描边层再画彩色层；`alpha` 作用于两层；
 *    静止状态下不持有任何动画状态，调用方按需 `invalidate`（窗口管理见 M1-02 / M1-03）。
 *
 * 几何口径（与 PRD 5.1.1 参数表一致）：
 * - `size`：准星整体外接尺寸（含描边），因此彩色层外接半宽 `E = size / 2 − outline`（下限 [MIN_HALF_DP] 防止退化）；
 *   若 `outline > size / 2 − MIN_HALF_DP`（极端参数），实际包围盒取 `E + outline`，由 [ReticleGeometry.halfExtentDp] 如实给出；
 * - `thickness`：线条 / 圆环描边宽度，钳制到 ≤ 2E（超粗时圆环退化为实心圆点）；
 * - `gap`：中心留空半径 `G = E × gap%`（0–50%），即所有线段内端（含圆头）到中心的最小空白半径；
 * - `outline`：描边层由彩色层图元外扩得到——点半径 +outline、圆环描边 +2×outline、线段描边 +2×outline（半径 / 端点不变）。
 *
 * 各形状与 `design/editor.html` 预览的对应关系（按 dp 归一化到外接尺寸后取同一结构比例）：
 * - `dot` 点：半径 E 的实心圆（由 size 驱动）；
 * - `ring` 圆环：中心线半径 E − T/2，线宽 T；过粗（半径 ≤ 0.25dp）时退化为半径 E 的实心圆；
 * - `cross` 十字：上下左右 4 臂 + 中心点；臂外端中心线 E − T/2（圆头恰好到 E），内端 G + T/2；
 * - `tee` T 形：同十字但去掉下臂；
 * - `dot_ring` 点 + 环：圆环 + 中心点，点半径 = max(1dp, 环内缘半径 × (1 − gap%) × 0.36)，与设计稿预览比例一致（约 0.19×中心线半径）；
 * - `cross_ring` 十字 + 环：环中心线 0.5536E（= 0.62/1.12）、线宽 max(1dp, 0.62T)（钳制不超出 E），
 *   4 臂线宽 0.85T，外端 E − 0.425T，内端 max(环外缘, G) + 臂宽/2，外加中心点；
 * - `corner` 四角：4 个 L 形角括号，顶点 (±h, ±h)，h = E − T/2，腿长 min(h, max(2dp, 0.4E))，8 条线段 + 中心点。
 *
 * 说明：`rotation` 在 [draw] 中绕中心旋转（V1 参数，已支持）；`animation`（呼吸 / 旋转）属 V1，本类为静态渲染。
 */
object CrosshairRenderer {

    /** 彩色层最小外接半宽（dp），避免极端参数（outline 接近 size/2）下几何退化。 */
    const val MIN_HALF_DP = 0.5f

    private const val MIN_DOT_RADIUS_DP = 1.0f
    private const val MIN_RING_CENTERLINE_DP = 0.25f
    private const val CORNER_RING_RATIO = 0.62f / 1.12f
    private const val CORNER_RING_STROKE_RATIO = 0.62f
    private const val CORNER_ARM_STROKE_RATIO = 0.85f

    /**
     * 形状 + 参数 → 几何（纯函数）。非法颜色不影响几何；极值参数全部做钳制，输出始终非空且有限。
     */
    fun computeGeometry(shape: ReticleShape, params: ReticleParams): ReticleGeometry {
        val half = params.size / 2f
        val outline = params.outline.coerceAtLeast(0).toFloat()
        val extent = max(MIN_HALF_DP, half - outline)
        val stroke = params.thickness.coerceAtLeast(1).toFloat().let { min(it, 2f * extent) }
        val gapFraction = (params.gap / 100f).coerceIn(0f, 0.5f)
        val gapRadius = extent * gapFraction

        val fill = mutableListOf<ReticlePrimitive>()
        when (shape) {
            ReticleShape.DOT -> fill.addDot(0f, 0f, extent)

            ReticleShape.RING -> fill.addRing(extent, stroke)

            ReticleShape.CROSS -> fill.addCrossArms(extent, stroke, gapRadius, tee = false)

            ReticleShape.TEE -> fill.addCrossArms(extent, stroke, gapRadius, tee = true)

            ReticleShape.DOT_RING -> {
                val ringOuter = fill.addRing(extent, stroke)
                if (ringOuter) {
                    val innerEdge = extent - stroke
                    if (innerEdge > 0.5f) {
                        val dotRadius = min(innerEdge, max(MIN_DOT_RADIUS_DP, innerEdge * (1f - gapFraction) * 0.36f))
                        fill.addDot(0f, 0f, dotRadius)
                    }
                }
            }

            ReticleShape.CROSS_RING -> fill.addCrossRing(extent, stroke, gapRadius)

            ReticleShape.CORNER -> fill.addCorners(extent, stroke)
        }

        val coloredHalfExtent = fill.maxOfOrNull(::primitiveHalfExtent) ?: 0f
        val outlinePrimitives: List<ReticlePrimitive> = if (outline > 0f) {
            fill.map { expand(it, outline) }
        } else {
            emptyList()
        }
        return ReticleGeometry(
            outlinePrimitives = outlinePrimitives,
            fillPrimitives = fill,
            coloredHalfExtentDp = coloredHalfExtent,
            halfExtentDp = coloredHalfExtent + outline,
        )
    }

    /**
     * 把准星绘制到 [canvas]：先按 [shape] / [params] 计算几何再绘制。
     * [centerX] / [centerY] 为准星中心在画布中的像素坐标；[pxPerDp] 为 `displayMetrics.density`。
     */
    fun draw(
        canvas: Canvas,
        shape: ReticleShape,
        params: ReticleParams,
        centerX: Float,
        centerY: Float,
        pxPerDp: Float,
    ) {
        draw(canvas, computeGeometry(shape, params), params, centerX, centerY, pxPerDp)
    }

    /** 使用预计算几何绘制（窗口 / 预览缓存几何后复用，避免每次重算）。 */
    fun draw(
        canvas: Canvas,
        geometry: ReticleGeometry,
        params: ReticleParams,
        centerX: Float,
        centerY: Float,
        pxPerDp: Float,
    ) {
        val alphaPercent = params.alpha.coerceIn(0, 100)
        val fillArgb = applyAlpha(colorArgb(params.color, ReticleParams.DEFAULT_COLOR), alphaPercent)
        val outlineArgb = applyAlpha(colorArgb(params.outlineColor, ReticleParams.DEFAULT_OUTLINE_COLOR), alphaPercent)
        val rotation = params.rotation % 360
        val rotate = rotation != 0
        if (rotate) {
            canvas.save()
            canvas.rotate(rotation.toFloat(), centerX, centerY)
        }
        val paints = DrawPaints()
        if (geometry.outlinePrimitives.isNotEmpty()) {
            drawPrimitives(canvas, geometry.outlinePrimitives, outlineArgb, centerX, centerY, pxPerDp, paints)
        }
        drawPrimitives(canvas, geometry.fillPrimitives, fillArgb, centerX, centerY, pxPerDp, paints)
        if (rotate) {
            canvas.restore()
        }
    }

    /** `#RRGGBB` → 不透明 ARGB；[hex] 非法时回退到 [fallback]（若 fallback 也非法则用默认主色）。纯 Kotlin。 */
    fun colorArgb(hex: String, fallback: String): Int {
        val argb = ReticleLimits.hexToArgb(hex)
            ?: ReticleLimits.hexToArgb(fallback)
            ?: ReticleLimits.hexToArgb(ReticleParams.DEFAULT_COLOR)
            ?: 0xFFFF3B30L
        return argb.toInt()
    }

    /** 给不透明 ARGB 叠加整体不透明度（百分比 0–100）。 */
    fun applyAlpha(argb: Int, alphaPercent: Int): Int {
        val alpha = ((alphaPercent.coerceIn(0, 100) / 100f) * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (alpha shl 24) or (argb and 0x00FFFFFF)
    }

    // ---------------------------------------------------------------------------------------------
    // 几何构建
    // ---------------------------------------------------------------------------------------------

    private fun MutableList<ReticlePrimitive>.addDot(cx: Float, cy: Float, radius: Float) {
        if (radius > 0f) add(ReticlePrimitive.Dot(cx, cy, radius))
    }

    /** 添加圆环；返回 true 表示成功生成圆环，false 表示退化为实心圆点（过粗）。 */
    private fun MutableList<ReticlePrimitive>.addRing(extent: Float, stroke: Float): Boolean {
        val centerline = extent - stroke / 2f
        return if (centerline <= MIN_RING_CENTERLINE_DP) {
            addDot(0f, 0f, extent)
            false
        } else {
            add(ReticlePrimitive.Ring(0f, 0f, centerline, stroke))
            true
        }
    }

    private fun MutableList<ReticlePrimitive>.addCrossArms(
        extent: Float,
        stroke: Float,
        gapRadius: Float,
        tee: Boolean,
    ) {
        val outer = extent - stroke / 2f
        val inner = gapRadius + stroke / 2f
        if (outer > inner) {
            add(ReticlePrimitive.Line(0f, -inner, 0f, -outer, stroke))
            if (!tee) add(ReticlePrimitive.Line(0f, inner, 0f, outer, stroke))
            add(ReticlePrimitive.Line(-inner, 0f, -outer, 0f, stroke))
            add(ReticlePrimitive.Line(inner, 0f, outer, 0f, stroke))
            val dotRadius = min(extent, max(MIN_DOT_RADIUS_DP, stroke * 0.32f))
            addDot(0f, 0f, dotRadius)
        } else {
            // 极端参数（极粗 / 极小尺寸）下臂被留空与线宽吞没，退化为半径 E 的实心圆点，保持外接尺寸 = size
            addDot(0f, 0f, extent)
        }
    }

    private fun MutableList<ReticlePrimitive>.addCrossRing(
        extent: Float,
        stroke: Float,
        gapRadius: Float,
    ) {
        val baseRadius = extent * CORNER_RING_RATIO
        val ringWidth = min(
            max(MIN_DOT_RADIUS_DP, stroke * CORNER_RING_STROKE_RATIO),
            2f * (extent - baseRadius),
        )
        val baseOuter = baseRadius + ringWidth / 2f

        val armWidth = stroke * CORNER_ARM_STROKE_RATIO
        val armOuter = extent - armWidth / 2f
        val armInner = max(baseOuter, gapRadius) + armWidth / 2f
        if (armOuter > armInner) {
            add(ReticlePrimitive.Ring(0f, 0f, baseRadius, ringWidth))
            add(ReticlePrimitive.Line(0f, -armInner, 0f, -armOuter, armWidth))
            add(ReticlePrimitive.Line(0f, armInner, 0f, armOuter, armWidth))
            add(ReticlePrimitive.Line(-armInner, 0f, -armOuter, 0f, armWidth))
            add(ReticlePrimitive.Line(armInner, 0f, armOuter, 0f, armWidth))
        } else {
            // 臂放不下（极粗 / 极小尺寸）：圆环放大到撑满外接尺寸，保持「外接尺寸 = size」语义
            add(ReticlePrimitive.Ring(0f, 0f, extent - ringWidth / 2f, ringWidth))
        }
        val dotRadius = min(extent, max(MIN_DOT_RADIUS_DP, stroke * 0.3f))
        addDot(0f, 0f, dotRadius)
    }

    private fun MutableList<ReticlePrimitive>.addCorners(extent: Float, stroke: Float) {
        val h = extent - stroke / 2f
        if (h <= MIN_RING_CENTERLINE_DP) {
            addDot(0f, 0f, extent)
            return
        }
        val leg = min(h, max(2f, extent * 0.4f))
        for (sx in intArrayOf(-1, 1)) {
            for (sy in intArrayOf(-1, 1)) {
                val vx = sx * h
                val vy = sy * h
                add(ReticlePrimitive.Line(vx, vy, sx * (h - leg), vy, stroke))
                add(ReticlePrimitive.Line(vx, vy, vx, sy * (h - leg), stroke))
            }
        }
        val dotRadius = min(extent, max(MIN_DOT_RADIUS_DP, stroke * 0.3f))
        addDot(0f, 0f, dotRadius)
    }

    /** 描边层：由彩色图元外扩 outline（点半径 +o；圆环 / 线段描边 +2o，中心线 / 端点不变）。 */
    private fun expand(primitive: ReticlePrimitive, outline: Float): ReticlePrimitive = when (primitive) {
        is ReticlePrimitive.Dot -> primitive.copy(radius = primitive.radius + outline)
        is ReticlePrimitive.Ring -> primitive.copy(strokeWidth = primitive.strokeWidth + outline * 2f)
        is ReticlePrimitive.Line -> primitive.copy(strokeWidth = primitive.strokeWidth + outline * 2f)
    }

    /** 图元在轴对齐包围盒中的半宽（x / y 两轴取最大）：圆头端点按 strokeWidth / 2 外扩。 */
    internal fun primitiveHalfExtent(primitive: ReticlePrimitive): Float = when (primitive) {
        is ReticlePrimitive.Dot -> max(abs(primitive.cx), abs(primitive.cy)) + primitive.radius
        is ReticlePrimitive.Ring -> max(abs(primitive.cx), abs(primitive.cy)) + primitive.radius + primitive.strokeWidth / 2f
        is ReticlePrimitive.Line -> {
            val halfStroke = primitive.strokeWidth / 2f
            max(
                max(abs(primitive.x1), abs(primitive.x2)) + halfStroke,
                max(abs(primitive.y1), abs(primitive.y2)) + halfStroke,
            )
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Canvas 绘制
    // ---------------------------------------------------------------------------------------------

    private class DrawPaints {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val oval = RectF()
    }

    private fun drawPrimitives(
        canvas: Canvas,
        primitives: List<ReticlePrimitive>,
        argb: Int,
        centerX: Float,
        centerY: Float,
        pxPerDp: Float,
        paints: DrawPaints,
    ) {
        for (p in primitives) {
            when (p) {
                is ReticlePrimitive.Dot -> {
                    paints.fill.color = argb
                    canvas.drawCircle(
                        centerX + p.cx * pxPerDp,
                        centerY + p.cy * pxPerDp,
                        p.radius * pxPerDp,
                        paints.fill,
                    )
                }

                is ReticlePrimitive.Ring -> {
                    paints.stroke.color = argb
                    paints.stroke.strokeWidth = p.strokeWidth * pxPerDp
                    val x = centerX + p.cx * pxPerDp
                    val y = centerY + p.cy * pxPerDp
                    val r = p.radius * pxPerDp
                    paints.oval.set(x - r, y - r, x + r, y + r)
                    // PRD 5.1.2：圆环用 drawArc（整圆 360°），为 V1 缺口圆环预留
                    canvas.drawArc(paints.oval, 0f, 360f, false, paints.stroke)
                }

                is ReticlePrimitive.Line -> {
                    paints.stroke.color = argb
                    paints.stroke.strokeWidth = p.strokeWidth * pxPerDp
                    canvas.drawLine(
                        centerX + p.x1 * pxPerDp,
                        centerY + p.y1 * pxPerDp,
                        centerX + p.x2 * pxPerDp,
                        centerY + p.y2 * pxPerDp,
                        paints.stroke,
                    )
                }
            }
        }
    }
}
