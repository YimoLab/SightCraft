package com.sightcraft.core.overlay

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.sightcraft.core.model.ReticleParams

/**
 * 悬浮窗内容 View（M1-02 / M1-04）：自定义 View + 硬件加速 Canvas 绘制（窗口带 FLAG_HARDWARE_ACCELERATED）。
 *
 * - 几何在 [setContent] 时预计算并缓存（描边外扩已在 [CrosshairRenderer.computeGeometry] 完成），onDraw 零分配重算；
 * - 静止状态不触发任何重绘：只有参数变化 / 恢复显示时才 `invalidate()`；
 * - 窗口边长变化（size / outline 变化）由 [setContent] 的返回值通知服务调用 `updateViewLayout`，其余参数只重绘。
 */
internal class CrosshairOverlayView(context: Context) : View(context) {

    private var geometry: ReticleGeometry? = null
    private var params: ReticleParams? = null

    /** 灭屏 / 锁屏暂停：暂停期间即使被要求重绘也不绘制。 */
    var paused: Boolean = false

    /** 最近一次参数变更的起点（`System.nanoTime()`），用于测量「变更 → 实际绘制」耗时。 */
    var pendingSinceNs: Long = 0L

    /** 完成一次带耗时统计的绘制后回调（ms）。 */
    var onDrawLatency: ((Float) -> Unit)? = null

    private val density: Float
        get() = resources.displayMetrics.density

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

    /** 当前窗口所需边长（px）。 */
    fun requiredSidePx(): Int = geometry?.let { OverlayWindowLayout.windowSidePx(it, density) } ?: 0

    override fun onDraw(canvas: Canvas) {
        if (paused) return
        val geometry = geometry ?: return
        val params = params ?: return
        CrosshairRenderer.draw(canvas, geometry, params, width / 2f, height / 2f, density)
        val since = pendingSinceNs
        if (since != 0L) {
            pendingSinceNs = 0L
            onDrawLatency?.invoke((System.nanoTime() - since) / 1_000_000f)
        }
    }
}
