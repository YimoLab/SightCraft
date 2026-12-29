package com.sightcraft.core.overlay

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 悬浮窗尺寸与定位数学（M1-02 / M1-05 / M2-01，纯 Kotlin，可单测）。
 *
 * 口径（PRD 5.1.2 / 5.1.3 / 5.2 / 8.2 / AC-06）：
 * - 准星窗口 = 准星外接包围盒 + 抗锯齿留白（[WINDOW_PADDING_DP]，每侧 2dp），绝不铺满屏幕；
 * - 默认锚点 = 显示区域（WindowMetrics bounds）的几何中心；
 * - 偏移按「相对屏幕最短边的比例」存储，恢复时乘以最短边（换分辨率 / 横竖屏切换后位置一致）；
 * - 位置调整松手时把中心偏移量化到 1dp 再换算比例（M1-05 精度 1dp）；
 * - 窗口始终被约束在显示区域内，并优先避开系统栏与挖孔 / 刘海安全区（极端偏移时夹到安全区边界）；
 * - 悬浮小窗（M2-01）位置同样按最短边比例存储，拖动松手后吸附到最近的安全区边缘。
 */
object OverlayWindowLayout {

    /** 窗口边长的抗锯齿留白（dp，总计；每侧 2dp）。 */
    const val WINDOW_PADDING_DP = 4f

    /** 显示区域（WindowMetrics bounds，px，当前旋转方向下）。 */
    data class Area(val left: Int, val top: Int, val right: Int, val bottom: Int) {
        val width: Int get() = right - left
        val height: Int get() = bottom - top
    }

    /** 安全区避让：系统栏 + 挖孔 / 刘海的 inset（px）。 */
    data class Insets(
        val left: Int = 0,
        val top: Int = 0,
        val right: Int = 0,
        val bottom: Int = 0,
    )

    /** 窗口左上角坐标（px，与 `WindowManager.LayoutParams.x / y`、`Gravity.TOP or Gravity.START` 一致）。 */
    data class Point(val x: Int, val y: Int)

    /** 相对屏幕中心的偏移比例（x / y 均按屏幕最短边归一）。 */
    data class Ratios(val x: Float, val y: Float)

    /** 吸边目标边缘（M2-01）。 */
    enum class SnapEdge { LEFT, RIGHT, TOP, BOTTOM }

    /** 吸边结果：吸附后的窗口中心（px）与命中的边缘。 */
    data class Snap(val centerX: Float, val centerY: Float, val edge: SnapEdge)

    /** 窗口边长（dp）= 2 × 含描边的外接半宽 + 抗锯齿留白。 */
    fun windowSideDp(geometry: ReticleGeometry): Float = geometry.halfExtentDp * 2f + WINDOW_PADDING_DP

    /** 窗口边长（px，向上取整，至少 1px）。 */
    fun windowSidePx(geometry: ReticleGeometry, density: Float): Int =
        ceil(windowSideDp(geometry) * density).toInt().coerceAtLeast(1)

    /**
     * 按偏移比例计算窗口左上角。
     *
     * @param offsetXRatio 相对屏幕最短边的横向偏移比例（正 = 向右）
     * @param offsetYRatio 相对屏幕最短边的纵向偏移比例（正 = 向下）
     */
    fun position(
        area: Area,
        insets: Insets,
        windowSidePx: Int,
        offsetXRatio: Float,
        offsetYRatio: Float,
    ): Point {
        val shortest = shortestSide(area)
        val centerX = (area.left + area.right) / 2f + offsetXRatio * shortest
        val centerY = (area.top + area.bottom) / 2f + offsetYRatio * shortest
        return positionForCenter(area, insets, windowSidePx, centerX, centerY)
    }

