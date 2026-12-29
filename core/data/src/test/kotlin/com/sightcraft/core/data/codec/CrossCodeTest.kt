package com.sightcraft.core.data.codec

import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * M3-03 准星码编解码单测：PRD 15.2 样例逐字节一致、CRC 检错、截断 / 非本产品 / 越界 / 版本兼容（FR-03-04 / FR-03-07）。
 */
class CrossCodeTest {

    private val sampleCode =
        "SC1.eyJ2IjoxLCJuIjoi57qi54K55ZyIIiwicyI6ImRvdF9yaW5nIiwicCI6eyJjIjoiI0ZGM0IzMCIsInNpemUiOjE4LCJ0IjozLCJvIjoxLCJvYyI6IiMwMDAwMDAiLCJnIjozMCwiYSI6MTAwfSwicG9zIjp7ImR4IjowLjAsImR5IjowLjAsImFuY2hvciI6ImNlbnRlciJ9fQ.9520"

    private val sampleJson =
        """{"v":1,"n":"红点圈","s":"dot_ring","p":{"c":"#FF3B30","size":18,"t":3,"o":1,"oc":"#000000","g":30,"a":100},"pos":{"dx":0.0,"dy":0.0,"anchor":"center"}}"""

    private val sampleParams = ReticleParams(
        color = "#FF3B30",
        size = 18,
        thickness = 3,
        outline = 1,
        outlineColor = "#000000",
        gap = 30,
        alpha = 100,
    )

    /** 用任意 JSON 文本构造带合法 CRC 的准星码（绕过编码端的合法性校验，专测解码端）。 */
    private fun codeOf(json: String): String {
        val bytes = json.encodeToByteArray()
        val body = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return "SC1.$body.${Crc16Ccitt.format(bytes)}"
    }

    private fun failureOf(input: String): CrossCode.Result.Failure {
        val result = CrossCode.decode(input)
        assertTrue("应解码失败: $result", result is CrossCode.Result.Failure)
        return result as CrossCode.Result.Failure
    }

    private fun successOf(input: String): CrossCode.Decoded {
        val result = CrossCode.decode(input)
        assertTrue("应解码成功: $result", result is CrossCode.Result.Success)
        return (result as CrossCode.Result.Success).code
    }

    // ---------------------------------------------------------------------------------------------
    // CRC16-CCITT
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `crc16 ccitt false matches standard check value`() {
        // CRC-16/CCITT-FALSE：poly 0x1021 init 0xFFFF 的公开校验向量
        assertEquals(0x29B1, Crc16Ccitt.compute("123456789".encodeToByteArray()))
        assertEquals("29B1", Crc16Ccitt.format("123456789".encodeToByteArray()))
        assertEquals(0xFFFF, Crc16Ccitt.compute(ByteArray(0)))
    }

    @Test
    fun `crc16 ccitt matches the PRD sample checksum`() {
        assertEquals(0x9520, Crc16Ccitt.compute(sampleJson.encodeToByteArray()))
        assertEquals("9520", Crc16Ccitt.format(sampleJson.encodeToByteArray()))
    }

