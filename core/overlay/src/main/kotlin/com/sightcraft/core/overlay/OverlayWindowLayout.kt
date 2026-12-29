package com.sightcraft.core.overlay

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 悬浮窗尺寸与定位数学（M1-02，纯 Kotlin，可单测）。
 *
 * 口径（PRD 5.1.2 / 8.2 / AC-06）：
 * - 窗口 = 准星外接包围盒 + 抗锯齿留白（[WINDOW_PADDING_DP]，每侧 2dp），绝不铺满屏幕；
 * - 默认锚点 = 显示区域（WindowMetrics bounds）的几何中心；
 * - 偏移按「相对屏幕最短边的比例」存储，恢复时乘以最短边（换分辨率 / 横竖屏切换后位置一致）；
 * - 窗口始终被约束在显示区域内，并优先避开系统栏与挖孔 / 刘海安全区（极端偏移时夹到安全区边界）。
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

    /** 窗口边长（dp）= 2 × 含描边的外接半宽 + 抗锯齿留白。 */
    fun windowSideDp(geometry: ReticleGeometry): Float = geometry.halfExtentDp * 2f + WINDOW_PADDING_DP

    /** 窗口边长（px，向上取整，至少 1px）。 */
    fun windowSidePx(geometry: ReticleGeometry, density: Float): Int =
        ceil(windowSideDp(geometry) * density).toInt().coerceAtLeast(1)

    /**
     * 计算窗口左上角。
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
        val shortest = min(area.width, area.height).coerceAtLeast(1)
        val half = windowSidePx / 2f
        val centerX = (area.left + area.right) / 2f + offsetXRatio * shortest
        val centerY = (area.top + area.bottom) / 2f + offsetYRatio * shortest
        val clampedX = clampCenter(centerX, area.left, area.right, area.left + insets.left, area.right - insets.right, half)
        val clampedY = clampCenter(centerY, area.top, area.bottom, area.top + insets.top, area.bottom - insets.bottom, half)
        return Point((clampedX - half).roundToInt(), (clampedY - half).roundToInt())
    }

    /**
     * 把窗口中心夹在显示区域内：优先夹到安全区 `[safeMin + half, safeMax - half]`；
     * 安全区放不下窗口时退回显示区域；显示区域都放不下（异常输入）时取显示区域中心。
     */
    private fun clampCenter(value: Float, areaMin: Int, areaMax: Int, safeMin: Int, safeMax: Int, half: Float): Float {
        val areaLo = areaMin + half
        val areaHi = areaMax - half
        if (areaLo >= areaHi) return (areaMin + areaMax) / 2f
        val safeLo = max(safeMin + half, areaLo)
        val safeHi = min(safeMax - half, areaHi)
        return if (safeLo <= safeHi) value.coerceIn(safeLo, safeHi) else value.coerceIn(areaLo, areaHi)
    }
}
