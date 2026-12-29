package com.sightcraft.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 模型默认值与 PRD 5.1.1 对齐、取值范围与色板、序列化名口径的守护测试。 */
class ReticleModelTest {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test
    fun `default reticle params match PRD 5_1_1`() {
        val p = ReticleParams()
        assertEquals("#FF3B30", p.color)
        assertEquals(24, p.size)
        assertEquals(3, p.thickness)
        assertEquals(1, p.outline)
        assertEquals("#000000", p.outlineColor)
        assertEquals(30, p.gap)
        assertEquals(100, p.alpha)
        assertEquals(0, p.rotation)
        assertEquals(ReticleAnimation.NONE, p.animation)
        assertTrue(ReticleLimits.isWithinRange(p))
    }

    @Test
    fun `limits boundaries follow PRD ranges`() {
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(size = 7)))
        assertTrue(ReticleLimits.isWithinRange(ReticleParams(size = 8)))
        assertTrue(ReticleLimits.isWithinRange(ReticleParams(size = 200)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(size = 201)))

        assertFalse(ReticleLimits.isWithinRange(ReticleParams(thickness = 0)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(thickness = 21)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(outline = 7)))
        assertTrue(ReticleLimits.isWithinRange(ReticleParams(outline = 0)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(gap = 51)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(alpha = 19)))
        assertTrue(ReticleLimits.isWithinRange(ReticleParams(alpha = 20)))
        assertFalse(ReticleLimits.isWithinRange(ReticleParams(rotation = 361)))
    }

    @Test
    fun `preset palette has 8 valid colors in tokens order`() {
        assertEquals(8, ReticleLimits.PRESET_COLORS.size)
        assertEquals("#FF3B30", ReticleLimits.PRESET_COLORS.first())
        assertEquals("#FFFFFF", ReticleLimits.PRESET_COLORS.last())
        assertTrue(ReticleLimits.PRESET_COLORS.all(ReticleLimits::isValidHexColor))
        assertEquals("#FF8A00", ReticleLimits.PRESET_COLORS[1])
    }

    @Test
    fun `hex color validation and argb conversion`() {
        assertTrue(ReticleLimits.isValidHexColor("#00E5FF"))
        assertTrue(ReticleLimits.isValidHexColor("#aabbcc"))
        assertFalse(ReticleLimits.isValidHexColor("FF3B30"))
        assertFalse(ReticleLimits.isValidHexColor("#FF3B3"))
        assertFalse(ReticleLimits.isValidHexColor("#GGGGGG"))
        assertEquals(0xFFFF3B30L, ReticleLimits.hexToArgb("#FF3B30"))
        assertNull(ReticleLimits.hexToArgb("red"))
    }

    @Test
    fun `shape serial names match CrossCode wire names`() {
        val expected = listOf("dot", "cross", "ring", "tee", "dot_ring", "cross_ring", "corner")
        assertEquals(expected, ReticleShape.entries.map { it.wireName })
        for (name in expected) {
            val encoded = json.encodeToString(ReticleShape.fromWireName(name)!!)
            assertEquals("\"$name\"", encoded)
        }
        assertNull(ReticleShape.fromWireName("diamond"))
    }

    @Test
    fun `settings defaults keep analytics off until D8 is decided`() {
        val settings = AppSettings()
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertTrue(settings.hapticsEnabled)
        assertTrue(settings.doubleTapSwitch)
        assertFalse(settings.analyticsOptIn)
        assertTrue(settings.notificationEnabled)
    }

    @Test
    fun `overlay state defaults are disabled and centered`() {
        val state = OverlayState()
        assertFalse(state.enabled)
        assertNull(state.activePresetId)
        assertEquals(0f, state.offsetXRatio, 0f)
        assertEquals(0f, state.offsetYRatio, 0f)
        assertEquals(OverlayState.DEFAULT_BALL_X, state.ballX, 0f)
        assertEquals(OverlayState.DEFAULT_BALL_Y, state.ballY, 0f)
        assertTrue(state.ballVisible)
    }

    @Test
    fun `settings include ball size and lock defaults`() {
        val settings = AppSettings()
        assertEquals(BallSize.MEDIUM, settings.ballSize)
        assertFalse(settings.ballLocked)
    }

    @Test
    fun `ball sizes follow D10 design tokens and serial names`() {
        assertEquals(listOf(48, 60, 72), BallSize.entries.map { it.sizeDp })
        assertEquals(listOf(15, 19, 22), BallSize.entries.map { it.cornerRadiusDp })
        assertEquals(listOf(23, 30, 38), BallSize.entries.map { it.iconSizeDp })
        assertEquals(BallSize.MEDIUM, BallSize.DEFAULT)
        assertEquals("\"small\"", json.encodeToString(BallSize.SMALL))
        assertEquals("\"medium\"", json.encodeToString(BallSize.MEDIUM))
        assertEquals("\"large\"", json.encodeToString(BallSize.LARGE))
        assertEquals(BallSize.LARGE, BallSize.fromNameOrNull("LARGE"))
        assertNull(BallSize.fromNameOrNull("huge"))
    }
}
