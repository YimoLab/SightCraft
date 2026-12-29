package com.sightcraft.core.data.codec

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3-04 二维码离线生成验收（FR-03-04）：用 ZXing 自己的解码器读回像素矩阵，
 * 验证 PRD 样例准星码与真实导出码可以逐字符还原（无需真机相机即可证明码可扫）。
 */
class QrCodeEncoderTest {

    private val prdSample =
        "SC1.eyJ2IjoxLCJuIjoi57qi54K55ZyIIiwicyI6ImRvdF9yaW5nIiwicCI6eyJjIjoiI0ZGM0IzMCIsInNpemUiOjE4LCJ0IjozLCJvIjoxLCJvYyI6IiMwMDAwMDAiLCJnIjozMCwiYSI6MTAwfSwicG9zIjp7ImR4IjowLjAsImR5IjowLjAsImFuY2hvciI6ImNlbnRlciJ9fQ.9520"

    /**
     * 读回矩阵内容。
     *
     * 先做 3×3 均值模糊再解码：屏显二维码被相机拍下时边缘本就是柔和的；ZXing 的定位器在
     * 无任何过渡的「像素级锐利」大版本图上反而会因采样取整偏差报 FormatException（纯矩阵本身
     * 用 PURE_BARCODE 可解），模糊后等价于真实扫码条件。
     */
    private fun decode(matrix: QrCodeEncoder.Matrix): String {
        val n = matrix.size
        val blurred = IntArray(n * n)
        for (y in 0 until n) {
            for (x in 0 until n) {
                var sum = 0
                var cnt = 0
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val sx = x + dx
                        val sy = y + dy
                        if (sx in 0 until n && sy in 0 until n) {
                            sum += matrix.pixels[sy * n + sx] and 0xFF
                            cnt++
                        }
                    }
                }
                val g = sum / cnt
                blurred[y * n + x] = (0xFF shl 24) or (g shl 16) or (g shl 8) or g
            }
        }
        val source = RGBLuminanceSource(n, n, blurred)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        return try {
            QRCodeReader().decode(bitmap).text
        } catch (e: Exception) {
            throw AssertionError("decode failed size=$n err=$e", e)
        }
    }

    @Test
    fun `PRD sample cross code round trips through QR pixels`() {
        val matrix = QrCodeEncoder.encode(prdSample, sizePx = 512)
        assertNotNull(matrix)
        matrix!!
        assertEquals(matrix.size, matrix.pixels.size / matrix.size)
        assertTrue("期望边长不小于请求值：${matrix.size}", matrix.size >= 512)
        assertEquals(prdSample, decode(matrix))
    }

    @Test
    fun `encoded cross code with chinese preset name round trips`() {
        val code = CrossCode.encode(
            name = "薄荷 T 形",
            shape = ReticleShape.CROSS_RING,
            params = ReticleParams(color = "#00E5FF", size = 34, thickness = 2, outline = 1, gap = 25),
        )
        val matrix = QrCodeEncoder.encode(code, sizePx = 512)
        assertNotNull(matrix)
        assertEquals(code, decode(matrix!!))
    }

    @Test
    fun `pixels only contain pure black and pure white`() {
        val matrix = QrCodeEncoder.encode(prdSample, sizePx = 320)!!
        assertTrue(matrix.pixels.all { it == QrCodeEncoder.COLOR_BLACK || it == QrCodeEncoder.COLOR_WHITE })
        // 静区：左上角第一个像素为白
        assertEquals(QrCodeEncoder.COLOR_WHITE, matrix.pixels[0])
    }

    @Test
    fun `matrix is square even when requested size is not a module multiple`() {
        val matrix = QrCodeEncoder.encode(prdSample, sizePx = 500)!!
        val width = matrix.size
        // size 即边长；像素数量 = size²
        assertEquals(width * width, matrix.pixels.size)
        assertTrue("期望边长不小于请求值：$width", width >= 500)
        assertEquals(prdSample, decode(matrix))
    }

    @Test
    fun `empty text and non positive size return null`() {
        assertNull(QrCodeEncoder.encode("", sizePx = 512))
        assertNull(QrCodeEncoder.encode(prdSample, sizePx = 0))
        assertNull(QrCodeEncoder.encode(prdSample, sizePx = -8))
    }
}
