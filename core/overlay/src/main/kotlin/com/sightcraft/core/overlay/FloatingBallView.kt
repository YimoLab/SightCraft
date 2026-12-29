package com.sightcraft.core.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.ReticleParams

/**
 * 悬浮小窗 View（M2-01，设计稿 `design/quick-controls.html` `.floatwin`）。
 *
 * 视觉（全部 dp，随 [BallSize] 三档切换）：
 * - 圆角方形底：`rgba(13,20,33,.9)`，1dp 边框 `rgba(255,255,255,.2)`；锁定后边框换为 `rgba(255,122,51,.5)` 并在右下角显示强调色锁徽标；
 * - 顶部三点手柄（3dp 圆点，小尺寸隐藏）+ 当前准星 1:1 缩放的实时预览（小 23 / 中 30 / 大 38dp）；
 * - 静置 3 秒后 180ms 淡出到 40% 不透明度，触摸立即恢复 100% 并重新计时（FC-02-02「静置 3 秒后不透明度降至 40%，触摸时恢复」）；
 * - 拖动 / 锁定判定、吸边与位置记忆由 [OverlayService] 负责；本 View 只负责绘制、静置计时与把原始触摸事件交给服务。
 */
internal class FloatingBallView(context: Context) : View(context) {

    /** 小窗尺寸档位。 */
    var sizeSpec: BallSize = BallSize.DEFAULT
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    /** 固定小窗位置（锁定）：边框与锁徽标变化；拖动逻辑在服务侧按同一标志忽略。 */
    var locked: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    /** 静置变淡中（对 40% 目标状态，供状态回显与测试）。 */
    var dimmed: Boolean = false
        private set

    /** 原始触摸回调：`action` 为 `MotionEvent.ACTION_*`，坐标为屏幕坐标（rawX / rawY）。 */
    var onTouch: ((action: Int, rawX: Float, rawY: Float) -> Unit)? = null

    /** 变淡状态变化回调（true = 已降至 40%，false = 触摸唤醒恢复 100%）。 */
    var onDimChanged: ((Boolean) -> Unit)? = null

    private var geometry: ReticleGeometry? = null
    private var params: ReticleParams? = null
    private var touching = false
    private var paused = false

