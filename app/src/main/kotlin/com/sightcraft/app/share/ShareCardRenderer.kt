package com.sightcraft.app.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.sightcraft.core.data.codec.QrCodeEncoder
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.overlay.CrosshairRenderer

/**
 * 分享卡片渲染器（M3-07，FR-08-01，PRD D11 提前至 MVP）。
 *
 * 离线用 Android Canvas 绘制 1080×1350 PNG 底图（长边 1350 ≥ 1080px 要求）：
 * 品牌渐变底 + 橙色柔光 + 票券描边 → 品牌头与编号 → 准星大图（与悬浮窗同一 `CrosshairRenderer` 几何）→
 * 名称与副标题 → 参数标签 → 二维码（`QrCodeEncoder` 离线生成）→ 品牌标语 / 准星码文本 → 底部水印。
 *
 * 纯函数式：不读写文件、不访问网络、不申请权限；调用方在后台线程调用（主线程 1080×1350 绘制约数十 ms，仍建议放到 IO）。
 */
object ShareCardRenderer {

    const val WIDTH = 1080
    const val HEIGHT = 1350

    /** 卡片输入。 */
    data class Input(
        val presetName: String,
        val shape: ReticleShape,
        val params: ReticleParams,
        val subtitle: String,
        val code: String,
        val serial: String,
        val badge: String,
        /** 免费版保留品牌水印；Pro 去水印（V1 会员权益，当前发布版本恒为 true）。 */
        val watermark: Boolean = true,
    )

    private const val COLOR_INK = 0xFFF8FAFC.toInt()
    private const val COLOR_INK_2 = 0xFFC6D0DD.toInt()
    private const val COLOR_MUTED = 0xFF93A3B8.toInt()
    private const val COLOR_SUBTLE = 0xFF7C8DA4.toInt()
    private const val COLOR_ACCENT = 0xFFFF7A33.toInt()
    private const val COLOR_BRAND = 0xFFFF6A1F.toInt()

    private const val SLOGAN = "准星工坊 · 你的准星，你做主。"

