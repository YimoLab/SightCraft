package com.sightcraft.core.model

/**
 * 官方模板适用平台（design/templates.html 标注：手游 6 / 端游 4 / 双端 2）。
 * 仅作模板元数据（V1-21 模板筛选 / 展示用），不写入 [Preset] 持久化字段。
 */
enum class TemplatePlatform(val label: String) {
    MOBILE("手游"),
    PC("端游"),
    BOTH("双端"),
}

/**
 * 内置官方模板定义（M3-02，FR-03-01，design/templates.html）。
 *
 * @property id 官方模板写入 `Preset` 后的固定 id（`builtin-…`）；推荐套为 `recommend-…`
 * @property name 显示名称（≤ 16 字）
 * @property shape 形状
 * @property params 参数（设计稿 templates 页给出的名称 / 分类 / 平台 / 大小；其余参数按图形比例取占位值，待产品 Q2 审定）
 * @property platform 适用平台
 * @property category 玩法分类：竞技 / 狙击 / 大逃杀 / 主播 / 高对比
 * @property description 推荐理由 / 适用说明（准星码卡片副标题与分享卡片用）
 * @property pro 设计稿标为 PRO 的模板（V1 模板包 / 试用位；MVP 免费版 12 套全部可用，不拦截）
 * @property recommendedId 非空表示该模板同时是首装推荐，写入「我的预设」时使用的固定 id
 */
data class BuiltinTemplate(
    val id: String,
    val name: String,
    val shape: ReticleShape,
    val params: ReticleParams,
    val platform: TemplatePlatform,
    val category: String,
    val description: String,
    val pro: Boolean = false,
    val recommendedId: String? = null,
)

/**
 * 内置模板目录（M3-02）：12 套官方模板 + 首装 3 套推荐（PRD 附录 15.1）。
 *
 * - 官方模板（12 套，`isBuiltin = true` 写入 `PersistedState.presets`，只读、不计入免费 3 套上限）；
 * - 首装推荐（3 套：红点圈 18dp / 竞技十字 28dp / 高对比圆环 26dp）同时写入「我的预设」（`isBuiltin = false`，
 *   id 固定为 `recommend-dot-ring / recommend-cross / recommend-ring`，与 W3 首页临时内置 id 一致）；
 * - 12 套构成按设计稿：手游 6 / 端游 4 / 双端 2。
 *
 * 模板内容（T2 之前）以设计稿 templates 页为准：名称、分类、平台、大小取自页面标注，形状与配色取自页面 SVG；
 * 粗细 / 描边 / 留空按图形比例取整（占位数据，产品 Q2 正式内容到位后仅替换本文件即可）。
 */
object BuiltinTemplates {

    /** 目录版本：`PresetSeeder` 只在 `PersistedState.seedVersion` 低于此值时写入（后续新增模板包时 +1）。 */
    const val SEED_VERSION = 1

