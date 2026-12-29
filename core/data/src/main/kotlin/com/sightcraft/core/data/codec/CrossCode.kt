package com.sightcraft.core.data.codec

import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleLimits
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Base64

/**
 * 准星码（CrossCode，M3-03，PRD FR-03-04 / FR-03-07 / 附录 15.2）。
 *
 * 格式：`SC1.<Base64URL(UTF-8 JSON，去填充)>.<CRC16-CCITT 大写十六进制>`
 * - 前缀固定 `SC1`，三段以英文句点分隔；
 * - CRC16-CCITT（多项式 0x1021，初值 0xFFFF）对 JSON **原始字节** 计算，见 [Crc16Ccitt]；
 * - 解码顺序：切分三段 → 校验段格式与 Base64URL → 先校验 CRC → 再解析 JSON → 最后校验版本 / 字段范围；
 *   任一步失败返回 [CrossCodeResult.Failure]，不产生半成品数据；
 * - 版本兼容（FR-03-07）：`v > 1` 的码忽略未知字段继续解析，并在结果 [DecodedCrossCode.newerVersion] 标记，
 *   由界面提示「部分新样式可能不生效」；`v < 1` 拒绝。
 * - v1 JSON 字段：`v` 版本、`n` 名称、`s` 形状（wire name）、`p{c,size,t,o,oc,g,a}` 参数、`pos{dx,dy,anchor}` 位置；
 *   `ReticleParams` 的 V1 字段 `rotation` / `animation` 不进 v1 准星码，解码结果取默认值。
 */
object CrossCode {

    const val PREFIX = "SC1"
    const val VERSION = 1

    /** 准星码最大允许长度（字符），防止异常超长剪贴板内容进入解析。 */
    const val MAX_CODE_LENGTH = 4096

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val urlEncoder: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    private val urlDecoder: Base64.Decoder = Base64.getUrlDecoder()
    private val prefixPattern = Regex("^SC\\d+$")

    // ---------------------------------------------------------------------------------------------
    // 公共模型
    // ---------------------------------------------------------------------------------------------

    /** 准星码 v1 参数节点（JSON 键名即字段名）。 */
    @Serializable
    data class Params(
        val c: String = ReticleParams.DEFAULT_COLOR,
        val size: Int = ReticleParams.DEFAULT_SIZE,
        val t: Int = ReticleParams.DEFAULT_THICKNESS,
        val o: Int = ReticleParams.DEFAULT_OUTLINE,
        val oc: String = ReticleParams.DEFAULT_OUTLINE_COLOR,
        val g: Int = ReticleParams.DEFAULT_GAP,
        val a: Int = ReticleParams.DEFAULT_ALPHA,
    )

    /** 准星码 v1 位置节点：相对屏幕最短边的偏移比例（dx / dy）+ 锚点。 */
    @Serializable
    data class Position(
        val dx: Double = 0.0,
        val dy: Double = 0.0,
        val anchor: String = ANCHOR_CENTER,
    ) {
        companion object {
            const val ANCHOR_CENTER = "center"
        }
    }

    /** 准星码 v1 JSON 根结构（字段声明顺序 = 序列化顺序，与 PRD 附录 15.2 样例一致）。 */
    @Serializable
    data class Payload(
        val v: Int,
        val n: String,
        val s: String,
        val p: Params = Params(),
        val pos: Position = Position(),
    )

    /** 解码成功后的领域对象。 */
    data class Decoded(
        val name: String,
        val shape: ReticleShape,
        val params: ReticleParams,
        val position: Position,
        val version: Int,
        /** 码的版本高于当前客户端可识别版本（v > 1）：已忽略未知字段，界面应提示「部分新样式可能不生效」。 */
        val newerVersion: Boolean,
    )

