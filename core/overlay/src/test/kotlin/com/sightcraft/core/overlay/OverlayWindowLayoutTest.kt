package com.sightcraft.core.overlay

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M1-02 悬浮窗尺寸与定位数学单测（纯 Kotlin，不依赖 Android）：
 * 窗口 = 包围盒 + 留白；默认居中于 WindowMetrics bounds；偏移按最短边比例；旋转后重算；安全区避让；越界夹取。
 */
class OverlayWindowLayoutTest {

    private val portrait = OverlayWindowLayout.Area(0, 0, 1220, 2712) // 本机竖屏 1220×2712
    private val landscape = OverlayWindowLayout.Area(0, 0, 2712, 1220)
    private val noInsets = OverlayWindowLayout.Insets()

    private fun centerX(p: OverlayWindowLayout.Point, side: Int): Float = p.x + side / 2f
    private fun centerY(p: OverlayWindowLayout.Point, side: Int): Float = p.y + side / 2f

    // ---- 尺寸 ----

    @Test
    fun `window side equals bounding box plus AA padding`() {
        // size 18 / outline 1 → halfExtent = 9dp → 窗口 = 18 + 4(留白) = 22dp
        val geometry = CrosshairRenderer.computeGeometry(ReticleShape.DOT_RING, ReticleParams(size = 18, outline = 1))
        assertEquals(9f, geometry.halfExtentDp, 0.0001f)
        assertEquals(22f, OverlayWindowLayout.windowSideDp(geometry), 0.0001f)
    }

    @Test
    fun `window side in px rounds up and is at least 1`() {
        val geometry = CrosshairRenderer.computeGeometry(ReticleShape.DOT, ReticleParams(size = 18, outline = 1))
        assertEquals(66, OverlayWindowLayout.windowSidePx(geometry, density = 3f)) // 22dp × 3
        assertEquals(55, OverlayWindowLayout.windowSidePx(geometry, density = 2.5f)) // 55.0
        val tiny = CrosshairRenderer.computeGeometry(ReticleShape.DOT, ReticleParams(size = 8, outline = 0))
        // halfExtent 4dp → 12dp；密度 1.1 → 13.2 → 14px
        assertEquals(14, OverlayWindowLayout.windowSidePx(tiny, density = 1.1f))
    }

    @Test
    fun `window side is bounding box only for every shape plus padding`() {
        for (shape in ReticleShape.entries) {
            val params = ReticleParams(size = 40, outline = 2)
            val geometry = CrosshairRenderer.computeGeometry(shape, params)
            val expectedDp = geometry.halfExtentDp * 2f + OverlayWindowLayout.WINDOW_PADDING_DP
            assertEquals(shape.name, expectedDp, OverlayWindowLayout.windowSideDp(geometry), 0.0001f)
            // 窗口大小远小于屏幕（不铺满）
            assertTrue(shape.name, OverlayWindowLayout.windowSidePx(geometry, 3f) < portrait.width)
        }
    }

    // ---- 居中 ----

    @Test
    fun `zero offset centers window on display bounds in portrait`() {
        val side = 66
        val p = OverlayWindowLayout.position(portrait, noInsets, side, 0f, 0f)
        assertEquals(610f, centerX(p, side), 0.5f)
        assertEquals(1356f, centerY(p, side), 0.5f)
        assertEquals((1220 - side) / 2, p.x)
        assertEquals((2712 - side) / 2, p.y)
    }

    @Test
    fun `zero offset centers window on display bounds in landscape`() {
        val side = 66
        val p = OverlayWindowLayout.position(landscape, noInsets, side, 0f, 0f)
        assertEquals(1356f, centerX(p, side), 0.5f)
        assertEquals(610f, centerY(p, side), 0.5f)
    }

    @Test
    fun `system bar and cutout insets do not shift the default centered anchor`() {
        val side = 66
        val portraitInsets = OverlayWindowLayout.Insets(left = 0, top = 110, right = 0, bottom = 63)
        val landscapeInsets = OverlayWindowLayout.Insets(left = 0, top = 0, right = 126, bottom = 0) // 横屏挖孔 + 导航栏
        val p1 = OverlayWindowLayout.position(portrait, portraitInsets, side, 0f, 0f)
        val p2 = OverlayWindowLayout.position(landscape, landscapeInsets, side, 0f, 0f)
        assertEquals(610f, centerX(p1, side), 0.5f) // PRD 8.2：中心点 = bounds 中心（AC-06 ≤ 2dp）
        assertEquals(1356f, centerY(p1, side), 0.5f)
        assertEquals(1356f, centerX(p2, side), 0.5f)
        assertEquals(610f, centerY(p2, side), 0.5f)
    }

    @Test
    fun `rotation to landscape and back restores identical centers`() {
        val side = 66
        val before = OverlayWindowLayout.position(portrait, noInsets, side, 0f, 0f)
        OverlayWindowLayout.position(landscape, noInsets, side, 0f, 0f)
        val after = OverlayWindowLayout.position(portrait, noInsets, side, 0f, 0f)
        assertEquals(before, after)
    }

    // ---- 偏移按最短边比例 ----

