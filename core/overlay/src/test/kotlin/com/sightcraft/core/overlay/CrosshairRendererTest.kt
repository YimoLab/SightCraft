package com.sightcraft.core.overlay

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * M1-01 CrosshairRenderer 几何纯函数单测：7 种形状 × 全参数范围、描边外扩、中心留空、极端参数钳制。
 */
class CrosshairRendererTest {

    private val eps = 1e-3f

    private fun params(
        color: String = ReticleParams.DEFAULT_COLOR,
        size: Int = 24,
        thickness: Int = 3,
        outline: Int = 1,
        outlineColor: String = ReticleParams.DEFAULT_OUTLINE_COLOR,
        gap: Int = 30,
        alpha: Int = 100,
        rotation: Int = 0,
    ) = ReticleParams(
        color = color,
        size = size,
        thickness = thickness,
        outline = outline,
        outlineColor = outlineColor,
        gap = gap,
        alpha = alpha,
        rotation = rotation,
    )

    private fun ReticleGeometry.dots() = fillPrimitives.filterIsInstance<ReticlePrimitive.Dot>()

    private fun ReticleGeometry.rings() = fillPrimitives.filterIsInstance<ReticlePrimitive.Ring>()

    private fun ReticleGeometry.lines() = fillPrimitives.filterIsInstance<ReticlePrimitive.Line>()

    // --- 结构：每种形状的图元数量 ---

    @Test
    fun `dot shape is a single filled dot of colored extent`() {
        val p = params(size = 24, outline = 1, thickness = 3)
        val g = CrosshairRenderer.computeGeometry(ReticleShape.DOT, p)
        assertEquals(1, g.fillPrimitives.size)
        val dot = g.dots().single()
        assertEquals(11f, dot.radius, eps) // 24/2 - 1
        assertEquals(11f, g.coloredHalfExtentDp, eps)
        assertEquals(12f, g.halfExtentDp, eps)
        assertTrue(g.lines().isEmpty())
        assertTrue(g.rings().isEmpty())
    }

    @Test
    fun `ring shape is a single stroked ring`() {
        val g = CrosshairRenderer.computeGeometry(ReticleShape.RING, params(size = 30, thickness = 4, outline = 0))
        assertEquals(1, g.fillPrimitives.size)
        val ring = g.rings().single()
        assertEquals(15f - 2f, ring.radius, eps) // E - T/2
        assertEquals(4f, ring.strokeWidth, eps)
        assertEquals(15f, g.halfExtentDp, eps)
    }

    @Test
    fun `cross has four arms plus center dot`() {
        val g = CrosshairRenderer.computeGeometry(ReticleShape.CROSS, params(size = 24, thickness = 3, outline = 0, gap = 30))
        assertEquals(5, g.fillPrimitives.size)
        assertEquals(4, g.lines().size)
        assertEquals(1, g.dots().size)
        // 四臂方向：上、下、左、右
        val lines = g.lines()
        assertTrue(lines.any { it.x1 == 0f && it.x2 == 0f && it.y2 < 0f })
        assertTrue(lines.any { it.x1 == 0f && it.x2 == 0f && it.y2 > 0f })
        assertTrue(lines.any { it.y1 == 0f && it.y2 == 0f && it.x2 < 0f })
        assertTrue(lines.any { it.y1 == 0f && it.y2 == 0f && it.x2 > 0f })
    }

    @Test
    fun `tee has three arms and skips the bottom arm`() {
        val g = CrosshairRenderer.computeGeometry(ReticleShape.TEE, params(size = 24, thickness = 3, outline = 0, gap = 30))
        assertEquals(3, g.lines().size)
        assertEquals(1, g.dots().size)
        assertFalse(g.lines().any { it.x1 == 0f && it.x2 == 0f && it.y2 > 0f })
        assertTrue(g.lines().any { it.x1 == 0f && it.x2 == 0f && it.y2 < 0f })
        assertTrue(g.lines().any { it.y1 == 0f && it.y2 == 0f })
    }

    @Test
    fun `dot_ring is a ring plus a center dot whose radius shrinks as gap grows`() {
        val small = CrosshairRenderer.computeGeometry(ReticleShape.DOT_RING, params(size = 24, thickness = 3, outline = 0, gap = 0))
        val large = CrosshairRenderer.computeGeometry(ReticleShape.DOT_RING, params(size = 24, thickness = 3, outline = 0, gap = 50))
        assertEquals(1, small.rings().size)
        assertEquals(1, small.dots().size)
        assertEquals(1, large.rings().size)
        assertEquals(1, large.dots().size)
        val smallDot = small.dots().single().radius
        val largeDot = large.dots().single().radius
        assertTrue("gap 越大中心点越小: $smallDot vs $largeDot", smallDot > largeDot)
        // 默认 18/3/1/gap30：内缘 18/2-1-3 = 5dp → 点半径 max(1, 5*0.7*0.36)=1.26dp
        val def = CrosshairRenderer.computeGeometry(
            ReticleShape.DOT_RING,
            params(size = 18, thickness = 3, outline = 1, gap = 30),
        )
        assertEquals(1.26f, def.dots().single().radius, eps)
        assertEquals(5f, def.rings().single().radius - def.rings().single().strokeWidth / 2f, eps)
    }

