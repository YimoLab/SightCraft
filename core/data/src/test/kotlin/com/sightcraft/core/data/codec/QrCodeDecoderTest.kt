package com.sightcraft.core.data.codec

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

/**
 * M3-05 二维码识别验收（FR-03-04 / AC-08）：用生成的准星码二维码矩阵做往返识别，
 * 覆盖相册（ARGB）与扫码（NV21 亮度平面 + 行步长）两条识别路径，以及非法输入不崩溃。
 */
class QrCodeDecoderTest {

    private val prdSample =
        "SC1.eyJ2IjoxLCJuIjoi57qi54K55ZyIIiwicyI6ImRvdF9yaW5nIiwicCI6eyJjIjoiI0ZGM0IzMCIsInNpemUiOjE4LCJ0IjozLCJvIjoxLCJvYyI6IiMwMDAwMDAiLCJnIjozMCwiYSI6MTAwfSwicG9zIjp7ImR4IjowLjAsImR5IjowLjAsImFuY2hvciI6ImNlbnRlciJ9fQ.9520"

    private fun matrixFor(code: String, sizePx: Int = 512): QrCodeEncoder.Matrix {
        val matrix = QrCodeEncoder.encode(code, sizePx = sizePx)
        assertNotNull(matrix)
        return matrix!!
    }

    private fun argbToLuminance(argb: IntArray): ByteArray =
        ByteArray(argb.size) { i ->
            val p = argb[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            ((r * 299 + g * 587 + b * 114) / 1000).toByte()
        }

    @Test
    fun `decodeArgb reads encoded matrix back to the exact code`() {
        val matrix = matrixFor(prdSample)
        assertEquals(prdSample, QrCodeDecoder.decodeArgb(matrix.pixels, matrix.size, matrix.size))
    }

    @Test
    fun `decodeArgb round trips a cross code with chinese preset name`() {
        val code = CrossCode.encode(
            name = "薄荷 T 形",
            shape = ReticleShape.CROSS_RING,
            params = ReticleParams(color = "#00E5FF", size = 34, thickness = 2, outline = 1, gap = 25),
        )
        val matrix = matrixFor(code)
        assertEquals(code, QrCodeDecoder.decodeArgb(matrix.pixels, matrix.size, matrix.size))
    }

    @Test
    fun `decodeArgb treats transparent pixels as white background`() {
        val matrix = matrixFor(prdSample)
        val transparentWhite = IntArray(matrix.pixels.size) { i ->
            val p = matrix.pixels[i]
            if (p == QrCodeEncoder.COLOR_WHITE) 0x00FFFFFF else p
        }
        assertEquals(prdSample, QrCodeDecoder.decodeArgb(transparentWhite, matrix.size, matrix.size))
    }

    @Test
    fun `decodeLuminance handles camera frame row stride padding`() {
        val matrix = matrixFor(prdSample)
        val width = matrix.size
        val height = matrix.size
        val rowStride = width + 13
        val yPlane = ByteArray(rowStride * height) { 0x55 } // 填充字节模拟对齐 / 其它平面
        val lum = argbToLuminance(matrix.pixels)
        for (y in 0 until height) {
            System.arraycopy(lum, y * width, yPlane, y * rowStride, width)
        }
        assertEquals(prdSample, QrCodeDecoder.decodeLuminance(yPlane, width, height, rowStride))
    }

    @Test
    fun `decodeArgb reads a smaller rendered matrix`() {
        val matrix = matrixFor(prdSample, sizePx = 220)
        assertEquals(prdSample, QrCodeDecoder.decodeArgb(matrix.pixels, matrix.size, matrix.size))
    }

    @Test
    fun `invalid input sizes and random noise return null without throwing`() {
        assertNull(QrCodeDecoder.decodeLuminance(ByteArray(0), 0, 10))
        assertNull(QrCodeDecoder.decodeLuminance(ByteArray(100), 10, 10, rowStride = 4))
        assertNull(QrCodeDecoder.decodeLuminance(ByteArray(50), 10, 10))
        assertNull(QrCodeDecoder.decodeArgb(IntArray(0), 0, 0))
        assertNull(QrCodeDecoder.decodeArgb(IntArray(20), 10, 10))
        val random = Random(7)
        val noise = IntArray(256 * 256) { random.nextInt() or (0xFF shl 24) }
        assertNull(QrCodeDecoder.decodeArgb(noise, 256, 256))
    }

    @Test
    fun `blur3x3 keeps a uniform image unchanged`() {
        val width = 8
        val height = 6
        val src = ByteArray(width * height) { 0x80.toByte() }
        val out = QrCodeDecoder.blur3x3(src, width, height, width)
        assertEquals(width * height, out.size)
        assertEquals(true, out.all { (it.toInt() and 0xFF) == 0x80 })
    }
}
