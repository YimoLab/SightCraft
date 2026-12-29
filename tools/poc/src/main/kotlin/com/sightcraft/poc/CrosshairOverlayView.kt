package com.sightcraft.poc

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/** PoC 用悬浮准星：圆环 + 中心点 + 四向刻度，绘制在仅包围盒大小的窗口内（不铺满）。 */
class CrosshairOverlayView(context: Context) : View(context) {

    private val density = resources.displayMetrics.density
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        color = Color.parseColor("#FF3B30")
    }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val ring = 16f * density
        canvas.drawCircle(cx, cy, ring, stroke)
        // 四向刻度：环外侧 4dp 起，长 8dp
        val inner = ring + 4f * density
        val outer = inner + 8f * density
        canvas.drawLine(cx, cy - inner, cx, cy - outer, stroke)
        canvas.drawLine(cx, cy + inner, cx, cy + outer, stroke)
        canvas.drawLine(cx - inner, cy, cx - outer, cy, stroke)
        canvas.drawLine(cx + inner, cy, cx + outer, cy, stroke)
        canvas.drawCircle(cx, cy, 2.5f * density, dot)
    }
}
