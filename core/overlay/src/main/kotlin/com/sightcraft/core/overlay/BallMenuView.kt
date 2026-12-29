package com.sightcraft.core.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.ceil
import kotlin.math.min

/** 悬浮小窗菜单的动作（M2-02，FR-02-03 / FR-05-06）。 */
internal sealed interface BallMenuAction {
    data object ToggleReticle : BallMenuAction
    data class SelectPreset(val presetId: String) : BallMenuAction
    data object EditCurrent : BallMenuAction
    data object TogglePositionAdjust : BallMenuAction
    data object Recenter : BallMenuAction
    data object OpenApp : BallMenuAction
    data object HideBall : BallMenuAction
    data object Stop : BallMenuAction
}

/**
 * 悬浮小窗菜单 View（M2-02，FR-02-03）：独立 overlay 窗口内的自绘半透明卡片（宽 300dp × 高 318dp，固定尺寸便于定位）。
 *
 * 内容（自上而下）：
 * 1. 「显示准星」开关——只控制准星显隐，悬浮小窗与前台服务继续运行；
 * 2. 「我的预设」横向列表——点选即切换（当前生效项品牌色高亮）；
 * 3. 动作网格：编辑当前准星 / 位置调整（或退出位置调整）/ 打开 App / 隐藏悬浮小窗；
 * 4. 底部：位置调整中显示「归中」，始终提供「停止准星」（FR-05-06 停止入口）。
 *
 * 5 秒无操作自动收起、点空白处收起由 [OverlayService] 负责（[onUserActivity] / [onOutsideTouch]）。
 * 本 View 只负责绘制与命中测试，触摸不消费外部事件（窗口 flag 为 NOT_FOCUSABLE + WATCH_OUTSIDE_TOUCH）。
 *
 * 操作反馈（M2-04，FR-02-07）：动作命中时按 [hapticsEnabled] 触发 View 级轻振动（`performHapticFeedback`，
 * 不需要 VIBRATE 权限，遵守系统触感开关）；服务在动作生效后调用 [showStatus] 在「我的预设」行右侧显示 1.6 秒状态文案。
 */
internal class BallMenuView(context: Context) : View(context) {

    var presets: List<OverlayPreset> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    var activePresetId: String? = null
        set(value) {
            field = value
            invalidate()
        }

    var reticleVisible: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var positionAdjusting: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    /** 操作反馈振动开关（M2-04）：由服务按 `AppSettings.hapticsEnabled` 注入，关闭后动作不触发振动。 */
    var hapticsEnabled: Boolean = true

    var onAction: ((BallMenuAction) -> Unit)? = null

    /** 菜单内任意触摸（用于重置 5 秒自动收起计时）。 */
    var onUserActivity: (() -> Unit)? = null

    /** 点击菜单外空白处（ACTION_OUTSIDE）。 */
    var onOutsideTouch: (() -> Unit)? = null

    private val density: Float get() = resources.displayMetrics.density

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val titlePaint = textPaint(15f, Typeface.BOLD, COLOR_INK)
    private val labelPaint = textPaint(11f, Typeface.NORMAL, COLOR_MUTED)
    private val hintPaint = textPaint(10f, Typeface.NORMAL, COLOR_SUBTLE)
    private val statusPaint = textPaint(10f, Typeface.BOLD, COLOR_ACCENT)
    private val btnPaint = textPaint(13f, Typeface.BOLD, COLOR_INK_2)
    private val btnActivePaint = textPaint(13f, Typeface.BOLD, COLOR_ACCENT)
    private val stopPaint = textPaint(13f, Typeface.BOLD, COLOR_DANGER)
    private val tileNamePaint = textPaint(11f, Typeface.NORMAL, 0xFFC6D0DD.toInt())
    private val tileNameActivePaint = textPaint(11f, Typeface.BOLD, 0xFFF8FAFC.toInt())

    private val switchRect = RectF()
    private val editRect = RectF()
    private val adjustRect = RectF()
    private val openRect = RectF()
    private val hideRect = RectF()
    private val recenterRect = RectF()
    private val stopRect = RectF()
    private val presetRects = ArrayList<Pair<RectF, String>>()

    private var headerTop = 0f
    private var headerH = 0f
    private var labelTop = 0f
    private var labelH = 0f
    private var stripTop = 0f
    private var stripH = 0f
    private var footerTop = 0f
    private var footerH = 0f
    private var pad = 0f