    /**
     * 按期望的窗口中心计算左上角（M1-05 拖动 / 归中、M2-01 小窗拖动共用）：
     * 中心先夹到安全区（放不下时退回显示区域），因此结果始终不超出屏幕。
     */
    fun positionForCenter(
        area: Area,
        insets: Insets,
        windowSidePx: Int,
        desiredCenterX: Float,
        desiredCenterY: Float,
    ): Point {
        val half = windowSidePx / 2f
        val cx = clampCenter(
            desiredCenterX, area.left, area.right, area.left + insets.left, area.right - insets.right, half,
        )
        val cy = clampCenter(
            desiredCenterY, area.top, area.bottom, area.top + insets.top, area.bottom - insets.bottom, half,
        )
        return Point((cx - half).roundToInt(), (cy - half).roundToInt())
    }

    /**
     * 把屏幕坐标下的窗口中心换算为偏移比例，并按 1dp 精度量化（M1-05「精度 1dp」）：
     * 偏移 px 先四舍五入到整 dp，再除以最短边；恢复时 `中心 + 比例 × 最短边` 恰好落在 1dp 网格上。
     */
    fun ratiosForCenter(area: Area, density: Float, centerX: Float, centerY: Float): Ratios {
        val shortest = shortestSide(area)
        val boundsCenterX = (area.left + area.right) / 2f
        val boundsCenterY = (area.top + area.bottom) / 2f
        val d = density.coerceAtLeast(0.0001f)
        val dxDp = ((centerX - boundsCenterX) / d).roundToInt()
        val dyDp = ((centerY - boundsCenterY) / d).roundToInt()
        return Ratios(dxDp * d / shortest, dyDp * d / shortest)
    }

    /** 由比例反推屏幕坐标下的窗口中心（不夹取，供状态展示 / 单测使用）。 */
    fun centerForRatios(area: Area, xRatio: Float, yRatio: Float): Pair<Float, Float> {
        val shortest = shortestSide(area)
        val cx = (area.left + area.right) / 2f + xRatio * shortest
        val cy = (area.top + area.bottom) / 2f + yRatio * shortest
        return cx to cy
    }

    /**
     * 悬浮小窗（M2-01）吸附后的窗口左上角：中心 = 显示区域中心 + 比例 × 最短边，
     * 结果夹在安全区内（旋转 / 换分辨率后始终不出屏）。
     */
    fun ballPosition(area: Area, insets: Insets, ballSidePx: Int, xRatio: Float, yRatio: Float): Point {
        val (centerX, centerY) = centerForRatios(area, xRatio, yRatio)
        return positionForCenter(area, insets, ballSidePx, centerX, centerY)
    }

    /**
     * 悬浮小窗松手吸边（M2-01）：先把中心夹到合法范围，再取距离最近的安全区边缘并吸附到该边缘
     * （另一轴保持当前坐标）。距离相同按 LEFT → RIGHT → TOP → BOTTOM 顺序取先者，保证结果确定。
     */
    fun snapBall(area: Area, insets: Insets, ballSidePx: Int, centerX: Float, centerY: Float): Snap {
        val half = ballSidePx / 2f
        val xRange = centerRange(area.left, area.right, area.left + insets.left, area.right - insets.right, half)
        val yRange = centerRange(area.top, area.bottom, area.top + insets.top, area.bottom - insets.bottom, half)
        var cx = centerX.coerceIn(xRange.lo, xRange.hi)
        var cy = centerY.coerceIn(yRange.lo, yRange.hi)

        val dLeft = cx - xRange.lo
        val dRight = xRange.hi - cx
        val dTop = cy - yRange.lo
        val dBottom = yRange.hi - cy
        var edge = SnapEdge.LEFT
        var best = dLeft
        if (dRight < best) {
            best = dRight
            edge = SnapEdge.RIGHT
        }
        if (dTop < best) {
            best = dTop
            edge = SnapEdge.TOP
        }
        if (dBottom < best) {
            edge = SnapEdge.BOTTOM
        }
        when (edge) {
            SnapEdge.LEFT -> cx = xRange.lo
            SnapEdge.RIGHT -> cx = xRange.hi
            SnapEdge.TOP -> cy = yRange.lo
            SnapEdge.BOTTOM -> cy = yRange.hi
        }
        return Snap(cx, cy, edge)
    }

