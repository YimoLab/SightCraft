package com.sightcraft.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3-02 内置模板目录验收（FR-03-01；PRD 附录 15.1；design/templates.html）：
 * 12 套官方模板构成（手游 6 / 端游 4 / 双端 2）、首装 3 套推荐参数、名称与参数合法性、只读元数据可查。
 */
class BuiltinTemplatesTest {

    @Test
    fun `official catalog has 12 templates split 6 mobile 4 pc 2 both`() {
        val official = BuiltinTemplates.official
        assertEquals(12, official.size)
        assertEquals(6, official.count { it.platform == TemplatePlatform.MOBILE })
        assertEquals(4, official.count { it.platform == TemplatePlatform.PC })
        assertEquals(2, official.count { it.platform == TemplatePlatform.BOTH })
        // 覆盖竞技 / 狙击 / 大逃杀 / 主播 / 高对比五类
        assertEquals(
            setOf("竞技", "狙击", "大逃杀", "主播", "高对比"),
            official.map { it.category }.toSet(),
        )
        // 设计稿标 PRO 的 5 套（MVP 免费版仍全部可用，仅作元数据）
        assertEquals(5, official.count { it.pro })
    }

    @Test
    fun `official names and ids match the design templates page`() {
        assertEquals(
            listOf(
                "红点圈", "竞技十字", "高对比圆环", "狙击细线", "四角聚光", "主播大号",
                "极光双环", "夜航四角", "薄荷 T 形", "熔岩点环", "沙暴十字", "紫电圆环",
            ),
            BuiltinTemplates.official.map { it.name },
        )
        assertEquals(12, BuiltinTemplates.official.map { it.id }.toSet().size)
        assertEquals(12, BuiltinTemplates.official.map { it.name }.toSet().size)
        assertTrue(BuiltinTemplates.official.all { it.id.startsWith("builtin-") })
    }

    @Test
    fun `official templates have valid names params and descriptions`() {
        for (t in BuiltinTemplates.official) {
            assertTrue("名称超长: ${t.name}", t.name.isNotBlank() && t.name.length <= ReticleLimits.NAME_MAX_LENGTH)
            assertTrue("参数越界: ${t.name}", ReticleLimits.isWithinRange(t.params))
            assertTrue("缺少描述: ${t.name}", t.description.isNotBlank())
            assertTrue("大小应为设计稿标注: ${t.name}", t.params.size >= 18 && t.params.size <= 46)
        }
    }

    @Test
    fun `recommended three match PRD appendix 15_1 exactly`() {
        val recommended = BuiltinTemplates.recommended
        assertEquals(3, recommended.size)
        assertEquals(listOf("recommend-dot-ring", "recommend-cross", "recommend-ring"), recommended.map { it.id })
        assertEquals(listOf("红点圈", "竞技十字", "高对比圆环"), recommended.map { it.name })
        assertEquals("recommend-dot-ring", BuiltinTemplates.defaultRecommendedId)

        val redDot = recommended[0]
        assertEquals(ReticleShape.DOT_RING, redDot.shape)
        assertEquals("#FF3B30", redDot.params.color)
        assertEquals(18, redDot.params.size)
        assertEquals(3, redDot.params.thickness)
        assertEquals(1, redDot.params.outline)
        assertEquals("#000000", redDot.params.outlineColor)
        assertEquals(30, redDot.params.gap)
        assertEquals(100, redDot.params.alpha)

        val cross = recommended[1]
        assertEquals(ReticleShape.CROSS, cross.shape)
        assertEquals("#00E5FF", cross.params.color)
        assertEquals(28, cross.params.size)
        assertEquals(2, cross.params.thickness)
        assertEquals(1, cross.params.outline)
        assertEquals(25, cross.params.gap)

        val ring = recommended[2]
        assertEquals(ReticleShape.RING, ring.shape)
        assertEquals("#FFFFFF", ring.params.color)
        assertEquals(26, ring.params.size)
        assertEquals(3, ring.params.thickness)
        assertEquals(1, ring.params.outline)
        assertEquals(20, ring.params.gap)
    }

    @Test
    fun `recommended entries mirror the first three official templates`() {
        val recommended = BuiltinTemplates.recommended
        for (i in recommended.indices) {
            val official = BuiltinTemplates.official[i]
            assertEquals(official.shape, recommended[i].shape)
            assertEquals(official.params, recommended[i].params)
            assertEquals(official.name, recommended[i].name)
            assertFalse(recommended[i].pro)
            assertNull(recommended[i].recommendedId)
            assertNotNull(official.recommendedId)
        }
        // 推荐与非推荐条目的 id 不冲突
        assertEquals(15, (BuiltinTemplates.official + recommended).map { it.id }.toSet().size)
    }

    @Test
    fun `lookup finds recommendation template by preset id and by name`() {
        assertEquals("红点圈", BuiltinTemplates.find("recommend-dot-ring")?.name)
        assertEquals("竞技十字", BuiltinTemplates.find("recommend-cross")?.name)
        assertEquals("紫电圆环", BuiltinTemplates.find("builtin-violet-ring")?.name)
        assertNull(BuiltinTemplates.find("custom-1"))
        assertNull(BuiltinTemplates.find(null))
        assertNotNull(BuiltinTemplates.findByName("薄荷 T 形"))
        assertNull(BuiltinTemplates.findByName("我的自定义"))
    }

    @Test
    fun `matchingDescription only trusts template metadata while content still matches`() {
        val cross = BuiltinTemplates.find("builtin-cross")!!
        val ring = BuiltinTemplates.find("builtin-high-contrast-ring")!!
        // 未改写的推荐预设：按 id 取到说明
        assertEquals(
            "十字 · 远距离对枪",
            BuiltinTemplates.matchingDescription("recommend-cross", "竞技十字", cross.shape, cross.params),
        )
        // 导入覆盖后的推荐预设（id 仍为 recommend-ring，内容已是 竞技十字）：按同名 + 内容一致取到新说明
        assertEquals(
            "十字 · 远距离对枪",
            BuiltinTemplates.matchingDescription("recommend-ring", "竞技十字", cross.shape, cross.params),
        )
        // 内容被改写（同名但参数不一致）：不返回过期说明
        assertNull(
            BuiltinTemplates.matchingDescription(
                "recommend-cross",
                "竞技十字",
                cross.shape,
                cross.params.copy(size = cross.params.size + 4),
            ),
        )
        // 改名且参数不一致的自定义预设：回退为 null（界面显示「形状 · 自定义预设」）
        assertNull(
            BuiltinTemplates.matchingDescription(
                "recommend-ring",
                "我的准星",
                ring.shape,
                ring.params.copy(thickness = 1),
            ),
        )
    }

    @Test
    fun `shape labels follow PRD naming`() {
        assertEquals("点", ReticleShape.DOT.label)
        assertEquals("点 + 环", ReticleShape.DOT_RING.label)
        assertEquals("十字 + 环", ReticleShape.CROSS_RING.label)
        assertEquals("T 形", ReticleShape.TEE.label)
        assertEquals("四角点", ReticleShape.CORNER.label)
    }
}
