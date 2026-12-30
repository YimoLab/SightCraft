package com.sightcraft.core.data

import androidx.datastore.core.CorruptionException
import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.BallSize
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.PresetDraft
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.model.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SightCraftStateSerializerTest {

    private fun decode(text: String): PersistedState = runBlocking {
        SightCraftStateSerializer.readFrom(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))
    }

    private fun encode(state: PersistedState): String = runBlocking {
        val out = ByteArrayOutputStream()
        SightCraftStateSerializer.writeTo(state, out)
        out.toString(Charsets.UTF_8.name())
    }

    private fun sampleState() = PersistedState(
        seedVersion = 1,
        presets = listOf(
            Preset(
                id = "p-1",
                name = "红点圈",
                shape = ReticleShape.DOT_RING,
                params = ReticleParams(
                    color = "#00E5FF",
                    size = 18,
                    thickness = 4,
                    outline = 2,
                    outlineColor = "#FFFFFF",
                    gap = 25,
                    alpha = 80,
                    rotation = 90,
                    animation = ReticleAnimation.BREATHING,
                ),
                isBuiltin = false,
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_000_500L,
                sortOrder = 2,
            ),
        ),
        overlay = OverlayState(
            enabled = true,
            activePresetId = "p-1",
            offsetXRatio = 0.125f,
            offsetYRatio = -0.25f,
            ballX = 0.5f,
            ballY = 0.75f,
            ballVisible = false,
        ),
        settings = AppSettings(
            themeMode = ThemeMode.LIGHT,
            hapticsEnabled = false,
            doubleTapSwitch = false,
            analyticsOptIn = true,
            notificationEnabled = false,
            ballSize = BallSize.LARGE,
            ballLocked = true,
        ),
        draft = PresetDraft(
            presetId = "p-1",
            name = "草稿",
            shape = ReticleShape.CROSS,
            params = ReticleParams(size = 32, thickness = 4),
            updatedAt = 1_700_000_001_000L,
        ),
    )

    @Test
    fun `round trip keeps every field`() {
        val original = sampleState()
        assertEquals(original, decode(encode(original)))
    }

    @Test
    fun `written json uses PRD field names`() {
        val text = encode(sampleState())
        for (key in listOf(
            "\"schemaVersion\"", "\"seedVersion\"", "\"presets\"", "\"overlay\"", "\"settings\"",
            "\"id\"", "\"name\"", "\"shape\"", "\"params\"", "\"isBuiltin\"", "\"createdAt\"", "\"updatedAt\"", "\"sortOrder\"",
            "\"color\"", "\"size\"", "\"thickness\"", "\"outline\"", "\"outlineColor\"", "\"gap\"", "\"alpha\"", "\"rotation\"", "\"animation\"",
            "\"enabled\"", "\"activePresetId\"", "\"offsetXRatio\"", "\"offsetYRatio\"", "\"ballX\"", "\"ballY\"", "\"ballVisible\"",
            "\"themeMode\"", "\"hapticsEnabled\"", "\"doubleTapSwitch\"", "\"analyticsOptIn\"", "\"notificationEnabled\"",
            "\"ballSize\"", "\"ballLocked\"", "\"onboardingCompleted\"", "\"ballCoachSeen\"", "\"draft\"", "\"presetId\"",
        )) {
            assertTrue("缺少字段 $key，实际 JSON：$text", text.contains(key))
        }
        assertTrue(text.contains("\"shape\":\"dot_ring\""))
        assertTrue(text.contains("\"ballSize\":\"large\""))
        assertTrue(text.contains("\"ballLocked\":true"))
    }

    @Test
    fun `no draft encodes as null and decodes back to null`() {
        val text = encode(PersistedState())
        assertTrue(text.contains("\"draft\":null"))
        assertEquals(null, decode(text).draft)
    }

    @Test
    fun `empty object decodes to defaults`() {
        assertEquals(PersistedState(), decode("{}"))
        assertEquals(0, decode("{}").seedVersion)
    }

    @Test
    fun `seed version round trips and missing seed version defaults to zero`() {
        assertEquals(1, decode(encode(sampleState())).seedVersion)
        assertEquals(0, decode("""{"schemaVersion":1,"presets":[]}""").seedVersion)
    }

    @Test
    fun `missing nested sections fall back to defaults`() {
        val state = decode("""{"schemaVersion":1,"overlay":{"enabled":true}}""")
        assertTrue(state.overlay.enabled)
        assertEquals(OverlayState().ballX, state.overlay.ballX, 0f) // 其余字段取默认值
        assertTrue(state.overlay.ballVisible)
        assertEquals(AppSettings(), state.settings)
        assertEquals(emptyList<Preset>(), state.presets)
        assertEquals(null, state.draft)
    }

    @Test
    fun `unknown fields are ignored for forward compatibility`() {
        val state = decode(
            """
            {"schemaVersion":1,"futureTopLevel":{"a":1},
             "settings":{"themeMode":"dark","futureToggle":true},
             "overlay":{"enabled":true,"futureField":"x"},
             "presets":[{"id":"p-2","name":"十字","shape":"cross","futureParam":42}]}
            """.trimIndent(),
        )
        assertTrue(state.overlay.enabled)
        assertEquals(ThemeMode.DARK, state.settings.themeMode)
        assertEquals(1, state.presets.size)
        assertEquals(ReticleShape.CROSS, state.presets.first().shape)
        assertEquals("p-2", state.presets.first().id)
    }

    @Test(expected = CorruptionException::class)
    fun `truncated json throws CorruptionException`() {
        decode("""{"presets":[{"id":"p-1","name":"红点""")
    }

    @Test(expected = CorruptionException::class)
    fun `non json content throws CorruptionException`() {
        decode("这不是 JSON")
    }

    @Test(expected = CorruptionException::class)
    fun `unknown enum value throws CorruptionException instead of crashing later`() {
        decode("""{"overlay":{"enabled":true},"settings":{"themeMode":"sepia"}}""")
    }

    @Test
    fun `default value is the all-defaults state`() {
        assertEquals(PersistedState(), SightCraftStateSerializer.defaultValue)
    }
}