    @Test
    fun `crc16 ccitt detects any single byte change`() {
        val original = sampleJson.encodeToByteArray()
        val originalCrc = Crc16Ccitt.compute(original)
        for (index in original.indices) {
            val mutated = original.copyOf()
            mutated[index] = (mutated[index].toInt() xor 0x01).toByte()
            assertTrue("第 $index 字节改动后 CRC 应变化", Crc16Ccitt.compute(mutated) != originalCrc)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // 编码 / 解码：PRD 样例与往返
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `encode of the PRD sample preset reproduces the sample code byte for byte`() {
        val encoded = CrossCode.encode(
            name = "红点圈",
            shape = ReticleShape.DOT_RING,
            params = sampleParams,
        )
        assertEquals(sampleCode, encoded)
        // 解码出的 JSON 与样例原文完全一致
        val parts = sampleCode.split('.')
        val bytes = Base64.getUrlDecoder().decode(parts[1])
        assertEquals(sampleJson, bytes.decodeToString())
    }

    @Test
    fun `decode parses the PRD sample`() {
        val decoded = successOf(sampleCode)
        assertEquals("红点圈", decoded.name)
        assertEquals(ReticleShape.DOT_RING, decoded.shape)
        assertEquals(sampleParams, decoded.params)
        assertEquals(0.0, decoded.position.dx, 0.0)
        assertEquals(0.0, decoded.position.dy, 0.0)
        assertEquals("center", decoded.position.anchor)
        assertEquals(1, decoded.version)
        assertFalse(decoded.newerVersion)
    }

    @Test
    fun `encode then decode round trips all shapes and parameter extremes`() {
        val shapes = ReticleShape.entries
        val paramsList = listOf(
            ReticleParams(), // 默认值
            ReticleParams(
                color = "#0A84FF",
                size = ReticleLimitsMinMax.SIZE_MIN,
                thickness = ReticleLimitsMinMax.THICKNESS_MIN,
                outline = 0,
                outlineColor = "#FFFFFF",
                gap = 0,
                alpha = 20,
            ),
            ReticleParams(
                color = "#BF5AF2",
                size = ReticleLimitsMinMax.SIZE_MAX,
                thickness = ReticleLimitsMinMax.THICKNESS_MAX,
                outline = 6,
                outlineColor = "#000000",
                gap = 50,
                alpha = 100,
            ),
        )
        shapes.forEachIndexed { index, shape ->
            paramsList.forEach { params ->
                val code = CrossCode.encode(name = "测试·$index", shape = shape, params = params)
                val decoded = successOf(code)
                assertEquals("测试·$index", decoded.name)
                assertEquals(shape, decoded.shape)
                assertEquals(params, decoded.params)
                assertFalse(decoded.newerVersion)
            }
        }
    }

    @Test
    fun `round trip preserves emoji and max length names`() {
        val emojiName = "🎯瞄准"
        assertEquals(emojiName, successOf(CrossCode.encode(emojiName, ReticleShape.CROSS, sampleParams)).name)
        val maxLengthName = "准星Ab🎯准星Ab🎯"
        assertEquals(10, maxLengthName.codePointCount(0, maxLengthName.length))
        assertEquals(maxLengthName, successOf(CrossCode.encode(maxLengthName, ReticleShape.TEE, sampleParams)).name)
    }

    @Test
    fun `round trip keeps position offsets and anchor`() {
        val position = CrossCode.Position(dx = 0.125, dy = -0.0625, anchor = "center")
        val code = CrossCode.encode("偏移", ReticleShape.DOT, sampleParams, position)
        val decoded = successOf(code)
        assertEquals(0.125, decoded.position.dx, 0.0)
        assertEquals(-0.0625, decoded.position.dy, 0.0)
        assertEquals("center", decoded.position.anchor)
    }

    @Test
    fun `encode from preset and back to preset`() {
        val preset = Preset(
            id = "builtin-red-dot",
            name = "红点圈",
            shape = ReticleShape.DOT_RING,
            params = sampleParams,
            isBuiltin = true,
            createdAt = 1000L,
            updatedAt = 2000L,
            sortOrder = 1,
        )
        val decoded = successOf(CrossCode.encode(preset))
        val restored = with(CrossCode) { decoded.toPreset(id = "new-id", createdAt = 3000L) }
        assertEquals("new-id", restored.id)
        assertEquals("红点圈", restored.name)
        assertEquals(ReticleShape.DOT_RING, restored.shape)
        assertEquals(sampleParams, restored.params)
        assertFalse(restored.isBuiltin)
        assertEquals(3000L, restored.createdAt)
        assertEquals(3000L, restored.updatedAt)
    }

    @Test
    fun `v1 code ignores rotation and animation fields from params`() {
        val params = sampleParams.copy(rotation = 90, animation = ReticleAnimation.BREATHING)
        val decoded = successOf(CrossCode.encode("旋转", ReticleShape.CROSS_RING, params))
        // v1 准星码不含 V1 参数，解码后取默认值
        assertEquals(0, decoded.params.rotation)
        assertEquals(ReticleAnimation.NONE, decoded.params.animation)
        assertEquals(params.copy(rotation = 0, animation = ReticleAnimation.NONE), decoded.params)
    }

    @Test
    fun `input with surrounding whitespace and newlines is accepted`() {
        assertEquals("红点圈", successOf("  \n$sampleCode\r\n\t ").name)
    }

    @Test
    fun `lowercase checksum is accepted`() {
        val code = codeOf("""{"v":1,"n":"lower","s":"dot"}""")
        assertTrue("构造的校验段应含字母以便验证大小写", code.takeLast(4) == "ACCE")
        val lower = code.dropLast(4) + "acce"
        assertEquals("lower", successOf(lower).name)
    }

    // ---------------------------------------------------------------------------------------------
    // 错误：非准星码 / 截断 / 损坏 / CRC
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `plain text and empty input are rejected as not a cross code`() {
        assertEquals(CrossCode.Error.NOT_CROSSCODE, failureOf("").error)
        assertEquals(CrossCode.Error.NOT_CROSSCODE, failureOf("   ").error)
        assertEquals(CrossCode.Error.NOT_CROSSCODE, failureOf("hello world").error)
        assertEquals(CrossCode.Error.NOT_CROSSCODE, failureOf("https://example.com/SC1.abc.1234").error)
        assertEquals(CrossCode.Error.NOT_CROSSCODE, failureOf("ABC.eyJ2IjoxfQ.0000").error)
    }

    @Test
    fun `other envelope versions are reported as unsupported`() {
        assertEquals(CrossCode.Error.UNSUPPORTED_VERSION, failureOf("SC2.eyJ2IjoyfQ.1234").error)
        val message = failureOf("SC2.eyJ2IjoyfQ.1234").message
        assertTrue(message.contains("升级"))
    }

    @Test
    fun `truncated codes are rejected as malformed`() {
        // 缺校验段
        assertEquals(CrossCode.Error.MALFORMED, failureOf(sampleCode.substringBeforeLast('.')).error)
        // 校验段长度不足
        assertEquals(CrossCode.Error.MALFORMED, failureOf(sampleCode.dropLast(2)).error)
        // 校验段非十六进制
        assertEquals(CrossCode.Error.MALFORMED, failureOf(sampleCode.dropLast(4) + "95ZZ").error)
        // 缺数据段
        assertEquals(CrossCode.Error.MALFORMED, failureOf("SC1..9520").error)
        // 多出一段
        assertEquals(CrossCode.Error.MALFORMED, failureOf("$sampleCode.extra").error)
        // 截断数据段（Base64 仍可解码但 CRC 不符）
        val truncatedBody = failureOf(sampleCode.substring(0, sampleCode.length - 12) + ".9520")
        assertTrue(
            "截断后应为格式或校验错误: $truncatedBody",
            truncatedBody.error == CrossCode.Error.MALFORMED || truncatedBody.error == CrossCode.Error.CRC_MISMATCH,
        )
    }

    @Test
    fun `invalid base64 body is rejected as malformed`() {
        assertEquals(CrossCode.Error.MALFORMED, failureOf("SC1.@@@not-base64@@@.9520").error)
        assertEquals(CrossCode.Error.MALFORMED, failureOf("SC1.abc+def/ghi.9520").error) // 标准 Base64 字符不属于 URL 安全字母表
    }

    @Test
    fun `oversized input is rejected`() {
        val huge = "SC1." + "A".repeat(CrossCode.MAX_CODE_LENGTH) + ".9520"
        assertEquals(CrossCode.Error.MALFORMED, failureOf(huge).error)
    }

    @Test
    fun `any single character corruption in the body is caught by crc`() {
        val prefix = "SC1."
        val parts = sampleCode.split('.')
        val body = parts[1]
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        // 抽样若干位置：把该字符换成字母表中另一个字符 → 要么 Base64 解出不同字节被 CRC 拦下，要么长度非法
        listOf(0, 5, 17, 40, 80, body.length - 1).forEach { index ->
            val replacement = alphabet[(alphabet.indexOf(body[index]) + 1) % alphabet.length]
            val mutated = prefix + body.substring(0, index) + replacement + body.substring(index + 1) + "." + parts[2]
            val failure = failureOf(mutated)
            assertNotNull(failure)
            assertTrue(
                "位置 $index 篡改应被拒绝，实际: $failure",
                failure.error == CrossCode.Error.CRC_MISMATCH || failure.error == CrossCode.Error.MALFORMED,
            )
        }
    }

    @Test
    fun `tampered checksum is rejected as crc mismatch`() {
        val wrong = sampleCode.dropLast(4) + "9521"
        val failure = failureOf(wrong)
        assertEquals(CrossCode.Error.CRC_MISMATCH, failure.error)
        assertTrue(failure.message.contains("校验失败"))
        assertTrue(failure.message.contains("重新复制"))
    }

    @Test
    fun `valid crc but invalid json is rejected`() {
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("not-json-at-all")).error)
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("""{"v":1,"n":""")).error)
        // 缺少必填字段 v / n / s
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("""{"n":"x","s":"dot"}""")).error)
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("""{"v":1,"s":"dot"}""")).error)
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("""{"v":1,"n":"x"}""")).error)
        // 字段类型错误
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(codeOf("""{"v":1,"n":"x","s":"dot","p":{"size":"big"}}""")).error)
    }

    @Test
    fun `non utf8 json bytes with valid crc are rejected`() {
        val bytes = byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0xFD.toByte())
        val body = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        val code = "SC1.$body.${Crc16Ccitt.format(bytes)}"
        assertEquals(CrossCode.Error.INVALID_JSON, failureOf(code).error)
    }

    // ---------------------------------------------------------------------------------------------
    // 错误：字段范围
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `out of range fields are rejected with field details`() {
        val json = """{"v":1,"n":"越界","s":"cross","p":{"c":"#FF3B30","size":201,"t":0,"o":7,"oc":"red","g":51,"a":10}}"""
        val failure = failureOf(codeOf(json))
        assertEquals(CrossCode.Error.INVALID_FIELD, failure.error)
        val detail = failure.detail.orEmpty()
        assertTrue(detail.contains("大小 201"))
        assertTrue(detail.contains("粗细 0"))
        assertTrue(detail.contains("描边 7"))
        assertTrue(detail.contains("留空 51"))
        assertTrue(detail.contains("透明度 10"))
        assertTrue(detail.contains("主色") || detail.contains("描边色"))
    }

    @Test
    fun `invalid main color is rejected`() {
        val json = """{"v":1,"n":"颜色","s":"dot","p":{"c":"#GGGGGG","size":24,"t":3,"o":1,"oc":"#000000","g":30,"a":100}}"""
        val failure = failureOf(codeOf(json))
        assertEquals(CrossCode.Error.INVALID_FIELD, failure.error)
        assertTrue(failure.detail.orEmpty().contains("主色"))
    }

    @Test
    fun `unknown shape is rejected`() {
        val json = """{"v":1,"n":"未知","s":"star","p":{"c":"#FF3B30","size":24,"t":3,"o":1,"oc":"#000000","g":30,"a":100}}"""
        val failure = failureOf(codeOf(json))
        assertEquals(CrossCode.Error.INVALID_FIELD, failure.error)
        assertTrue(failure.detail.orEmpty().contains("star"))
    }

    @Test
    fun `name bounds are enforced on decode`() {
        val blank = """{"v":1,"n":"   ","s":"dot"}"""
        assertEquals(CrossCode.Error.INVALID_FIELD, failureOf(codeOf(blank)).error)
        val tooLong = """{"v":1,"n":"${"准".repeat(17)}","s":"dot"}"""
        val failure = failureOf(codeOf(tooLong))
        assertEquals(CrossCode.Error.INVALID_FIELD, failure.error)
        assertTrue(failure.detail.orEmpty().contains("16"))

        val maxLength = """{"v":1,"n":"${"准".repeat(16)}","s":"dot"}"""
        assertEquals(16, successOf(codeOf(maxLength)).name.length)
    }

    @Test
    fun `encode rejects invalid input`() {
        assertThrows(IllegalArgumentException::class.java) {
            CrossCode.encode("", ReticleShape.DOT, sampleParams)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrossCode.encode("准".repeat(17), ReticleShape.DOT, sampleParams)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrossCode.encode("越界", ReticleShape.DOT, sampleParams.copy(size = 201))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrossCode.encode("越界", ReticleShape.DOT, sampleParams.copy(outline = 7))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CrossCode.encode("越界", ReticleShape.DOT, sampleParams.copy(color = "#12345"))
        }
    }

    @Test
    fun `missing params and position nodes fall back to defaults`() {
        val minimal = """{"v":1,"n":"极简","s":"tee"}"""
        val decoded = successOf(codeOf(minimal))
        assertEquals("极简", decoded.name)
        assertEquals(ReticleShape.TEE, decoded.shape)
        assertEquals(ReticleParams(), decoded.params)
        assertEquals(CrossCode.Position(), decoded.position)
    }

    // ---------------------------------------------------------------------------------------------
    // 版本兼容（FR-03-07）
    // ---------------------------------------------------------------------------------------------

    @Test
    fun `newer version code is accepted with warning and unknown fields ignored`() {
        val json = """{"v":2,"n":"未来","s":"corner","p":{"c":"#00E5FF","size":30,"t":4,"o":2,"oc":"#000000","g":25,"a":80,"glow":0.6,"rot":45},"pos":{"dx":0.0,"dy":0.0,"anchor":"center","snap":true},"theme":"aurora","extra":{"a":[1,2,3]}}"""
        val decoded = successOf(codeOf(json))
        assertEquals("未来", decoded.name)
        assertEquals(ReticleShape.CORNER, decoded.shape)
        assertEquals(2, decoded.version)
        assertTrue(decoded.newerVersion)
        assertEquals("#00E5FF", decoded.params.color)
        assertEquals(30, decoded.params.size)
        assertEquals(4, decoded.params.thickness)
        assertEquals(2, decoded.params.outline)
        assertEquals(25, decoded.params.gap)
        assertEquals(80, decoded.params.alpha)
    }

    @Test
    fun `v1 code with unknown fields is accepted silently`() {
        val json = """{"v":1,"n":"兼容","s":"dot_ring","future":123,"p":{"c":"#FF3B30","size":18,"t":3,"o":1,"oc":"#000000","g":30,"a":100,"x":1},"pos":{"dx":0.0,"dy":0.0,"anchor":"center","y":"z"}}"""
        val decoded = successOf(codeOf(json))
        assertEquals("兼容", decoded.name)
        assertEquals(1, decoded.version)
        assertFalse(decoded.newerVersion)
    }

    @Test
    fun `newer version still enforces known field ranges`() {
        val json = """{"v":2,"n":"越界","s":"dot","p":{"c":"#FF3B30","size":500,"t":3,"o":1,"oc":"#000000","g":30,"a":100}}"""
        assertEquals(CrossCode.Error.INVALID_FIELD, failureOf(codeOf(json)).error)
    }

    @Test
    fun `version zero or negative is rejected`() {
        assertEquals(CrossCode.Error.INVALID_FIELD, failureOf(codeOf("""{"v":0,"n":"旧","s":"dot"}""")).error)
        assertEquals(CrossCode.Error.INVALID_FIELD, failureOf(codeOf("""{"v":-1,"n":"旧","s":"dot"}""")).error)
    }

    @Test
    fun `non finite position offsets are rejected`() {
        // JSON 数字溢出（1e999 → 非有限值）：解析阶段拒绝或字段校验拒绝，均不得导入
        val json = """{"v":1,"n":"偏移","s":"dot","pos":{"dx":1e999,"dy":0.0,"anchor":"center"}}"""
        val overflow = failureOf(codeOf(json))
        assertTrue(
            "溢出偏移应被拒绝: $overflow",
            overflow.error == CrossCode.Error.INVALID_JSON || overflow.error == CrossCode.Error.INVALID_FIELD,
        )
        val blankAnchor = """{"v":1,"n":"偏移","s":"dot","pos":{"dx":0.0,"dy":0.0,"anchor":"  "}}"""
        assertEquals(CrossCode.Error.INVALID_FIELD, failureOf(codeOf(blankAnchor)).error)
    }

    @Test
    fun `non canonical base64url body is rejected`() {
        // 省略填充的 URL 安全编码是唯一规范形式：带 '=' 或非零尾比特（末位字符改动）都必须拒绝
        val parts = sampleCode.split('.')
        val jsonBytes = Base64.getUrlDecoder().decode(parts[1])
        val padded = Base64.getUrlEncoder().encodeToString(jsonBytes) // 含 '=' 填充且为 /+
        val paddedCode = "SC1.$padded.${Crc16Ccitt.format(jsonBytes)}"
        assertEquals(CrossCode.Error.MALFORMED, failureOf(paddedCode).error)

        // 构造「末位字符改一个但解出字节相同」的非规范写法：如不接受则该字符损坏必被识别
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val body = parts[1]
        val last = body.last()
        val lastIndex = alphabet.indexOf(last)
        val nonCanonicalLast = alphabet[(lastIndex and 0x3C) or ((lastIndex + 1) and 0x03)]
        if (nonCanonicalLast != last) {
            val mutated = "SC1." + body.dropLast(1) + nonCanonicalLast + "." + parts[2]
            assertEquals(CrossCode.Error.MALFORMED, failureOf(mutated).error)
        }
    }

    private object ReticleLimitsMinMax {
        const val SIZE_MIN = 8
        const val SIZE_MAX = 200
        const val THICKNESS_MIN = 1
        const val THICKNESS_MAX = 20
    }
}