    /** 解码失败原因与文案（文案含可行下一步，遵循 PRD 7.4 语气）。 */
    enum class Error(val message: String) {
        NOT_CROSSCODE("这不是准星码：请粘贴以 SC1. 开头的完整准星码"),
        MALFORMED("准星码格式不完整，请重新复制完整后再试"),
        CRC_MISMATCH("准星码校验失败，可能复制不完整，请重新复制后再试"),
        INVALID_JSON("准星码内容已损坏，无法解析，请重新复制后再试"),
        UNSUPPORTED_VERSION("暂不支持该版本准星码，请升级「准星工坊」后再试"),
        INVALID_FIELD("准星码参数无效，请重新生成后再试"),
    }

    /** 解码结果。 */
    sealed interface Result {
        data class Success(val code: Decoded) : Result
        data class Failure(val error: Error, val detail: String? = null) : Result {
            /** 可直接展示给用户的完整文案（原因 + 细节）。 */
            val message: String
                get() = if (detail.isNullOrBlank()) error.message else "${error.message}（$detail）"
        }
    }

    // ---------------------------------------------------------------------------------------------
    // 编码
    // ---------------------------------------------------------------------------------------------

    /**
     * 编码为准星码。
     * 调用方只能导出合法预设：名称 1–16 字、参数在 [ReticleLimits] 范围内，否则抛 [IllegalArgumentException]。
     */
    fun encode(
        name: String,
        shape: ReticleShape,
        params: ReticleParams,
        position: Position = Position(),
    ): String {
        require(name.isNotBlank() && name.codePointCount(0, name.length) <= ReticleLimits.NAME_MAX_LENGTH) {
            "预设名称需为 1–${ReticleLimits.NAME_MAX_LENGTH} 字"
        }
        require(ReticleLimits.isWithinRange(params)) { "准星参数超出合法范围" }
        val payload = Payload(
            v = VERSION,
            n = name,
            s = shape.wireName,
            p = Params(
                c = params.color,
                size = params.size,
                t = params.thickness,
                o = params.outline,
                oc = params.outlineColor,
                g = params.gap,
                a = params.alpha,
            ),
            pos = position,
        )
        val bytes = json.encodeToString(Payload.serializer(), payload).encodeToByteArray()
        return "$PREFIX.${urlEncoder.encodeToString(bytes)}.${Crc16Ccitt.format(bytes)}"
    }

    /** 便捷重载：从预设编码（位置取默认居中）。 */
    fun encode(preset: Preset): String = encode(preset.name, preset.shape, preset.params)

    /** 解码结果转 [Preset]（导入落库用；id / 时间 / 排序由调用方决定）。 */
    fun Decoded.toPreset(
        id: String,
        createdAt: Long,
        updatedAt: Long = createdAt,
        isBuiltin: Boolean = false,
        sortOrder: Int = 0,
    ): Preset = Preset(
        id = id,
        name = name,
        shape = shape,
        params = params,
        isBuiltin = isBuiltin,
        createdAt = createdAt,
        updatedAt = updatedAt,
        sortOrder = sortOrder,
    )

    // ---------------------------------------------------------------------------------------------
    // 解码
    // ---------------------------------------------------------------------------------------------