    /** 官方 12 套（手游 6 / 端游 4 / 双端 2）。 */
    val official: List<BuiltinTemplate> = listOf(
        BuiltinTemplate(
            id = "builtin-dot-ring",
            name = "红点圈",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(
                color = "#FF3B30", size = 18, thickness = 3, outline = 1,
                outlineColor = "#000000", gap = 30, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "竞技",
            description = "点 + 环 · 竞技通用",
            recommendedId = "recommend-dot-ring",
        ),
        BuiltinTemplate(
            id = "builtin-cross",
            name = "竞技十字",
            shape = ReticleShape.CROSS,
            params = ReticleParams(
                color = "#00E5FF", size = 28, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 25, alpha = 100,
            ),
            platform = TemplatePlatform.PC,
            category = "竞技",
            description = "十字 · 远距离对枪",
            recommendedId = "recommend-cross",
        ),
        BuiltinTemplate(
            id = "builtin-high-contrast-ring",
            name = "高对比圆环",
            shape = ReticleShape.RING,
            params = ReticleParams(
                color = "#FFFFFF", size = 26, thickness = 3, outline = 1,
                outlineColor = "#000000", gap = 20, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "高对比",
            description = "圆环 · 复杂场景与色弱友好",
            recommendedId = "recommend-ring",
        ),
        BuiltinTemplate(
            id = "builtin-sniper-hairline",
            name = "狙击细线",
            shape = ReticleShape.CROSS,
            params = ReticleParams(
                color = "#32D74B", size = 20, thickness = 1, outline = 1,
                outlineColor = "#000000", gap = 20, alpha = 100,
            ),
            platform = TemplatePlatform.BOTH,
            category = "狙击",
            description = "细线十字 · 远距离精确瞄准",
        ),
        BuiltinTemplate(
            id = "builtin-corner-focus",
            name = "四角聚光",
            shape = ReticleShape.CORNER,
            params = ReticleParams(
                color = "#FFD60A", size = 32, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 30, alpha = 100,
            ),
            platform = TemplatePlatform.PC,
            category = "大逃杀",
            description = "四角括号 · 大逃杀视野清晰",
        ),
        BuiltinTemplate(
            id = "builtin-streamer-large",
            name = "主播大号",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(
                color = "#FF8A00", size = 46, thickness = 4, outline = 1,
                outlineColor = "#000000", gap = 30, alpha = 100,
            ),
            platform = TemplatePlatform.BOTH,
            category = "主播",
            description = "大号点环 · 直播展示醒目",
        ),
        BuiltinTemplate(
            id = "builtin-aurora-double-ring",
            name = "极光双环",
            shape = ReticleShape.CROSS_RING,
            params = ReticleParams(
                color = "#00E5FF", size = 34, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 25, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "竞技",
            description = "环 + 四向刻度 · 竞技快速锁定",
            pro = true,
        ),
        BuiltinTemplate(
            id = "builtin-night-corner",
            name = "夜航四角",
            shape = ReticleShape.CORNER,
            params = ReticleParams(
                color = "#FFFFFF", size = 28, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 30, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "大逃杀",
            description = "白色四角 · 暗场高对比",
            pro = true,
        ),
        BuiltinTemplate(
            id = "builtin-mint-tee",
            name = "薄荷 T 形",
            shape = ReticleShape.TEE,
            params = ReticleParams(
                color = "#32D74B", size = 24, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 20, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "竞技",
            description = "T 形三向 · 不遮挡下方视野",
        ),
        BuiltinTemplate(
            id = "builtin-lava-dot-ring",
            name = "熔岩点环",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(
                color = "#FF8A00", size = 40, thickness = 4, outline = 1,
                outlineColor = "#000000", gap = 30, alpha = 100,
            ),
            platform = TemplatePlatform.PC,
            category = "主播",
            description = "粗环红点 · 主播展示",
            pro = true,
        ),
        BuiltinTemplate(
            id = "builtin-sandstorm-cross",
            name = "沙暴十字",
            shape = ReticleShape.CROSS,
            params = ReticleParams(
                color = "#FFD60A", size = 30, thickness = 2, outline = 1,
                outlineColor = "#000000", gap = 25, alpha = 100,
            ),
            platform = TemplatePlatform.PC,
            category = "大逃杀",
            description = "大留空十字 · 大逃杀跟枪",
            pro = true,
        ),
        BuiltinTemplate(
            id = "builtin-violet-ring",
            name = "紫电圆环",
            shape = ReticleShape.RING,
            params = ReticleParams(
                color = "#C77DFF", size = 22, thickness = 3, outline = 1,
                outlineColor = "#000000", gap = 20, alpha = 100,
            ),
            platform = TemplatePlatform.MOBILE,
            category = "高对比",
            description = "紫色圆环 · 色弱高对比",
            pro = true,
        ),
    )

    /** 首装 3 套推荐（PRD 15.1）：id 为 `recommend-…`，写入「我的预设」（可编辑，占用免费 3 套自定义名额）。 */
    val recommended: List<BuiltinTemplate> = official.mapNotNull { template ->
        template.recommendedId?.let { id -> template.copy(id = id, recommendedId = null, pro = false) }
    }

    /** 默认首装当前预设（「红点圈」）。 */
    val defaultRecommendedId: String get() = recommended.first().id

    private val byId: Map<String, BuiltinTemplate> =
        (official + recommended).associateBy { it.id }

    /** 按预设 id 查模板元数据（官方模板 id 或首装推荐 id）；自定义预设返回 null。 */
    fun find(presetId: String?): BuiltinTemplate? = presetId?.let(byId::get)

    /** 按名称查模板元数据（自定义预设沿用推荐名称时也能取到描述）。 */
    fun findByName(name: String): BuiltinTemplate? =
        (recommended + official).firstOrNull { it.name == name }

    /**
     * 按内容匹配模板说明：id（或同名）模板的形状与参数都与当前预设一致时返回其说明，否则返回 null。
     * 用于导入覆盖 / 编辑改写预设后，避免继续展示已过期的模板文案（界面回退为「形状 · 自定义预设」）。
     */
    fun matchingDescription(
        presetId: String?,
        name: String,
        shape: ReticleShape,
        params: ReticleParams,
    ): String? {
        val candidates = listOfNotNull(find(presetId), findByName(name))
        return candidates.firstOrNull { it.shape == shape && it.params == params }?.description
    }
}