    @Test
    fun `cross_ring is a ring with four arms outside the ring and a center dot`() {
        val g = CrosshairRenderer.computeGeometry(ReticleShape.CROSS_RING, params(size = 24, thickness = 3, outline = 0, gap = 30))
        assertEquals(1, g.rings().size)
        assertEquals(4, g.lines().size)
        assertEquals(1, g.dots().size)
        val ring = g.rings().single()
        assertEquals(12f * 0.62f / 1.12f, ring.radius, eps)
        assertEquals(max(1f, 3f * 0.62f), ring.strokeWidth, eps)
        val ringOuter = ring.radius + ring.strokeWidth / 2f
        val lines = g.lines()
        lines.forEach { line ->
            val inner = if (line.x1 == 0f) abs(line.y1) else abs(line.x1)
            assertTrue("臂从环外缘起: $inner >= $ringOuter", inner >= ringOuter - eps)
            assertEquals(3f * 0.85f, line.strokeWidth, eps)
        }
    }

    @Test
    fun `corner has eight bracket lines and a center dot`() {
        val g = CrosshairRenderer.computeGeometry(ReticleShape.CORNER, params(size = 24, thickness = 3, outline = 0, gap = 30))
        assertEquals(8, g.lines().size)
        assertEquals(1, g.dots().size)
        assertTrue(g.rings().isEmpty())
        // 四个象限各有一个顶点（两条线共享）
        val h = 12f - 1.5f
        val vertices = g.lines().flatMap { listOf(it.x1 to it.y1, it.x2 to it.y2) }
        for (sx in listOf(-1f, 1f)) {
            for (sy in listOf(-1f, 1f)) {
                assertTrue(
                    "缺少象限 ($sx,$sy) 的角括号顶点",
                    vertices.any { abs(it.first - sx * h) < eps && abs(it.second - sy * h) < eps },
                )
            }
        }
    }

    // --- 外接尺寸：所有形状 + 全参数范围 ---

