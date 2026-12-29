package com.sightcraft.core.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import com.sightcraft.core.model.ReticleParams
import kotlin.math.max
import kotlin.math.min

/**
 * 悬浮窗内容 View（M1-02 / M1-04 / M1-05）：自定义 View + 硬件加速 Canvas 绘制（窗口带 FLAG_HARDWARE_ACCELERATED）。
 *
 * - 几何在 [setContent] 时预计算并缓存（描边外扩已在 [CrosshairRenderer.computeGeometry] 完成），onDraw 零分配重算；
 * - 静止状态不触发任何重绘：只有参数变化 / 恢复显示 / 位置调整模式切换时才 `invalidate()`；
 * - 窗口边长变化（size / outline 变化）由 [setContent] 的返回值通知服务调用 `updateViewLayout`，其余参数只重绘；
 * - 位置调整模式（[adjusting]，M1-05）：窗口临时去掉 FLAG_NOT_TOUCHABLE，触摸事件通过 [onAdjustTouch] 交给服务拖动，
 *   同时在准星外绘制一圈虚线引导环提示「当前可拖动」。退出模式后服务立即恢复不可触摸。
 */
internal class CrosshairOverlayView(context: Context) : View(context) {

    private var geometry: ReticleGeometry? = null
    private var params: ReticleParams? = null

    /** 灭屏 / 锁屏暂停：暂停期间即使被要求重绘也不绘制。 */
    var paused: Boolean = false

    /** 位置调整模式（M1-05）：为 true 时响应触摸并绘制虚线引导环。 */
    var adjusting: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    /** 最近一次参数变更的起点（`System.nanoTime()`），用于测量「变更 → 实际绘制」耗时。 */
    var pendingSinceNs: Long = 0L

    /** 完成一次带耗时统计的绘制后回调（ms）。 */
    var onDrawLatency: ((Float) -> Unit)? = null

    /** 位置调整模式下的触摸回调：`action` 为 `MotionEvent.ACTION_*`，坐标是屏幕坐标（rawX / rawY）。 */
    var onAdjustTouch: ((action: Int, rawX: Float, rawY: Float) -> Unit)? = null

    private val density: Float
        get() = resources.displayMetrics.density

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x80FFFFFF.toInt()
    }

    init {
        setWillNotDraw(false)
    }

    /**
     * 更新形状与参数（重新计算并缓存几何）。
     * @return 窗口边长（px）是否发生变化——true 表示服务需要同步 LayoutParams 并 `updateViewLayout`。
     */
    fun setContent(content: OverlayContent): Boolean {
        val d = density
        val newGeometry = CrosshairRenderer.computeGeometry(content.shape, content.params)
        val newSide = OverlayWindowLayout.windowSidePx(newGeometry, d)
        val oldSide = geometry?.let { OverlayWindowLayout.windowSidePx(it, d) } ?: -1
        geometry = newGeometry
        params = content.params
        return newSide != oldSide
    }

    /** 当前内容所需边长（px）；位置调整模式下服务会取 `max(本值, 48dp)` 作为实际窗口边长。 */
    fun requiredSidePx(): Int = geometry?.let { OverlayWindowLayout.windowSidePx(it, density) } ?: 0

    override fun onDraw(canvas: Canvas) {
        if (paused) return
        val geometry = geometry ?: return
        val params = params ?: return
        val d = density
        if (adjusting) drawAdjustGuide(canvas, d)
        CrosshairRenderer.draw(canvas, geometry, params, width / 2f, height / 2f, d)
        val since = pendingSinceNs
        if (since != 0L) {
            pendingSinceNs = 0L
            onDrawLatency?.invoke((System.nanoTime() - since) / 1_000_000f)
        }
    }

    /** 位置调整引导：沿触控区内缘画一圈 1dp 虚线环（不参与命中判定，仅作视觉提示）。 */
    private fun drawAdjustGuide(canvas: Canvas, d: Float) {
        val stroke = 1f * d
        guidePaint.strokeWidth = stroke
        guidePaint.pathEffect = DashPathEffect(floatArrayOf(4f * d, 4f * d), 0f)
        val radius = max(4f * d, min(width, height) / 2f - 4f * d)
        canvas.drawCircle(width / 2f, height / 2f, radius, guidePaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!adjusting) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL,
            -> onAdjustTouch?.invoke(event.actionMasked, event.rawX, event.rawY)
        }
        if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