    fun render(input: Input): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // ---- 背景：深蓝纵向渐变 + 顶部橙色柔光 ----
        fill.shader = LinearGradient(
            0f, 0f, 0f, HEIGHT.toFloat(),
            intArrayOf(0xFF18243A.toInt(), 0xFF101928.toInt(), 0xFF0C131F.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), fill)
        fill.shader = RadialGradient(
            WIDTH * 0.5f, 150f, 680f,
            intArrayOf(0x55FF6A1F, 0x14FF6A1F, 0x00FF6A1F),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), fill)
        fill.shader = null

        // ---- 票券描边 ----
        val frame = RectF(34f, 34f, WIDTH - 34f, HEIGHT - 34f)
        stroke.strokeWidth = 3f
        stroke.color = 0x66FF7A33
        canvas.drawRoundRect(frame, 52f, 52f, stroke)
        stroke.strokeWidth = 1.5f
        stroke.color = 0x1FFFFFFF
        canvas.drawRoundRect(RectF(48f, 48f, WIDTH - 48f, HEIGHT - 48f), 42f, 42f, stroke)

        // ---- 品牌头：品牌标 + SIGHTCRAFT PASS + 编号 ----
        drawBrandMark(canvas, 86f, 82f, 62f, fill)
        val mono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        val passPaint = textPaint(28f, mono, COLOR_INK).apply { letterSpacing = 0.16f }
        canvas.drawText("SIGHTCRAFT PASS", 166f, 124f, passPaint)
        val serialPaint = textPaint(26f, Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL), COLOR_MUTED)
        serialPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(input.serial, WIDTH - 86f, 124f, serialPaint)
        serialPaint.textAlign = Paint.Align.LEFT

        // 预设徽标（右上，编号下方）
        if (input.badge.isNotEmpty()) {
            val badgePaint = textPaint(24f, Typeface.create("sans-serif", Typeface.BOLD), COLOR_ACCENT)
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFF7A33 }
            val bw = badgePaint.measureText(input.badge) + 36f
            val badgeRect = RectF(WIDTH - 86f - bw, 146f, WIDTH - 86f, 196f)
            canvas.drawRoundRect(badgeRect, 25f, 25f, badgeBg)
            canvas.drawText(input.badge, badgeRect.left + 18f, badgeRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f, badgePaint)
        }

        // ---- 准星大舞台 ----
        val stageCx = WIDTH / 2f
        val stageCy = 430f
        fill.shader = RadialGradient(
            stageCx, stageCy, 300f,
            intArrayOf(0x40FF6A1F, 0x10FF6A1F, 0x00FF6A1F),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(stageCx, stageCy, 300f, fill)
        fill.shader = null
        stroke.color = 0x1AFFFFFF
        stroke.strokeWidth = 2f
        canvas.drawCircle(stageCx, stageCy, 252f, stroke)
        stroke.color = 0x0FFFFFFF
        canvas.drawCircle(stageCx, stageCy, 176f, stroke)
        // 舞台十字参考线（四向短刻度）
        stroke.color = 0x24FFFFFF
        stroke.strokeWidth = 2f
        val tickIn = 292f
        val tickOut = 330f
        canvas.drawLine(stageCx, stageCy - tickOut, stageCx, stageCy - tickIn, stroke)
        canvas.drawLine(stageCx, stageCy + tickIn, stageCx, stageCy + tickOut, stroke)
        canvas.drawLine(stageCx - tickOut, stageCy, stageCx - tickIn, stageCy, stroke)
        canvas.drawLine(stageCx + tickIn, stageCy, stageCx + tickOut, stageCy, stroke)

        val geometry = CrosshairRenderer.computeGeometry(input.shape, input.params)
        if (geometry.halfExtentDp > 0f) {
            val pxPerDp = STAGE_HALF_PX / geometry.halfExtentDp
            CrosshairRenderer.draw(canvas, geometry, input.params, stageCx, stageCy, pxPerDp)
        }

        // ---- 名称 / 副标题 ----
        val namePaint = textPaint(84f, Typeface.create("sans-serif", Typeface.BOLD), COLOR_INK)
        namePaint.textAlign = Paint.Align.CENTER
        canvas.drawText(ellipsize(input.presetName, namePaint, 880f), stageCx, 790f, namePaint)

        val subPaint = textPaint(32f, Typeface.create("sans-serif", Typeface.NORMAL), COLOR_MUTED)
        subPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(ellipsize(input.subtitle, subPaint, 880f), stageCx, 848f, subPaint)
        subPaint.textAlign = Paint.Align.LEFT

        // ---- 参数标签：18dp / 粗 3 / 描边 1 / 颜色块 ----
        drawChips(canvas, input.params, stageCx, 898f, fill)

        // ---- 二维码票券（左侧白色圆角底）----
        val qrBoxLeft = 88f
        val qrBoxTop = 976f
        val qrBoxSize = 300f
        fill.color = Color.WHITE
        canvas.drawRoundRect(RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrBoxSize, qrBoxTop + qrBoxSize), 36f, 36f, fill)
        val qr = QrCodeEncoder.encode(input.code, sizePx = 252, marginModules = 2)
        if (qr != null) {
            val qrBitmap = Bitmap.createBitmap(qr.pixels, qr.size, qr.size, Bitmap.Config.ARGB_8888)
            val qrSize = 252f
            val qrLeft = qrBoxLeft + (qrBoxSize - qrSize) / 2f
            val qrTop = qrBoxTop + (qrBoxSize - qrSize) / 2f
            val dst = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
            canvas.drawBitmap(qrBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            qrBitmap.recycle()
        }

        // ---- 右侧：品牌标语 + 准星码文本 ----
        val colLeft = 432f
        val colRight = WIDTH - 88f
        val sloganPaint = textPaint(36f, Typeface.create("sans-serif", Typeface.BOLD), COLOR_INK)
        canvas.drawText("准星工坊", colLeft, 994f, sloganPaint)
        val subSloganPaint = textPaint(26f, Typeface.create("sans-serif", Typeface.NORMAL), COLOR_INK_2)
        canvas.drawText("你的准星，你做主。", colLeft, 1034f, subSloganPaint)
        val brandPaint = textPaint(20f, Typeface.create(Typeface.MONOSPACE, Typeface.BOLD), COLOR_ACCENT).apply {
            letterSpacing = 0.24f
        }
        canvas.drawText("SIGHTCRAFT · CROSSCODE", colLeft, 1072f, brandPaint)

        val codePaint = textPaint(19f, Typeface.MONOSPACE, COLOR_MUTED)
        val lines = wrapCode(input.code, codePaint, colRight - colLeft, maxLines = 6)
        var codeY = 1104f
        for (line in lines) {
            canvas.drawText(line, colLeft, codeY, codePaint)
            codeY += 28f
        }

        // ---- 底部：水印（免费版）/ 标语 ----
        val footerPaint = textPaint(24f, Typeface.create("sans-serif", Typeface.NORMAL), COLOR_SUBTLE)
        footerPaint.textAlign = Paint.Align.CENTER
        if (input.watermark) {
            canvas.drawText("由 准星工坊 SightCraft 生成 · 扫码或粘贴 CrossCode 导入", stageCx, 1302f, footerPaint)
        } else {
            canvas.drawText(SLOGAN, stageCx, 1302f, footerPaint)
        }
        footerPaint.textAlign = Paint.Align.LEFT

        return bitmap
    }

    private const val STAGE_HALF_PX = 224f

    private fun textPaint(sizePx: Float, typeface: Typeface, color: Int): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = sizePx
            this.typeface = typeface
            this.color = color
        }

    /** 品牌标：橙色渐变圆角方块 + 白色准星十字。 */
    private fun drawBrandMark(canvas: Canvas, left: Float, top: Float, size: Float, fill: Paint) {
        val rect = RectF(left, top, left + size, top + size)
        fill.shader = LinearGradient(
            left, top, left, top + size,
            intArrayOf(0xFFFF7E3A.toInt(), 0xFFF65F17.toInt()),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, size * 0.28f, size * 0.28f, fill)
        fill.shader = null
        fill.color = Color.WHITE
        val strokeW = size * 0.085f
        val cx = rect.centerX()
        val cy = rect.centerY()
        val armOuter = size * 0.30f
        val armInner = size * 0.11f
        canvas.drawRect(cx - strokeW / 2f, cy - armOuter, cx + strokeW / 2f, cy - armInner, fill)
        canvas.drawRect(cx - strokeW / 2f, cy + armInner, cx + strokeW / 2f, cy + armOuter, fill)
        canvas.drawRect(cx - armOuter, cy - strokeW / 2f, cx - armInner, cy + strokeW / 2f, fill)
        canvas.drawRect(cx + armInner, cy - strokeW / 2f, cx + armOuter, cy + strokeW / 2f, fill)
        canvas.drawCircle(cx, cy, size * 0.055f, fill)
    }

    /** 参数标签行：`18dp` `粗 3` `描边 1` + 主色圆点（整体水平居中）。 */
    private fun drawChips(canvas: Canvas, params: ReticleParams, centerX: Float, top: Float, fill: Paint) {
        val chipPaint = textPaint(28f, Typeface.create("sans-serif", Typeface.BOLD), COLOR_INK_2)
        val labels = listOf(
            "${params.size}dp",
            "粗 ${params.thickness}",
            "描边 ${params.outline}",
        )
        val chipH = 54f
        val padH = 26f
        val gap = 16f
        val widths = labels.map { chipPaint.measureText(it) + padH * 2f }
        val swatchW = 40f
        val total = widths.sum() + swatchW + gap * labels.size
        var x = centerX - total / 2f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1FFFFFFF }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = 0x2EFFFFFF
        }
        // 主色色块
        val colorInt = CrosshairRenderer.colorArgb(params.color, ReticleParams.DEFAULT_COLOR)
        fill.color = colorInt
        canvas.drawCircle(x + swatchW / 2f, top + chipH / 2f, swatchW / 2f, fill)
        val swatchBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x66FFFFFF
        }
        canvas.drawCircle(x + swatchW / 2f, top + chipH / 2f, swatchW / 2f, swatchBorder)
        x += swatchW + gap
        labels.forEachIndexed { i, label ->
            val w = widths[i]
            val rect = RectF(x, top, x + w, top + chipH)
            canvas.drawRoundRect(rect, chipH / 2f, chipH / 2f, bg)
            canvas.drawRoundRect(rect, chipH / 2f, chipH / 2f, border)
            canvas.drawText(label, x + padH, top + chipH / 2f - (chipPaint.descent() + chipPaint.ascent()) / 2f, chipPaint)
            x += w + gap
        }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + paint.measureText(ellipsis) > maxWidth) end--
        return text.substring(0, end) + ellipsis
    }

    /** 按实际字宽折行（最多 [maxLines] 行，最后一行超出加省略号）。 */
    private fun wrapCode(code: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val lines = ArrayList<String>(maxLines)
        var start = 0
        while (start < code.length && lines.size < maxLines) {
            var end = start + 1
            while (end < code.length && paint.measureText(code, start, end + 1) <= maxWidth) end++
            if (lines.size == maxLines - 1 && end < code.length) {
                var cut = end
                while (cut > start + 1 && paint.measureText(code, start, cut) + paint.measureText("…") > maxWidth) cut--
                lines += code.substring(start, cut) + "…"
                start = code.length
            } else {
                lines += code.substring(start, end)
                start = end
            }
        }
        if (lines.isEmpty()) lines += ""
        return lines
    }

    /** 预设主色（#RRGGBB → Color Int），供预览 swatch 使用。 */
    fun colorOf(params: ReticleParams): Int =
        CrosshairRenderer.colorArgb(params.color, ReticleParams.DEFAULT_COLOR)
}
