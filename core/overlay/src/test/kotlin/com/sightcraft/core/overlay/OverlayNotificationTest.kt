package com.sightcraft.core.overlay

import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** M2-03 通知栏文案与「下一套预设」计算（纯函数单测）。 */
class OverlayNotificationTest {

    private fun preset(id: String, name: String) = OverlayPreset(
        id = id,
        name = name,
        content = OverlayContent(ReticleShape.DOT_RING, ReticleParams()),
    )

    private val presets = listOf(
        preset("a", "红点圈"),
        preset("b", "竞技十字"),
        preset("c", "高对比圆环"),
    )

    @Test
    fun displayName_prefersActivePresetName_evenForBuiltin() {
        // 当前生效为官方模板（不在可切换列表）：通知标题仍显示官方模板名
        val feed = OverlayPresetFeed(presets = presets, activePresetId = "builtin-x", activePresetName = "熔岩点环")
        assertEquals("熔岩点环", OverlayNotification.displayName(feed))
    }

    @Test
    fun displayName_fallsBackToSwitchableThenFirstThenDefault() {
        assertEquals(
            "竞技十字",
            OverlayNotification.displayName(OverlayPresetFeed(presets = presets, activePresetId = "b")),
        )
        assertEquals(
            "红点圈",
            OverlayNotification.displayName(OverlayPresetFeed(presets = presets, activePresetId = null)),
        )
        assertEquals(
            OverlayNotification.DEFAULT_PRESET_NAME,
            OverlayNotification.displayName(OverlayPresetFeed()),
        )
    }

    @Test
    fun title_showsPresetNameAndSwitchState() {
        assertEquals("红点圈 · 运行中", OverlayNotification.title("红点圈", reticleVisible = true))
        assertEquals("红点圈 · 已关闭", OverlayNotification.title("红点圈", reticleVisible = false))
    }

    @Test
    fun body_reflectsVisibilityAndPaused() {
        assertEquals("准星显示中 · 可在此开关或切换下一套", OverlayNotification.body(reticleVisible = true, paused = false))
        assertEquals("准星已关闭 · 悬浮小窗与通知仍可控制", OverlayNotification.body(reticleVisible = false, paused = false))
        assertEquals("已暂停（锁屏中）· 亮屏后自动恢复", OverlayNotification.body(reticleVisible = true, paused = true))
    }

    @Test
    fun toggleActionLabel_switchesWithVisibility() {
        assertEquals("关闭准星", OverlayNotification.toggleActionLabel(true))
        assertEquals("开启准星", OverlayNotification.toggleActionLabel(false))
    }

    @Test
    fun nextPreset_cyclesInOrderAndWraps() {
        assertEquals("b", OverlayNotification.nextPreset(presets, "a")?.id)
        assertEquals("c", OverlayNotification.nextPreset(presets, "b")?.id)
        assertEquals("a", OverlayNotification.nextPreset(presets, "c")?.id)
    }

    @Test
    fun nextPreset_startsFromFirst_whenActiveIsBuiltinOrMissing() {
        assertEquals("a", OverlayNotification.nextPreset(presets, "builtin-x")?.id)
        assertEquals("a", OverlayNotification.nextPreset(presets, null)?.id)
    }

    @Test
    fun text_uses_statefulCopyWhileControlsEnabled() {
        val on = OverlayNotification.text("红点圈", reticleVisible = true, paused = false, controlsEnabled = true)
        assertEquals("红点圈 · 运行中", on.title)
        assertEquals("准星显示中 · 可在此开关或切换下一套", on.body)
        val off = OverlayNotification.text("红点圈", reticleVisible = false, paused = false, controlsEnabled = true)
        assertEquals("红点圈 · 已关闭", off.title)
        assertEquals("准星已关闭 · 悬浮小窗与通知仍可控制", off.body)
        val paused = OverlayNotification.text("红点圈", reticleVisible = true, paused = true, controlsEnabled = true)
        assertEquals("已暂停（锁屏中）· 亮屏后自动恢复", paused.body)
    }

    @Test
    fun text_fallsBackToMinimalCopyWhenNotificationControlsDisabled() {
        // 关闭常驻通知快捷控制后：无论预设名 / 显隐 / 锁屏暂停，一律精简文案，不提示通知栏操作
        for (visible in listOf(true, false)) {
            for (paused in listOf(true, false)) {
                val text = OverlayNotification.text("红点圈", visible, paused, controlsEnabled = false)
                assertEquals(OverlayNotification.MINIMAL_TITLE, text.title)
                assertEquals(OverlayNotification.MINIMAL_BODY, text.body)
            }
        }
        // 精简文案不暴露当前预设名，并说明如何重新开启
        assertFalse(OverlayNotification.MINIMAL_BODY.contains("红点圈"))
        assertTrue(OverlayNotification.MINIMAL_BODY.contains("设置"))
    }

    @Test
    fun nextPreset_emptyListReturnsNull_singlePresetReturnsItself() {
        assertNull(OverlayNotification.nextPreset(emptyList(), "a"))
        val single = listOf(preset("only", "唯一"))
        assertEquals("only", OverlayNotification.nextPreset(single, "only")?.id)
        assertEquals("only", OverlayNotification.nextPreset(single, "missing")?.id)
    }
}