    /**
     * 悬浮小窗菜单定位（M2-02，FR-02-03）：优先放在小窗正上方（水平以小窗中心对齐并夹进安全区）；
     * 上方放不下时翻到小窗下方；上下都放不下时竖直方向夹进安全区。
     * 结果始终落在安全区内（安全区放不下菜单时退回显示区域），不遮挡小窗自身。
     *
     * @param ballX / ballY 小窗左上角（px）
     * @param gapPx 菜单与小窗之间的间距（px）
     */
    fun menuPosition(
        area: Area,
        insets: Insets,
        menuWidthPx: Int,
        menuHeightPx: Int,
        ballX: Int,
        ballY: Int,
        ballSidePx: Int,
        gapPx: Int,
    ): Point {
        val xRange = topLeftRange(
            area.left, area.right, insets.left, insets.right, menuWidthPx,
        )
        val yRange = topLeftRange(
            area.top, area.bottom, insets.top, insets.bottom, menuHeightPx,
        )
        val desiredX = ballX + ballSidePx / 2 - menuWidthPx / 2
        val x = desiredX.coerceIn(xRange.lo, xRange.hi)
        val above = ballY - gapPx - menuHeightPx
        val below = ballY + ballSidePx + gapPx
        val y = when {
            above >= yRange.lo -> above.coerceAtMost(yRange.hi)
            else -> below.coerceIn(yRange.lo, yRange.hi)
        }
        return Point(x, y)
    }

    private data class TopLeftRange(val lo: Int, val hi: Int)

    /** 尺寸为 [size] 的窗口左上角可取范围：优先安全区，安全区放不下退回显示区域，显示区域都放不下退化为居中。 */
    private fun topLeftRange(areaMin: Int, areaMax: Int, insetMin: Int, insetMax: Int, size: Int): TopLeftRange {
        val areaLo = areaMin
        val areaHi = areaMax - size
        if (areaLo > areaHi) {
            val centered = areaMin + (areaMax - areaMin - size) / 2
            return TopLeftRange(centered, centered)
        }
        val safeLo = areaMin + insetMin
        val safeHi = areaMax - insetMax - size
        return if (safeLo <= safeHi) TopLeftRange(safeLo, safeHi) else TopLeftRange(areaLo, areaHi)
    }

    private fun shortestSide(area: Area): Int = min(area.width, area.height).coerceAtLeast(1)

    /** 中心的可取范围（px）：优先安全区，安全区放不下时退回显示区域，显示区域都放不下时退化为中心点。 */
    private data class CenterRange(val lo: Float, val hi: Float)

    private fun centerRange(areaMin: Int, areaMax: Int, safeMin: Int, safeMax: Int, half: Float): CenterRange {
        val areaLo = areaMin + half
        val areaHi = areaMax - half
        if (areaLo >= areaHi) {
            val center = (areaMin + areaMax) / 2f
            return CenterRange(center, center)
        }
        val safeLo = max(safeMin + half, areaLo)
        val safeHi = min(safeMax - half, areaHi)
        return if (safeLo <= safeHi) CenterRange(safeLo, safeHi) else CenterRange(areaLo, areaHi)
    }

    /**
     * 把窗口中心夹在显示区域内：优先夹到安全区 `[safeMin + half, safeMax - half]`；
     * 安全区放不下窗口时退回显示区域；显示区域都放不下（异常输入）时取显示区域中心。
     */
    private fun clampCenter(value: Float, areaMin: Int, areaMax: Int, safeMin: Int, safeMax: Int, half: Float): Float {
        val range = centerRange(areaMin, areaMax, safeMin, safeMax, half)
        return value.coerceIn(range.lo, range.hi)
    }
}