    @Test
    fun `all shapes stay within the specified outer size across the parameter grid`() {
        val sizes = listOf(8, 18, 24, 50, 200)
        val thicknesses = listOf(1, 3, 20)
        val outlines = listOf(0, 1, 6)
        val gaps = listOf(0, 30, 50)
        for (shape in ReticleShape.entries) {
            for (size in sizes) {
                for (thickness in thicknesses) {
                    for (outline in outlines) {
                        for (gap in gaps) {
                            val p = params(size = size, thickness = thickness, outline = outline, gap = gap)
                            val g = CrosshairRenderer.computeGeometry(shape, p)
                            val limit = max(size / 2f, CrosshairRenderer.MIN_HALF_DP + outline)
                            val label = "$shape $p"
                            assertTrue("$label: 彩色幅度超出: ${g.coloredHalfExtentDp} > $limit", g.coloredHalfExtentDp <= limit + eps)
                            assertEquals("$label: 含描边外接 = 彩色 + outline", g.coloredHalfExtentDp + outline, g.halfExtentDp, eps)
                            assertTrue("$label: 几何为空", g.fillPrimitives.isNotEmpty())
                            assertTrue("$label: 外接半宽应等于 size/2 或钳制下限", g.halfExtentDp <= limit + eps)
                            for (prim in g.fillPrimitives + g.outlinePrimitives) {
                                val ext = CrosshairRenderer.primitiveHalfExtent(prim)
                                assertTrue("$label: 图元越界 $prim", ext <= limit + eps)
                                assertTrue("$label: 图元数值非法 $prim", ext.isFinite() && ext > 0f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `colored extent equals size half minus outline across the parameter grid`() {
        val sizes = listOf(8, 18, 24, 50, 200)
        val outlines = listOf(0, 1, 6)
        for (shape in ReticleShape.entries) {
            for (size in sizes) {
                for (outline in outlines) {
                    val expected = size / 2f - outline
                    if (expected < CrosshairRenderer.MIN_HALF_DP) continue
                    for (thickness in listOf(1, 3, 20)) {
                        val g = CrosshairRenderer.computeGeometry(shape, params(size = size, thickness = thickness, outline = outline, gap = 30))
                        assertEquals(
                            "$shape size=$size thickness=$thickness outline=$outline",
                            expected,
                            g.coloredHalfExtentDp,
                            eps,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `extent is independent of rotation alpha and colors`() {
        val base = params(size = 30, thickness = 4, outline = 2, gap = 20)
        val g1 = CrosshairRenderer.computeGeometry(ReticleShape.CROSS_RING, base)
        val g2 = CrosshairRenderer.computeGeometry(
            ReticleShape.CROSS_RING,
            base.copy(rotation = 137, alpha = 40, color = "#00E5FF", outlineColor = "#FFFFFF"),
        )
        assertEquals(g1, g2)
    }

    // --- 中心留空 gap ---

    @Test
    fun `cross arm inner edge equals the void radius`() {
        val size = 40
        val thickness = 4
        val outline = 0
        val e = size / 2f - outline
        for (gap in listOf(0, 10, 30, 50)) {
            val g = CrosshairRenderer.computeGeometry(
                ReticleShape.CROSS,
                params(size = size, thickness = thickness, outline = outline, gap = gap),
            )
            val expectedVoid = e * gap / 100f
            val arms = g.lines()
            assertEquals(4, arms.size)
            arms.forEach { line ->
                // 内端坐标绝对值 = 留空半径 + 半线宽（圆头端点恰好碰到留空半径）
                val innerCenter = if (line.x1 == 0f) {
                    minOf(abs(line.y1), abs(line.y2))
                } else {
                    minOf(abs(line.x1), abs(line.x2))
                }
                assertEquals("gap=$gap 留空半径", expectedVoid, innerCenter - thickness / 2f, eps)
            }
        }
    }

    @Test
    fun `cross arm start moves outward monotonically with gap`() {
        val inners = listOf(0, 10, 20, 30, 40, 50).map { gap ->
            val arms = CrosshairRenderer.computeGeometry(
                ReticleShape.CROSS,
                params(size = 60, thickness = 3, outline = 0, gap = gap),
            ).lines()
            assertEquals("gap=$gap 应保留 4 臂", 4, arms.size)
            arms.minOf { minOf(hypot(it.x1, it.y1), hypot(it.x2, it.y2)) }
        }
        inners.zipWithNext().forEach { (a, b) -> assertTrue("臂内端应随 gap 单调外移", b > a) }
    }

    @Test
    fun `cross_ring arm inner edge never intrudes into the ring or the void`() {
        val e = 20f
        for (gap in listOf(0, 30, 50)) {
            val g = CrosshairRenderer.computeGeometry(
                ReticleShape.CROSS_RING,
                params(size = 40, thickness = 4, outline = 0, gap = gap),
            )
            val ring = g.rings().single()
            val ringOuter = ring.radius + ring.strokeWidth / 2f
            g.lines().forEach { line ->
                val innerCenter = if (line.x1 == 0f) minOf(abs(line.y1), abs(line.y2)) else minOf(abs(line.x1), abs(line.x2))
                val innerEdge = innerCenter - line.strokeWidth / 2f
                assertTrue("臂内缘不得进入留空半径", innerEdge >= e * gap / 100f - eps)
                assertTrue("臂内缘不得进入圆环", innerEdge >= ringOuter - eps)
            }
        }
    }

    // --- 描边外扩 ---

    @Test
    fun `outline zero produces no outline primitives`() {
        for (shape in ReticleShape.entries) {
            val g = CrosshairRenderer.computeGeometry(shape, params(outline = 0))
            assertTrue("$shape outline=0", g.outlinePrimitives.isEmpty())
        }
    }

    @Test
    fun `outline pass expands every primitive by the outline width`() {
        val outline = 2
        for (shape in ReticleShape.entries) {
            val g = CrosshairRenderer.computeGeometry(shape, params(size = 40, thickness = 3, outline = outline, gap = 30))
            assertEquals("$shape 描边层与彩色层图元一一对应", g.fillPrimitives.size, g.outlinePrimitives.size)
            g.fillPrimitives.zip(g.outlinePrimitives).forEach { (fill, halo) ->
                when (fill) {
                    is ReticlePrimitive.Dot -> {
                        halo as ReticlePrimitive.Dot
                        assertEquals(fill.radius + outline, halo.radius, eps)
                        assertEquals(fill.cx, halo.cx, eps)
                        assertEquals(fill.cy, halo.cy, eps)
                    }
                    is ReticlePrimitive.Ring -> {
                        halo as ReticlePrimitive.Ring
                        assertEquals(fill.radius, halo.radius, eps)
                        assertEquals(fill.strokeWidth + outline * 2f, halo.strokeWidth, eps)
                    }
                    is ReticlePrimitive.Line -> {
                        halo as ReticlePrimitive.Line
                        assertEquals(fill.x1, halo.x1, eps)
                        assertEquals(fill.y1, halo.y1, eps)
                        assertEquals(fill.x2, halo.x2, eps)
                        assertEquals(fill.y2, halo.y2, eps)
                        assertEquals(fill.strokeWidth + outline * 2f, halo.strokeWidth, eps)
                    }
                }
            }
        }
    }

    @Test
    fun `outline expands the overall bounding box by exactly the outline width`() {
        for (shape in ReticleShape.entries) {
            val g = CrosshairRenderer.computeGeometry(shape, params(size = 40, thickness = 4, outline = 3, gap = 30))
            val outlineExtent = g.outlinePrimitives.maxOf { CrosshairRenderer.primitiveHalfExtent(it) }
            assertEquals("$shape", g.coloredHalfExtentDp + 3f, outlineExtent, eps)
            assertEquals("$shape", g.coloredHalfExtentDp + 3f, g.halfExtentDp, eps)
        }
    }

    // --- 极端参数钳制 ---

    @Test
    fun `thick ring degenerates gracefully and stays within bounds`() {
        val p = params(size = 8, thickness = 20, outline = 0, gap = 0)
        val g = CrosshairRenderer.computeGeometry(ReticleShape.RING, p)
        assertTrue("退化后仍需有图元", g.fillPrimitives.isNotEmpty())
        assertTrue(g.coloredHalfExtentDp <= 4f + eps)
        g.fillPrimitives.forEach { prim ->
            when (prim) {
                is ReticlePrimitive.Ring -> assertTrue(prim.strokeWidth > 0f && prim.radius > 0f)
                is ReticlePrimitive.Dot -> assertTrue(prim.radius > 0f)
                else -> Unit
            }
        }
    }

    @Test
    fun `extreme outline larger than half size keeps a minimum colored extent and reports real bounds`() {
        val p = params(size = 8, thickness = 3, outline = 6, gap = 30)
        for (shape in ReticleShape.entries) {
            val g = CrosshairRenderer.computeGeometry(shape, p)
            assertEquals("$shape 彩色下限", CrosshairRenderer.MIN_HALF_DP, g.coloredHalfExtentDp, eps)
            assertEquals("$shape 实际外接 = 0.5 + outline", CrosshairRenderer.MIN_HALF_DP + 6f, g.halfExtentDp, eps)
            assertTrue(g.fillPrimitives.isNotEmpty())
        }
    }

    @Test
    fun `center dot radius is clamped to the colored extent`() {
        val p = params(size = 8, thickness = 20, outline = 0, gap = 50)
        for (shape in listOf(ReticleShape.CROSS, ReticleShape.TEE, ReticleShape.CROSS_RING, ReticleShape.CORNER)) {
            val g = CrosshairRenderer.computeGeometry(shape, p)
            val dots = g.dots()
            assertTrue("$shape 应有中心点", dots.isNotEmpty())
            dots.forEach { assertTrue("$shape 中心点半径不得超出彩色幅度", it.radius <= g.coloredHalfExtentDp + eps) }
        }
    }

    @Test
    fun `out of range params are clamped defensively`() {
        val p = ReticleParams(size = 1, thickness = 0, outline = -3, gap = 99, alpha = 500, rotation = 720)
        for (shape in ReticleShape.entries) {
            val g = CrosshairRenderer.computeGeometry(shape, p)
            assertTrue("$shape", g.fillPrimitives.isNotEmpty())
            assertTrue("$shape", g.halfExtentDp.isFinite() && g.halfExtentDp > 0f)
            assertTrue("$shape", g.halfExtentDp <= CrosshairRenderer.MIN_HALF_DP + eps)
        }
    }

    // --- 颜色 / 透明度 ---

    @Test
    fun `colorArgb parses hex and falls back on invalid input`() {
        assertEquals(0xFFFF3B30.toInt(), CrosshairRenderer.colorArgb("#FF3B30", "#000000"))
        assertEquals(0xFF00E5FF.toInt(), CrosshairRenderer.colorArgb("#00e5ff", "#000000"))
        assertEquals(0xFF000000.toInt(), CrosshairRenderer.colorArgb("not-a-color", "#000000"))
        // 颜色与回退值都非法 → 默认主色
        assertEquals(0xFFFF3B30.toInt(), CrosshairRenderer.colorArgb("zzz", "#12345"))
    }

    @Test
    fun `applyAlpha scales the alpha channel by percent`() {
        val red = 0xFFFF3B30.toInt()
        assertEquals(red, CrosshairRenderer.applyAlpha(red, 100))
        assertEquals(0x80FF3B30.toInt(), CrosshairRenderer.applyAlpha(red, 50))
        assertEquals(0x33FF3B30, CrosshairRenderer.applyAlpha(red, 20))
        assertEquals(0x00FF3B30, CrosshairRenderer.applyAlpha(red, 0))
        assertEquals(red, CrosshairRenderer.applyAlpha(red, 300)) // 超界按 100 处理
        assertEquals(0x00FF3B30, CrosshairRenderer.applyAlpha(red, -5)) // 低于下限按 0 处理
    }
}