    @Test
    fun `offset scales by shortest side`() {
        val side = 66
        // 竖屏最短边 1220：0.1 → 122px
        val portraitPos = OverlayWindowLayout.position(portrait, noInsets, side, 0.1f, 0.1f)
        assertEquals(610f + 122f, centerX(portraitPos, side), 0.5f)
        assertEquals(1356f + 122f, centerY(portraitPos, side), 0.5f)
    }

    @Test
    fun `same ratio restores same relative offset after rotation`() {
        val side = 66
        val ratio = 0.1f
        // 竖屏向右移 0.1×最短边；横屏仍以最短边（1220）为基准纵向移 0.1×1220
        val portraitPos = OverlayWindowLayout.position(portrait, noInsets, side, ratio, 0f)
        val landscapePos = OverlayWindowLayout.position(landscape, noInsets, side, 0f, ratio)
        assertEquals(610f + ratio * 1220, centerX(portraitPos, side), 0.5f)
        assertEquals(610f + ratio * 1220, centerY(landscapePos, side), 0.5f)
    }

    @Test
    fun `same ratio gives scaled offset on a different resolution`() {
        val side = 66
        val small = OverlayWindowLayout.Area(0, 0, 720, 1600) // 最短边 720
        val p = OverlayWindowLayout.position(small, noInsets, side, 0.1f, -0.05f)
        assertEquals(360f + 72f, centerX(p, side), 0.5f)
        assertEquals(800f - 36f, centerY(p, side), 0.5f)
    }

    @Test
    fun `negative offsets move left and up`() {
        val side = 66
        val p = OverlayWindowLayout.position(portrait, noInsets, side, -0.1f, -0.1f)
        assertEquals(610f - 122f, centerX(p, side), 0.5f)
        assertEquals(1356f - 122f, centerY(p, side), 0.5f)
    }

    // ---- 安全区避让与越界夹取 ----

    @Test
    fun `extreme positive offset is clamped to safe area edge`() {
        val side = 66
        val insets = OverlayWindowLayout.Insets(left = 0, top = 110, right = 126, bottom = 63)
        val p = OverlayWindowLayout.position(portrait, insets, side, 10f, 10f)
        // 右 / 下边界停在安全区（避开导航栏）
        assertEquals(1220 - 126 - side / 2f, centerX(p, side), 0.5f)
        assertEquals(2712 - 63 - side / 2f, centerY(p, side), 0.5f)
        assertEquals(1220 - 126 - side, p.x)
        assertEquals(2712 - 63 - side, p.y)
    }

    @Test
    fun `extreme negative offset is clamped to safe area top start`() {
        val side = 66
        val insets = OverlayWindowLayout.Insets(left = 30, top = 110, right = 0, bottom = 63)
        val p = OverlayWindowLayout.position(portrait, insets, side, -10f, -10f)
        assertEquals(30 + side / 2f, centerX(p, side), 0.5f)
        assertEquals(110 + side / 2f, centerY(p, side), 0.5f)
        assertEquals(30, p.x)
        assertEquals(110, p.y)
    }

    @Test
    fun `offset that would cross into cutout is pushed back into safe area`() {
        val side = 66
        val insets = OverlayWindowLayout.Insets(left = 0, top = 110, right = 0, bottom = 0)
        // 竖屏向上偏移到状态栏区域：中心被夹到 top inset + half
        val p = OverlayWindowLayout.position(portrait, insets, side, 0f, -1.05f)
        assertEquals(110f + side / 2f, centerY(p, side), 0.5f)
        assertEquals(110, p.y)
    }

    @Test
    fun `window is always kept inside display bounds`() {
        val insets = OverlayWindowLayout.Insets(left = 20, top = 100, right = 20, bottom = 60)
        for (rx in listOf(-5f, -0.5f, -0.05f, 0f, 0.05f, 0.5f, 5f)) {
            for (ry in listOf(-5f, -0.5f, -0.05f, 0f, 0.05f, 0.5f, 5f)) {
                for (side in listOf(44, 66, 300, 600)) {
                    val p = OverlayWindowLayout.position(portrait, insets, side, rx, ry)
                    assertTrue("x=$p side=$side", p.x >= 0 && p.x + side <= portrait.width)
                    assertTrue("y=$p side=$side", p.y >= 0 && p.y + side <= portrait.height)
                }
            }
        }
    }

    @Test
    fun `window larger than safe area falls back to display bounds`() {
        val side = 450
        val area = OverlayWindowLayout.Area(0, 0, 300, 600)
        val insets = OverlayWindowLayout.Insets(left = 0, top = 150, right = 0, bottom = 150) // 安全区高 300 < 450
        val p = OverlayWindowLayout.position(area, insets, side, 0f, 0f)
        assertEquals(150f, centerX(p, side), 0.5f)
        assertEquals(300f, centerY(p, side), 0.5f)
        assertEquals(-75, p.x) // 宽度 300 < 窗口 450：横向只能居中于显示区域
        assertEquals(75, p.y) // 纵向安全区放不下窗口 → 退回显示区域居中
    }

    @Test
    fun `window wider than display centers on display`() {
        val area = OverlayWindowLayout.Area(0, 0, 300, 600)
        val p = OverlayWindowLayout.position(area, noInsets, windowSidePx = 400, offsetXRatio = 0f, offsetYRatio = 0f)
        assertEquals(150f, centerX(p, 400), 0.5f)
        assertEquals(-50, p.x)
    }
}
