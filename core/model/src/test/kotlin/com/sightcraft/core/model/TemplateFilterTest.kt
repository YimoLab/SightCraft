package com.sightcraft.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M5-02 官方模板筛选验收（design/templates.html 筛选条角标）：
 * 全部 12 / 手游 8 / 端游 6 / 竞技 4 / 狙击 1 / 大逃杀 3 / 主播 2 / 高对比 2。
 */
class TemplateFilterTest {

    private val official = BuiltinTemplates.official

    @Test
    fun `filter order and labels follow the design filter bar`() {
        assertEquals(
            listOf("全部", "手游", "端游", "竞技", "狙击", "大逃杀", "主播", "高对比"),
            TemplateFilter.entries.map { it.label },
        )
    }

    @Test
    fun `counts match the design filter badges`() {
        assertEquals(12, TemplateFilter.ALL.count(official))
        assertEquals(8, TemplateFilter.MOBILE.count(official))
        assertEquals(6, TemplateFilter.PC.count(official))
        assertEquals(4, TemplateFilter.COMPETITIVE.count(official))
        assertEquals(1, TemplateFilter.SNIPER.count(official))
        assertEquals(3, TemplateFilter.BATTLE_ROYALE.count(official))
        assertEquals(2, TemplateFilter.STREAMER.count(official))
        assertEquals(2, TemplateFilter.HIGH_CONTRAST.count(official))
    }

    @Test
    fun `platform filters include dual-platform templates`() {
        val mobileNames = TemplateFilter.MOBILE.filter(official).map { it.name }
        val pcNames = TemplateFilter.PC.filter(official).map { it.name }
        // 双端模板（狙击细线 / 主播大号）两端都出现
        assertTrue("狙击细线" in mobileNames && "狙击细线" in pcNames)
        assertTrue("主播大号" in mobileNames && "主播大号" in pcNames)
        // 仅手游模板不出现在端游筛选里，反之亦然
        assertTrue("紫电圆环" in mobileNames && "紫电圆环" !in pcNames)
        assertTrue("沙暴十字" in pcNames && "沙暴十字" !in mobileNames)
        // 手游 ∩ 端游 = 双端 2 套
        assertEquals(2, (mobileNames intersect pcNames.toSet()).size)
    }

    @Test
    fun `category filters select exactly the templates of that category`() {
        assertEquals(listOf("狙击细线"), TemplateFilter.SNIPER.filter(official).map { it.name })
        assertEquals(listOf("四角聚光", "夜航四角", "沙暴十字"), TemplateFilter.BATTLE_ROYALE.filter(official).map { it.name })
        assertEquals(listOf("主播大号", "熔岩点环"), TemplateFilter.STREAMER.filter(official).map { it.name })
        assertEquals(listOf("高对比圆环", "紫电圆环"), TemplateFilter.HIGH_CONTRAST.filter(official).map { it.name })
        assertEquals(listOf("红点圈", "竞技十字", "极光双环", "薄荷 T 形"), TemplateFilter.COMPETITIVE.filter(official).map { it.name })
    }

    @Test
    fun `all filter covers the catalog without gaps and preserves order`() {
        assertEquals(official, TemplateFilter.ALL.filter(official))
        // 各平台筛选互不重复且并集覆盖全部 12 套
        val union = (TemplateFilter.MOBILE.filter(official) + TemplateFilter.PC.filter(official)).map { it.id }.toSet()
        assertEquals(official.map { it.id }.toSet(), union)
    }
}
