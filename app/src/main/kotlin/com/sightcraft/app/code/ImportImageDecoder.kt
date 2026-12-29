package com.sightcraft.app.code

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.scale
import com.sightcraft.core.data.codec.QrCodeDecoder

/**
 * 相册识别（M3-05，D2）：系统 Photo Picker 返回的图片 URI → 缩放解码 → ARGB 像素 → [QrCodeDecoder]。
 *
 * 免存储 / 媒体权限（Photo Picker 只授予所选图片的临时读取权）；先按 `inSampleSize` 采样，再限制最长边 ≤ [MAX_DIMENSION]，
 * 避免大图 OOM 与识别耗时过长。任何读取失败都返回 null，由界面提示「未识别到」。
 */
object ImportImageDecoder {

    /** 解码前限制的最长边（像素）：1600 足以识别二维码，同时控制内存占用。 */
    const val MAX_DIMENSION = 1600

    /** 读取 [uri] 图片并识别其中的二维码；未识别或读取失败返回 null。 */
    fun decodeQr(context: Context, uri: Uri): String? {
        val bitmap = runCatching { loadBitmap(context, uri) }.getOrNull() ?: return null
        return try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            QrCodeDecoder.decodeArgb(pixels, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val rawWidth = bounds.outWidth
        val rawHeight = bounds.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) return null

        var sample = 1
        while (maxOf(rawWidth, rawHeight) / (sample * 2) >= MAX_DIMENSION) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val maxSide = maxOf(decoded.width, decoded.height)
        if (maxSide <= MAX_DIMENSION) return decoded
        val scale = MAX_DIMENSION.toFloat() / maxSide
        val scaled = decoded.scale(
            (decoded.width * scale).toInt().coerceAtLeast(1),
            (decoded.height * scale).toInt().coerceAtLeast(1),
            filter = true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }
}