    private val density: Float
        get() = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xE60D1421.toInt()
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0x5CFFFFFF
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFF7A33.toInt()
    }
    private val lockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF190B03.toInt()
    }
    private val rect = RectF()

    private val dimRunnable = Runnable {
        if (!dimmed && !paused && !touching && isAttachedToWindow && visibility == VISIBLE) {
            setDimmed(true)
            animate().alpha(DIM_ALPHA).setDuration(DIM_ANIM_MS).start()
        }
    }

    init {
        setWillNotDraw(false)
    }

    /** 更新小窗内准星预览（形状 / 参数变化时由服务调用；只重绘本 View，不触碰 WindowManager）。 */
    fun setContent(content: OverlayContent) {
        geometry = CrosshairRenderer.computeGeometry(content.shape, content.params)
        params = content.params
        invalidate()
    }

    /** 灭屏 / 锁屏暂停：暂停期间不计时变淡、不绘制。 */
    fun setPaused(value: Boolean) {
        if (paused == value) return
        paused = value
        removeCallbacks(dimRunnable)
        if (!value && !dimmed) scheduleIdleDim()
        invalidate()
    }

    /** 重新开始静置计时（显示 / 亮屏恢复 / 松手后调用）。 */
    fun scheduleIdleDim() {
        removeCallbacks(dimRunnable)
        if (!paused && !touching && !dimmed) postDelayed(dimRunnable, IDLE_DIM_MS)
    }

    fun cancelIdleDim() {
        removeCallbacks(dimRunnable)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(dimRunnable)
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(dimRunnable)
                if (dimmed) {
                    setDimmed(false)
                }
                // 触摸立即恢复 100%（若正处于 180ms 淡出过程中也立即打断）
                animate().cancel()
                animate().alpha(1f).setDuration(DIM_ANIM_MS).start()
                touching = true
                onTouch?.invoke(event.actionMasked, event.rawX, event.rawY)
            }
            MotionEvent.ACTION_MOVE -> onTouch?.invoke(event.actionMasked, event.rawX, event.rawY)
            MotionEvent.ACTION_UP -> {
                touching = false
                onTouch?.invoke(event.actionMasked, event.rawX, event.rawY)
                performClick()
                scheduleIdleDim()
            }
            MotionEvent.ACTION_CANCEL -> {
                touching = false
                onTouch?.invoke(event.actionMasked, event.rawX, event.rawY)
                scheduleIdleDim()
            }
            else -> return super.onTouchEvent(event)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun setDimmed(value: Boolean) {
        if (dimmed == value) return
        dimmed = value
        onDimChanged?.invoke(value)
    }

    override fun onDraw(canvas: Canvas) {
        if (paused) return
        val d = density
        val w = width.toFloat()
        val h = height.toFloat()
        val inset = 0.5f * d
        val radius = sizeSpec.cornerRadiusDp * d

        // 圆角方形底 + 1dp 边框
        rect.set(inset, inset, w - inset, h - inset)
        canvas.drawRoundRect(rect, radius, radius, bgPaint)
        borderPaint.strokeWidth = 1f * d
        borderPaint.color = if (locked) 0x80FF7A33.toInt() else 0x33FFFFFF
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        // 三点手柄（小尺寸隐藏） + 准星预览
        val icon = sizeSpec.iconSizeDp * d
        val iconTop: Float
        if (sizeSpec == BallSize.SMALL) {
            iconTop = (h - icon) / 2f
        } else {
            val dot = 3f * d
            val dotGap = 3f * d
            val gap = 4f * d
            val total = dot + gap + icon
            val top = (h - total) / 2f
            val dotsWidth = 3f * dot + 2f * dotGap
            val startX = w / 2f - dotsWidth / 2f + dot / 2f
            val cy = top + dot / 2f
            for (i in 0 until 3) {
                canvas.drawCircle(startX + i * (dot + dotGap), cy, dot / 2f, gripPaint)
            }
            iconTop = top + dot + gap
        }
        val geometry = geometry
        val params = params
        if (geometry != null && params != null && geometry.halfExtentDp > 0f) {
            // 几何以 dp 表示：把半宽（dp）映射为 icon/2 px，得到预览缩放后的 pxPerDp
            val pxPerDp = (icon / 2f) / geometry.halfExtentDp
            CrosshairRenderer.draw(canvas, geometry, params, w / 2f, iconTop + icon / 2f, pxPerDp)
        }

        if (locked) drawLockBadge(canvas, w, h, d)
    }

    /** 右下角锁徽标：20dp 强调色圆 + `--accent-ink` 锁形（位于圆角方形内侧，避免被窗口边界裁剪）。 */
    private fun drawLockBadge(canvas: Canvas, w: Float, h: Float, d: Float) {
        val r = 10f * d
        val cx = w - 12f * d
        val cy = h - 12f * d
        canvas.drawCircle(cx, cy, r, badgePaint)

        lockPaint.style = Paint.Style.STROKE
        lockPaint.strokeWidth = 1.5f * d
        lockPaint.strokeCap = Paint.Cap.ROUND
        val shackleR = 2.3f * d
        val shackleCy = cy - 1.4f * d
        canvas.drawArc(
            cx - shackleR,
            shackleCy - shackleR,
            cx + shackleR,
            shackleCy + shackleR,
            180f,
            180f,
            false,
            lockPaint,
        )

        lockPaint.style = Paint.Style.FILL
        lockPaint.strokeCap = Paint.Cap.BUTT
        val bodyW = 6.6f * d
        val bodyH = 5.2f * d
        val bodyTop = cy - 0.2f * d
        rect.set(cx - bodyW / 2f, bodyTop, cx + bodyW / 2f, bodyTop + bodyH)
        val bodyRadius = 1.1f * d
        canvas.drawRoundRect(rect, bodyRadius, bodyRadius, lockPaint)
    }

    companion object {
        /** 静置多久后变淡（FC-02-02：3 秒）。 */
        const val IDLE_DIM_MS = 3_000L

        /** 变淡目标不透明度（FC-02-02：40%）。 */
        const val DIM_ALPHA = 0.4f

        /** 变淡 / 恢复过渡时长（设计稿 transition opacity .18s）。 */
        const val DIM_ANIM_MS = 180L
    }
}
