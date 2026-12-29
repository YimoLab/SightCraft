package com.sightcraft.core.overlay

import com.sightcraft.core.model.OverlayState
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

    // ---- M1-05 位置调整 ----

    @Test
    fun `positionForCenter keeps center when adjust mode enlarges window`() {
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val before = OverlayWindowLayout.positionForCenter(portrait, insets, 66, 700f, 1200f)
        val after = OverlayWindowLayout.positionForCenter(portrait, insets, 144, 700f, 1200f)
        assertEquals(700f, centerX(before, 66), 0.5f)
        assertEquals(1200f, centerY(before, 66), 0.5f)
        assertEquals(700f, centerX(after, 144), 0.5f)
        assertEquals(1200f, centerY(after, 144), 0.5f)
    }

    @Test
    fun `positionForCenter clamps desired center into safe area`() {
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val p = OverlayWindowLayout.positionForCenter(portrait, insets, 144, -500f, 99999f)
        assertEquals(72f, centerX(p, 144), 0.5f)
        assertEquals(2712 - 63 - 72f, centerY(p, 144), 0.5f)
    }

    @Test
    fun `ratiosForCenter quantizes offset to whole dp and round trips`() {
        val density = 3f
        // 偏移 100px = 33.33dp → 量化到 33dp = 99px
        val ratios = OverlayWindowLayout.ratiosForCenter(portrait, density, 610f + 100f, 1356f - 100f)
        assertEquals(99f / 1220f, ratios.x, 1e-6f)
        assertEquals(-99f / 1220f, ratios.y, 1e-6f)
        val restored = OverlayWindowLayout.position(portrait, noInsets, 66, ratios.x, ratios.y)
        assertEquals(610f + 99f, centerX(restored, 66), 0.5f)
        assertEquals(1356f - 99f, centerY(restored, 66), 0.5f)
    }

    @Test
    fun `ratiosForCenter exact dp offset restores identical center`() {
        val density = 3f
        val targetX = 610f + 41f * density // 41dp
        val targetY = 1356f - 17f * density
        val ratios = OverlayWindowLayout.ratiosForCenter(portrait, density, targetX, targetY)
        val restored = OverlayWindowLayout.position(portrait, noInsets, 144, ratios.x, ratios.y)
        assertEquals(targetX, centerX(restored, 144), 0.5f)
        assertEquals(targetY, centerY(restored, 144), 0.5f)
    }

    @Test
    fun `ratiosForCenter zero offset stays zero`() {
        val ratios = OverlayWindowLayout.ratiosForCenter(portrait, 2.75f, 610f, 1356f)
        assertEquals(0f, ratios.x, 0f)
        assertEquals(0f, ratios.y, 0f)
    }

    // ---- M2-01 悬浮小窗 ----

    @Test
    fun `ball default ratios land near top right inside safe area`() {
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val side = 180
        val p = OverlayWindowLayout.ballPosition(
            portrait, insets, side, OverlayState.DEFAULT_BALL_X, OverlayState.DEFAULT_BALL_Y,
        )
        assertEquals(110, p.y) // 夹到状态栏下方
        assertTrue(p.x > portrait.width / 2)
        assertTrue(p.x + side <= portrait.width)
        assertEquals(0.38f * 1220f + 610f, centerX(p, side), 1f)
    }

    @Test
    fun `ballPosition keeps ball on screen for extreme ratios and all sizes in both orientations`() {
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        for (area in listOf(portrait, landscape, OverlayWindowLayout.Area(0, 0, 720, 1600))) {
            for (side in listOf(144, 180, 216)) {
                for (rx in listOf(-5f, -0.6f, 0f, 0.4f, 0.6f, 5f)) {
                    for (ry in listOf(-5f, -0.9f, 0f, 0.9f, 5f)) {
                        val p = OverlayWindowLayout.ballPosition(area, insets, side, rx, ry)
                        assertTrue("x=$p", p.x >= area.left && p.x + side <= area.right)
                        assertTrue("y=$p", p.y >= area.top && p.y + side <= area.bottom)
                    }
                }
            }
        }
    }

    @Test
    fun `snapBall sticks to nearest edge`() {
        val side = 180
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val right = OverlayWindowLayout.snapBall(portrait, insets, side, 1000f, 1300f)
        assertEquals(OverlayWindowLayout.SnapEdge.RIGHT, right.edge)
        assertEquals(1220f - side / 2f, right.centerX, 0.01f)
        assertEquals(1300f, right.centerY, 0.01f)
        assertEquals(1220 - side, OverlayWindowLayout.positionForCenter(portrait, insets, side, right.centerX, right.centerY).x)

        val left = OverlayWindowLayout.snapBall(portrait, insets, side, 200f, 800f)
        assertEquals(OverlayWindowLayout.SnapEdge.LEFT, left.edge)
        assertEquals(side / 2f, left.centerX, 0.01f)

        val top = OverlayWindowLayout.snapBall(portrait, insets, side, 600f, 300f)
        assertEquals(OverlayWindowLayout.SnapEdge.TOP, top.edge)
        assertEquals(110f + side / 2f, top.centerY, 0.01f)

        val bottom = OverlayWindowLayout.snapBall(portrait, insets, side, 600f, 2500f)
        assertEquals(OverlayWindowLayout.SnapEdge.BOTTOM, bottom.edge)
        assertEquals(2712f - 63f - side / 2f, bottom.centerY, 0.01f)
    }

    @Test
    fun `snapBall clamps offset axis into safe area`() {
        val side = 180
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val snap = OverlayWindowLayout.snapBall(portrait, insets, side, 99999f, -99999f)
        // 右边缘（与顶部同距时按 LEFT→RIGHT→TOP→BOTTOM 取先者）；纵向被夹到安全区顶部
        assertEquals(OverlayWindowLayout.SnapEdge.RIGHT, snap.edge)
        assertEquals(1220f - side / 2f, snap.centerX, 0.01f)
        assertEquals(110f + side / 2f, snap.centerY, 0.01f)
    }

    @Test
    fun `snapBall distances are measured to safe area edges`() {
        val side = 180
        val insets = OverlayWindowLayout.Insets(left = 40, top = 100, right = 100, bottom = 80)
        // 靠近右侧安全边界（1220-100）而非显示边界（1220）
        val snap = OverlayWindowLayout.snapBall(portrait, insets, side, 1040f, 1356f)
        assertEquals(OverlayWindowLayout.SnapEdge.RIGHT, snap.edge)
        assertEquals(1220f - 100f - side / 2f, snap.centerX, 0.01f)
    }

    @Test
    fun `snapped ball ratio round trips within one dp`() {
        val side = 180
        val density = 3f
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val snap = OverlayWindowLayout.snapBall(portrait, insets, side, 1000f, 1300f)
        val ratios = OverlayWindowLayout.ratiosForCenter(portrait, density, snap.centerX, snap.centerY)
        val restored = OverlayWindowLayout.ballPosition(portrait, insets, side, ratios.x, ratios.y)
        assertEquals(snap.centerX, centerX(restored, side), density + 0.5f) // ≤ 1dp
        assertEquals(snap.centerY, centerY(restored, side), density + 0.5f)
    }

    @Test
    fun `ball stays on screen after rotation with remembered ratio`() {
        val side = 180
        val density = 3f
        val insets = OverlayWindowLayout.Insets(0, 110, 0, 63)
        val snap = OverlayWindowLayout.snapBall(portrait, insets, side, 1000f, 2600f)
        assertEquals(OverlayWindowLayout.SnapEdge.BOTTOM, snap.edge)
        val ratios = OverlayWindowLayout.ratiosForCenter(portrait, density, snap.centerX, snap.centerY)
        val p = OverlayWindowLayout.ballPosition(landscape, noInsets, side, ratios.x, ratios.y)
        assertTrue(p.x >= 0 && p.x + side <= landscape.width)
        assertTrue(p.y >= 0 && p.y + side <= landscape.height)
    }

    // ---- M2-02 小窗菜单定位 ----

    private val menuW = 900 // 300dp @ 3x
    private val menuH = 954 // 318dp @ 3x
    private val gap = 24 // 8dp @ 3x
    private val ball = 180 // 60dp @ 3x
    private val statusBar = OverlayWindowLayout.Insets(0, 110, 0, 63)

    @Test
    fun `menu opens above ball centered horizontally when there is room`() {
        val ballX = 500
        val ballY = 2300
        val p = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, ballX, ballY, ball, gap)
        // 竖直：小窗上方留 8dp 间距
        assertEquals(ballY - gap - menuH, p.y)
        // 水平：菜单中心对齐小窗中心 → x = ballX + ball/2 - menuW/2
        assertEquals(ballX + ball / 2 - menuW / 2, p.x)
        // 不遮挡小窗
        assertTrue(p.y + menuH + gap <= ballY)
    }

    @Test
    fun `menu flips below ball when ball is near the top`() {
        val ballX = 500
        val ballY = 130
        val p = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, ballX, ballY, ball, gap)
        assertEquals(ballY + ball + gap, p.y)
        assertTrue(p.y > ballY)
        assertTrue(p.y + menuH <= portrait.height)
    }

    @Test
    fun `menu stays inside horizontal safe area near screen edges`() {
        val right = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, 1040, 2300, ball, gap)
        assertEquals(portrait.right - statusBar.right - menuW, right.x)
        val left = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, 0, 2300, ball, gap)
        assertEquals(statusBar.left, left.x)
    }

    @Test
    fun `menu respects top and bottom insets`() {
        // 小窗贴顶：翻到下方，且不越过底部安全区
        val low = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, 500, 2712 - ball, ball, gap)
        // 小窗贴底：优先放上方；上方放不下时夹进安全区
        assertTrue(low.y >= statusBar.top)
        assertTrue(low.y + menuH <= portrait.bottom - statusBar.bottom)
        val veryLow = OverlayWindowLayout.menuPosition(portrait, statusBar, menuW, menuH, 500, 2712 - 10, ball, gap)
        // 小窗压到导航栏内：菜单仍夹在底部安全区之上
        assertEquals(2712 - statusBar.bottom - menuH, veryLow.y)
        assertTrue(veryLow.y >= statusBar.top)
        assertTrue(veryLow.y + menuH <= portrait.bottom - statusBar.bottom)
    }

    @Test
    fun `menu in landscape stays fully inside safe area`() {
        val landInsets = OverlayWindowLayout.Insets(110, 0, 110, 0)
        val ballX = 2400
        val ballY = 600
        val p = OverlayWindowLayout.menuPosition(landscape, landInsets, menuW, menuH, ballX, ballY, ball, gap)
        assertTrue(p.x >= landInsets.left)
        assertTrue(p.x + menuW <= landscape.width - landInsets.right)
        assertTrue(p.y >= 0)
        assertTrue(p.y + menuH <= landscape.height)
    }

    @Test
    fun `menu taller than safe area falls back to display bounds`() {
        // 安全区高度 1080 − 110 − 63 = 907 < 菜单 954，但显示区域 1080 放得下
        val medium = OverlayWindowLayout.Area(0, 0, 1220, 1080)
        val p = OverlayWindowLayout.menuPosition(medium, statusBar, menuW, menuH, 500, 800, ball, gap)
        assertEquals(medium.height - menuH, p.y)
        assertTrue(p.y + menuH <= medium.height)
        // 连显示区域都放不下时垂直居中（上下均分裁切），不崩溃
        val tiny = OverlayWindowLayout.Area(0, 0, 1220, 900)
        val t = OverlayWindowLayout.menuPosition(tiny, statusBar, menuW, menuH, 500, 780, ball, gap)
        assertEquals((tiny.height - menuH) / 2, t.y)
    }
}