    private val rect = RectF()
    private var statusText: String? = null
    private val clearStatus = Runnable {
        statusText = null
        invalidate()
    }

    init {
        setWillNotDraw(false)
    }

    /** 显示 1.6 秒状态文案（M2-04）：替代「我的预设」行右侧的「点选即切换」提示，随后自动淡出。 */
    fun showStatus(text: String) {
        statusText = text
        removeCallbacks(clearStatus)
        postDelayed(clearStatus, STATUS_DURATION_MS)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(clearStatus)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeRects()
    }

    private fun textPaint(sizeSp: Float, style: Int, color: Int): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizeSp * resources.displayMetrics.scaledDensity
            typeface = Typeface.create("sans-serif", style)
            this.color = color
        }

    private fun computeRects() {
        val w = width.toFloat()
        if (w <= 0f) return
        val d = density
        pad = 14f * d
        val contentLeft = pad
        val contentW = w - 2f * pad
        headerTop = pad
        headerH = 40f * d
        val sw = 44f * d
        val sh = 26f * d
        switchRect.set(w - pad - sw, headerTop + (headerH - sh) / 2f, w - pad, headerTop + (headerH + sh) / 2f)
        labelTop = headerTop + headerH + 6f * d
        labelH = 16f * d
        stripTop = labelTop + labelH + 4f * d
        stripH = 78f * d

        val gridTop = stripTop + stripH + 8f * d
        val btnH = 42f * d
        val btnGap = 6f * d
        val colGap = 10f * d
        val colW = (contentW - colGap) / 2f
        val rightCol = contentLeft + colW + colGap
        editRect.set(contentLeft, gridTop, contentLeft + colW, gridTop + btnH)
        adjustRect.set(rightCol, gridTop, rightCol + colW, gridTop + btnH)
        val row2 = gridTop + btnH + btnGap
        openRect.set(contentLeft, row2, contentLeft + colW, row2 + btnH)
        hideRect.set(rightCol, row2, rightCol + colW, row2 + btnH)

        footerTop = row2 + btnH + 8f * d
        footerH = 40f * d
        if (positionAdjusting) {
            val half = (contentW - 8f * d) / 2f
            recenterRect.set(contentLeft, footerTop, contentLeft + half, footerTop + footerH)
            stopRect.set(contentLeft + half + 8f * d, footerTop, contentLeft + contentW, footerTop + footerH)
        } else {
            recenterRect.setEmpty()
            stopRect.set(contentLeft, footerTop, contentLeft + contentW, footerTop + footerH)
        }

        presetRects.clear()
        val shown = presets.take(MAX_PRESETS)
        if (shown.isNotEmpty()) {
            val gap = 8f * d
            val maxTile = 84f * d
            val tileW = min(maxTile, (contentW - gap * (shown.size - 1)) / shown.size)
            shown.forEachIndexed { index, preset ->
                val left = contentLeft + index * (tileW + gap)
                presetRects += RectF(left, stripTop, left + tileW, stripTop + stripH) to preset.id
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        computeRects()
        val d = density
        val contentLeft = pad
        val contentRight = w - pad

        // 卡片底：半透明深色 + 1dp 描边，圆角 16dp
        rect.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d)
        bgPaint.color = COLOR_CARD_BG
        canvas.drawRoundRect(rect, 16f * d, 16f * d, bgPaint)
        strokePaint.strokeWidth = 1f * d
        strokePaint.color = 0x3DFFFFFF
        canvas.drawRoundRect(rect, 16f * d, 16f * d, strokePaint)

        // 1. 显示准星 + 开关
        val headerCy = headerTop + headerH / 2f
        canvas.drawText("显示准星", contentLeft, baselineFor(titlePaint, headerCy), titlePaint)
        drawSwitch(canvas, d)

        // 2. 我的预设
        val labelCy = labelTop + labelH / 2f
        val labelBaseline = baselineFor(labelPaint, labelCy)
        canvas.drawText("我的预设", contentLeft, labelBaseline, labelPaint)
        val status = statusText
        if (status != null) {
            statusPaint.textAlign = Paint.Align.RIGHT
            val maxWidth = (contentRight - contentLeft) - labelPaint.measureText("我的预设") - 12f * d
            val shown = TextUtils.ellipsize(status, statusPaint, maxWidth.coerceAtLeast(0f), TextUtils.TruncateAt.END)
            canvas.drawText(shown.toString(), contentRight, labelBaseline, statusPaint)
            statusPaint.textAlign = Paint.Align.LEFT
        } else {
            hintPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("点选即切换", contentRight, labelBaseline, hintPaint)
            hintPaint.textAlign = Paint.Align.LEFT
        }
        drawPresetStrip(canvas, contentLeft, contentRight, d)

        // 3. 动作网格
        drawButton(canvas, editRect, "编辑当前准星", btnPaint, d)
        drawButton(
            canvas = canvas,
            target = adjustRect,
            text = if (positionAdjusting) "退出位置调整" else "位置调整",
            textPaint = if (positionAdjusting) btnActivePaint else btnPaint,
            d = d,
            active = positionAdjusting,
        )
        drawButton(canvas, openRect, "打开 App", btnPaint, d)
        drawButton(canvas, hideRect, "隐藏悬浮小窗", btnPaint, d)

        // 4. 底部：归中（仅位置调整中）+ 停止准星
        if (positionAdjusting) drawButton(canvas, recenterRect, "归中", btnPaint, d)
        drawButton(canvas, stopRect, "停止准星", stopPaint, d, danger = true)
    }

    private fun drawSwitch(canvas: Canvas, d: Float) {
        val radius = switchRect.height() / 2f
        fillPaint.color = if (reticleVisible) COLOR_ACCENT else COLOR_SWITCH_OFF
        canvas.drawRoundRect(switchRect, radius, radius, fillPaint)
        val knobR = 10f * d
        val knobX = if (reticleVisible) switchRect.right - 3f * d - knobR else switchRect.left + 3f * d + knobR
        fillPaint.color = COLOR_SWITCH_KNOB
        canvas.drawCircle(knobX, switchRect.centerY(), knobR, fillPaint)
    }

    private fun drawPresetStrip(canvas: Canvas, contentLeft: Float, contentRight: Float, d: Float) {
        if (presetRects.isEmpty()) {
            canvas.drawText(
                "还没有可切换的自定义预设",
                (contentLeft + contentRight) / 2f,
                baselineFor(labelPaint, stripTop + stripH / 2f),
                labelPaint.also { it.textAlign = Paint.Align.CENTER },
            )
            labelPaint.textAlign = Paint.Align.LEFT
            return
        }
        for ((tile, id) in presetRects) {
            val preset = presets.firstOrNull { it.id == id } ?: continue
            val active = id == activePresetId
            rect.set(tile)
            fillPaint.color = if (active) COLOR_TILE_ACTIVE_BG else COLOR_TILE_BG
            canvas.drawRoundRect(rect, 12f * d, 12f * d, fillPaint)
            strokePaint.strokeWidth = (if (active) 1.5f else 1f) * d
            strokePaint.color = if (active) COLOR_ACCENT else 0x1FFFFFFF
            canvas.drawRoundRect(rect, 12f * d, 12f * d, strokePaint)

            val previewSize = 38f * d
            val cx = tile.centerX()
            val cy = tile.top + 8f * d + previewSize / 2f
            val geometry = CrosshairRenderer.computeGeometry(preset.content.shape, preset.content.params)
            if (geometry.halfExtentDp > 0f) {
                val pxPerDp = (previewSize / 2f) / geometry.halfExtentDp
                CrosshairRenderer.draw(canvas, geometry, preset.content.params, cx, cy, pxPerDp)
            }

            val namePaint = if (active) tileNameActivePaint else tileNamePaint
            val maxWidth = tile.width() - 8f * d
            val name = TextUtils.ellipsize(preset.name, namePaint, maxWidth, TextUtils.TruncateAt.END).toString()
            namePaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                name,
                cx,
                baselineFor(namePaint, tile.bottom - 16f * d),
                namePaint,
            )
            namePaint.textAlign = Paint.Align.LEFT
        }
    }

    private fun drawButton(
        canvas: Canvas,
        target: RectF,
        text: String,
        textPaint: Paint,
        d: Float,
        active: Boolean = false,
        danger: Boolean = false,
    ) {
        val current = target
        rect.set(current)
        fillPaint.color = when {
            danger -> COLOR_DANGER_BG
            active -> COLOR_TILE_ACTIVE_BG
            else -> COLOR_TILE_BG
        }
        canvas.drawRoundRect(rect, 12f * d, 12f * d, fillPaint)
        strokePaint.strokeWidth = 1f * d
        strokePaint.color = when {
            danger -> COLOR_DANGER_LINE
            active -> COLOR_ACCENT
            else -> 0x1FFFFFFF
        }
        canvas.drawRoundRect(rect, 12f * d, 12f * d, strokePaint)
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(text, current.centerX(), baselineFor(textPaint, current.centerY()), textPaint)
        textPaint.textAlign = Paint.Align.LEFT
    }

    private fun baselineFor(paint: Paint, centerY: Float): Float =
        centerY - (paint.descent() + paint.ascent()) / 2f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onUserActivity?.invoke()
                return true
            }
            MotionEvent.ACTION_OUTSIDE -> {
                onOutsideTouch?.invoke()
                return true
            }
            MotionEvent.ACTION_UP -> {
                onUserActivity?.invoke()
                val action = hitTest(event.x, event.y)
                if (action != null) {
                    val hapticDone = if (hapticsEnabled) {
                        performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    } else {
                        false
                    }
                    Log.i(TAG, "menu action=$action haptic=$hapticDone enabled=$hapticsEnabled")
                    onAction?.invoke(action)
                }
                performClick()
                return true
            }
            MotionEvent.ACTION_MOVE -> return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun hitTest(x: Float, y: Float): BallMenuAction? {
        if (switchRect.contains(x, y)) return BallMenuAction.ToggleReticle
        for ((tile, id) in presetRects) {
            if (tile.contains(x, y)) return BallMenuAction.SelectPreset(id)
        }
        if (editRect.contains(x, y)) return BallMenuAction.EditCurrent
        if (adjustRect.contains(x, y)) return BallMenuAction.TogglePositionAdjust
        if (openRect.contains(x, y)) return BallMenuAction.OpenApp
        if (hideRect.contains(x, y)) return BallMenuAction.HideBall
        if (positionAdjusting && recenterRect.contains(x, y)) return BallMenuAction.Recenter
        if (stopRect.contains(x, y)) return BallMenuAction.Stop
        return null
    }

    companion object {
        private const val TAG = "SightCraftOverlay"

        /** M2-04：状态文案展示时长（ms）。 */
        private const val STATUS_DURATION_MS = 1_600L

        /** 菜单宽度（dp）。 */
        const val WIDTH_DP = 300f

        /** 菜单高度（dp）：14 + 40 + 6 + 16 + 4 + 78 + 8 + (42×2 + 6) + 8 + 40 + 14 = 318。 */
        const val HEIGHT_DP = 318f

        /** 菜单最多展示的预设个数（免费版自定义上限 3；多出的不留入口，V1 预设库管理）。 */
        private const val MAX_PRESETS = 4

        private const val COLOR_CARD_BG = 0xF2131A28.toInt()
        private const val COLOR_INK = 0xFFF1F5F9.toInt()
        private const val COLOR_INK_2 = 0xFFE2E8F0.toInt()
        private const val COLOR_MUTED = 0xFF93A3B8.toInt()
        private const val COLOR_SUBTLE = 0xFF7C8DA4.toInt()
        private const val COLOR_ACCENT = 0xFFFF7A33.toInt()
        private const val COLOR_DANGER = 0xFFFF8080.toInt()
        private const val COLOR_SWITCH_OFF = 0xFF334155.toInt()
        private const val COLOR_SWITCH_KNOB = 0xFFF8FAFC.toInt()
        private const val COLOR_TILE_BG = 0xFF1A2435.toInt()
        private const val COLOR_TILE_ACTIVE_BG = 0x38FF7A33.toInt()
        private const val COLOR_DANGER_BG = 0x2EFF5D5D.toInt()
        private const val COLOR_DANGER_LINE = 0x66FF5D5D.toInt()

        fun widthPx(density: Float): Int = ceil(WIDTH_DP * density).toInt().coerceAtLeast(1)

        fun heightPx(density: Float): Int = ceil(HEIGHT_DP * density).toInt().coerceAtLeast(1)
    }
}
