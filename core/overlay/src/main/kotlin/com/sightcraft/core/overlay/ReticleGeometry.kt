package com.sightcraft.core.overlay

/**
 * 准星绘制图元（M1-01）。坐标单位为 dp，原点在准星中心 (0, 0)，y 轴向下（与 Android Canvas 一致）。
 *
 * 设计目的：把「参数 → 几何」做成与 Android / Compose 解耦的纯函数结果，
 * 悬浮窗 View（Canvas.drawCircle / drawArc / drawLine）与 Compose 预览可以共用同一份几何。
 */
sealed interface ReticlePrimitive {
    /** 实心圆点。 */
    data class Dot(val cx: Float, val cy: Float, val radius: Float) : ReticlePrimitive

    /** 圆环（描边圆，中心线半径 [radius]，描边宽 [strokeWidth]；整圆用 drawArc 360°）。 */
    data class Ring(val cx: Float, val cy: Float, val radius: Float, val strokeWidth: Float) : ReticlePrimitive

    /** 线段（圆头端点 Round Cap，描边宽 [strokeWidth]）。 */
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val strokeWidth: Float) : ReticlePrimitive
}

/**
 * 准星完整几何（M1-01，对应 PRD 8.2「Precompute 描边外扩」）。
 *
 * @property outlinePrimitives 描边层图元（先绘制，位于彩色图形之下；已外扩 [CrosshairRenderer] 规则，空表示 outline = 0）
 * @property fillPrimitives 彩色层图元（后绘制）
 * @property coloredHalfExtentDp 彩色层轴对齐外接包围盒的半宽（dp）
 * @property halfExtentDp 含描边的轴对齐外接包围盒半宽（dp）；悬浮窗边长 = 2 × halfExtentDp + 抗锯齿留白
 */
data class ReticleGeometry(
    val outlinePrimitives: List<ReticlePrimitive>,
    val fillPrimitives: List<ReticlePrimitive>,
    val coloredHalfExtentDp: Float,
    val halfExtentDp: Float,
)
