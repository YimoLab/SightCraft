package com.sightcraft.core.model

/**
 * 官方模板筛选（M5-02 准星库 · 官方模板 Tab，FR-03-01，design/templates.html）。
 *
 * 顺序与设计稿筛选条一致：全部 / 手游 / 端游 / 竞技 / 狙击 / 大逃杀 / 主播 / 高对比。
 * 平台筛选按「可适用」口径：手游 = 手游 + 双端（8 套）；端游 = 端游 + 双端（6 套）；
 * 玩法筛选按模板 `category` 精确匹配。
 */
enum class TemplateFilter(val label: String) {
    ALL("全部"),
    MOBILE("手游"),
    PC("端游"),
    COMPETITIVE("竞技"),
    SNIPER("狙击"),
    BATTLE_ROYALE("大逃杀"),
    STREAMER("主播"),
    HIGH_CONTRAST("高对比");

    /** 该模板是否命中当前筛选。 */
    fun matches(template: BuiltinTemplate): Boolean = when (this) {
        ALL -> true
        MOBILE -> template.platform == TemplatePlatform.MOBILE || template.platform == TemplatePlatform.BOTH
        PC -> template.platform == TemplatePlatform.PC || template.platform == TemplatePlatform.BOTH
        COMPETITIVE -> template.category == "竞技"
        SNIPER -> template.category == "狙击"
        BATTLE_ROYALE -> template.category == "大逃杀"
        STREAMER -> template.category == "主播"
        HIGH_CONTRAST -> template.category == "高对比"
    }

    /** 过滤后的模板（保持目录顺序）。 */
    fun filter(templates: List<BuiltinTemplate>): List<BuiltinTemplate> = templates.filter(::matches)

    /** 命中数量（筛选条角标）。 */
    fun count(templates: List<BuiltinTemplate>): Int = templates.count(::matches)
}
