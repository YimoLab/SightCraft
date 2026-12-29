package com.sightcraft.core.data.codec

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * 二维码离线识别（M3-05 导入准星码，PRD FR-03-04 / AC-08）：ZXing Core `MultiFormatReader`，只识别 QR Code。
 *
 * 三条导入路径共用：
 * - 扫码：相机 `PreviewCallback` 的 NV21 帧只取 Y 平面 → [decodeLuminance]（旋转不影响 QR 定位，无需转正）；
 * - 相册识别：图片解码为 ARGB 像素 → [decodeArgb]（调用方先把边长缩到 ≤1600px，避免大图内存与耗时）；
 * - 粘贴：不经过本类（纯文本直接 [CrossCode.decode]）。
 *
 * 锐利大图兜底：屏幕截图 / 生成的二维码像素边界是硬跳变，ZXing 定位器在纯锐利大图上偶发误判（W5 记录），
 * 首次识别失败后用 3×3 均值模糊重试一次（等价相机成像的边缘过渡）。任何异常都转为 `null`，不崩溃。
 */
object QrCodeDecoder {

    private val HINTS: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    /**
     * 从亮度平面识别二维码。
     *
     * @param luminance 亮度数据（NV21 的 Y 平面或 [decodeArgb] 转换结果），按行优先排列
     * @param width 有效宽度（像素）
     * @param height 有效高度（像素）
     * @param rowStride 每行字节步长（NV21 相机帧通常等于 width；带对齐填充时大于 width）
     * @return 识别到的二维码文本；未识别或输入非法返回 `null`
     */
    fun decodeLuminance(
        luminance: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int = width,
    ): String? {
        if (width <= 0 || height <= 0 || rowStride < width) return null
        if (luminance.size < rowStride * height) return null
        val direct = PlanarYUVLuminanceSource(luminance, rowStride, height, 0, 0, width, height, false)
        decodeSource(direct)?.let { return it }
        // 兜底：3×3 均值模糊后重试（锐利截图 / 生成图）
        val blurred = blur3x3(luminance, width, height, rowStride)
        return decodeSource(PlanarYUVLuminanceSource(blurred, width, height, 0, 0, width, height, false))
    }

    /**
     * 从 ARGB 像素识别二维码（相册图片）。
     *
     * @param argb ARGB_8888 像素（长度至少 width × height）
     */
    fun decodeArgb(argb: IntArray, width: Int, height: Int): String? {
        if (width <= 0 || height <= 0 || argb.size < width * height) return null
        val luminance = ByteArray(width * height)
        for (i in 0 until width * height) {
            val p = argb[i]
            val alpha = (p ushr 24) and 0xFF
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            // 透明像素按白底合成，避免 PNG 透明底把二维码全变黑
            val rr = if (alpha == 255) r else (r * alpha + 255 * (255 - alpha)) / 255
            val gg = if (alpha == 255) g else (g * alpha + 255 * (255 - alpha)) / 255
            val bb = if (alpha == 255) b else (b * alpha + 255 * (255 - alpha)) / 255
            luminance[i] = ((rr * 299 + gg * 587 + bb * 114) / 1000).toByte()
        }
        return decodeLuminance(luminance, width, height)
    }

    private fun decodeSource(source: PlanarYUVLuminanceSource): String? {
        return try {
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply { setHints(HINTS) }
            reader.decodeWithState(bitmap).text
        } catch (_: Exception) {
            null
        }
    }

    /** 3×3 均值模糊（边界复制），输入按 [rowStride] 取有效 [width] 列，输出紧凑排列。 */
    internal fun blur3x3(luminance: ByteArray, width: Int, height: Int, rowStride: Int): ByteArray {
        val out = ByteArray(width * height)
        for (y in 0 until height) {
            val y0 = (y - 1).coerceAtLeast(0)
            val y1 = (y + 1).coerceAtMost(height - 1)
            for (x in 0 until width) {
                val x0 = (x - 1).coerceAtLeast(0)
                val x1 = (x + 1).coerceAtMost(width - 1)
                var sum = 0
                for (yy in y0..y1) {
                    val base = yy * rowStride
                    for (xx in x0..x1) {
                        sum += luminance[base + xx].toInt() and 0xFF
                    }
                }
                out[y * width + x] = (sum / ((y1 - y0 + 1) * (x1 - x0 + 1))).toByte()
            }
        }
        return out
    }
}