    /**
     * 解码准星码。首尾空白（复制时常见的换行 / 空格）会被忽略；任何异常都转为 [Result.Failure]。
     */
    fun decode(input: String): Result {
        val text = input.trim()
        if (text.isEmpty()) {
            return Result.Failure(Error.NOT_CROSSCODE)
        }
        if (text.length > MAX_CODE_LENGTH) {
            return Result.Failure(Error.MALFORMED, "内容过长")
        }
        if (!text.startsWith("$PREFIX.")) {
            // 不是 SC1 开头：区分「其他版本前缀（SC2. …）」与「非准星码文本」
            val first = text.substringBefore('.')
            return if (text.contains('.') && prefixPattern.matches(first)) {
                Result.Failure(Error.UNSUPPORTED_VERSION, "前缀 $first")
            } else {
                Result.Failure(Error.NOT_CROSSCODE)
            }
        }
        val parts = text.split('.')
        if (parts.size != 3) {
            return Result.Failure(Error.MALFORMED, "应为三段")
        }
        val (_, body, checksum) = parts
        if (body.isEmpty()) {
            return Result.Failure(Error.MALFORMED, "缺少数据段")
        }
        if (checksum.length != 4 || !checksum.all(::isHexDigit)) {
            return Result.Failure(Error.MALFORMED, "校验段应为 4 位十六进制")
        }
        val jsonBytes = try {
            urlDecoder.decode(body)
        } catch (e: IllegalArgumentException) {
            return Result.Failure(Error.MALFORMED, "数据段不是有效的 Base64URL")
        }
        if (jsonBytes.isEmpty()) {
            return Result.Failure(Error.MALFORMED, "数据段为空")
        }
        // 规范形式校验：重新编码必须与原文一致（拒绝带填充 '=' / 非零尾比特等「能解码但不等价」的写法，
        // 否则末位字符被改动时 Java 解码器会忽略多余比特，CRC 将无法识别该字符损坏）
        if (urlEncoder.encodeToString(jsonBytes) != body) {
            return Result.Failure(Error.MALFORMED, "数据段不是规范的 Base64URL")
        }
        // 先校验 CRC，再解析 JSON（PRD 15.2）
        val expected = Crc16Ccitt.format(jsonBytes)
        if (!expected.equals(checksum, ignoreCase = true)) {
            return Result.Failure(Error.CRC_MISMATCH)
        }
        val payload = try {
            json.decodeFromString(Payload.serializer(), jsonBytes.decodeToString(throwOnInvalidSequence = true))
        } catch (e: SerializationException) {
            return Result.Failure(Error.INVALID_JSON)
        } catch (e: IllegalArgumentException) {
            return Result.Failure(Error.INVALID_JSON)
        } catch (e: CharacterCodingException) {
            return Result.Failure(Error.INVALID_JSON)
        }

        // 版本
        if (payload.v < 1) {
            return Result.Failure(Error.INVALID_FIELD, "版本号无效: ${payload.v}")
        }
        // 名称
        if (payload.n.isBlank()) {
            return Result.Failure(Error.INVALID_FIELD, "名称为空")
        }
        if (payload.n.codePointCount(0, payload.n.length) > ReticleLimits.NAME_MAX_LENGTH) {
            return Result.Failure(Error.INVALID_FIELD, "名称超过 ${ReticleLimits.NAME_MAX_LENGTH} 字")
        }
        // 形状
        val shape = ReticleShape.fromWireName(payload.s)
            ?: return Result.Failure(Error.INVALID_FIELD, "未知形状 ${payload.s}")
        // 参数范围（逐字段标记越界）
        val p = payload.p
        val invalidFields = buildList {
            if (p.size !in ReticleLimits.SIZE) add("大小 ${p.size}")
            if (p.t !in ReticleLimits.THICKNESS) add("粗细 ${p.t}")
            if (p.o !in ReticleLimits.OUTLINE) add("描边 ${p.o}")
            if (p.g !in ReticleLimits.GAP) add("留空 ${p.g}")
            if (p.a !in ReticleLimits.ALPHA) add("透明度 ${p.a}")
            if (!ReticleLimits.isValidHexColor(p.c)) add("主色 ${p.c}")
            if (!ReticleLimits.isValidHexColor(p.oc)) add("描边色 ${p.oc}")
        }
        if (invalidFields.isNotEmpty()) {
            return Result.Failure(Error.INVALID_FIELD, "越界字段: ${invalidFields.joinToString("、")}")
        }
        // 位置
        if (!payload.pos.dx.isFinite() || !payload.pos.dy.isFinite()) {
            return Result.Failure(Error.INVALID_FIELD, "位置偏移无效")
        }
        if (payload.pos.anchor.isBlank()) {
            return Result.Failure(Error.INVALID_FIELD, "位置锚点为空")
        }

        val decoded = Decoded(
            name = payload.n,
            shape = shape,
            params = ReticleParams(
                color = p.c,
                size = p.size,
                thickness = p.t,
                outline = p.o,
                outlineColor = p.oc,
                gap = p.g,
                alpha = p.a,
            ),
            position = payload.pos,
            version = payload.v,
            newerVersion = payload.v > VERSION,
        )
        return Result.Success(decoded)
    }

    private fun isHexDigit(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'
}
