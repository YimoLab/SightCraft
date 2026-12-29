package com.sightcraft.core.model

/**
 * 准星参数取值范围与预设色板（PRD 5.1.1、5.3 FR-03-02；D3 以 tokens.css `--r-*` 为准）。
 * 导入校验（M3-05 越界字段标记）与编辑器输入约束共用此单一事实来源。
 */
object ReticleLimits {
    val SIZE = 8..200
    val THICKNESS = 1..20
    val OUTLINE = 0..6
    val GAP = 0..50
    val ALPHA = 20..100
    val ROTATION = 0..360

    /** 预设名称上限（字），FR-03-02。 */
    const val NAME_MAX_LENGTH = 16

    /** 免费用户自定义预设上限，FR-03-02。 */
    const val MAX_FREE_PRESETS = 3

    /** 8 个预设主色（红 / 琥珀 / 黄 / 绿 / 青 / 蓝 / 紫 / 白），顺序即编辑器色板顺序。 */
    val PRESET_COLORS: List<String> = listOf(
        "#FF3B30", // 信号红
        "#FF8A00", // 琥珀
        "#FFD60A", // 警示黄
        "#32D74B", // 荧光绿
        "#00E5FF", // 冰青
        "#0A84FF", // 信号蓝
        "#BF5AF2", // 电光紫
        "#FFFFFF", // 高对比白
    )

    private val HEX_COLOR = Regex("^#[0-9A-Fa-f]{6}$")

    /** 是否为合法的 `#RRGGBB` 颜色（自定义 HEX 输入校验）。 */
    fun isValidHexColor(value: String): Boolean = HEX_COLOR.matches(value)

    /** `#RRGGBB` → 不透明 ARGB（0xFFRRGGBB）；非法输入返回 null。 */
    fun hexToArgb(value: String): Long? {
        if (!isValidHexColor(value)) return null
        return 0xFF000000L or value.substring(1).toLong(16)
    }

    /** 参数是否全部落在合法范围内（导入校验用，越界字段由调用方逐项标记）。 */
    fun isWithinRange(params: ReticleParams): Boolean =
        params.size in SIZE &&
            params.thickness in THICKNESS &&
            params.outline in OUTLINE &&
            params.gap in GAP &&
            params.alpha in ALPHA &&
            params.rotation in ROTATION &&
            isValidHexColor(params.color) &&
            isValidHexColor(params.outlineColor)
}
