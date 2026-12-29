package com.sightcraft.core.data.codec

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * 二维码离线生成（M3-04，FR-03-04；PRD 8.1 指定 ZXing Core）。
 *
 * 纯 Java（ZXing Core 无 Android 依赖），输出 ARGB 像素矩阵，`:app` 直接 `Bitmap.createBitmap(pixels, …)` 上屏或画进分享卡片。
 * 不联网、不申请任何权限；纠错级别 M（约 15%），默认 4 模块标准静区（保证任何扫码器都能稳定识别）。
 */
object QrCodeEncoder {

    /** 编码结果：边长等于 [size] 的方阵，[pixels] 为行优先 ARGB（黑 `0xFF000000` / 白 `0xFFFFFFFF`）。 */
    class Matrix(val size: Int, val pixels: IntArray)

    const val DEFAULT_SIZE_PX = 640

    /**
     * 把 [text] 编码为二维码。
     *
     * 输出边长是「模块数 + 两侧静区」的整数倍（`≥ sizePx`，实际边长见 [Matrix.size]），每个模块像素等宽且静区左右对称——避免非整倍缩放导致高版本二维码的采样偏移。
     *
     * @param sizePx 期望的最小像素边长
     * @param marginModules 静区宽度（模块数），默认 4（QR 标准最小静区）
     * @return 编码失败（空内容 / 内容超出二维码容量 / 非法尺寸）返回 null，调用方展示占位而不是崩溃
     */
    fun encode(text: String, sizePx: Int = DEFAULT_SIZE_PX, marginModules: Int = 4): Matrix? {
        if (text.isEmpty() || sizePx <= 0) return null
        val hints = mapOf(
            EncodeHintType.MARGIN to marginModules,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val bitMatrix = try {
            // 第一遍用 1px 探测总模块数（含静区），再按整数倍模块尺寸精确渲染。
            val probe = render(text, sizePx = 1, hints)
            val totalModules = probe.width
            val multiple = maxOf(1, (sizePx + totalModules - 1) / totalModules)
            render(text, sizePx = totalModules * multiple, hints)
        } catch (e: WriterException) {
            return null
        } catch (e: IllegalArgumentException) {
            return null
        }
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                pixels[row + x] = if (bitMatrix.get(x, y)) COLOR_BLACK else COLOR_WHITE
            }
        }
        return Matrix(width, pixels)
    }

    private fun render(text: String, sizePx: Int, hints: Map<EncodeHintType, Any>): com.google.zxing.common.BitMatrix =
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)

    const val COLOR_BLACK: Int = 0xFF000000.toInt()
    const val COLOR_WHITE: Int = 0xFFFFFFFF.toInt()
}
