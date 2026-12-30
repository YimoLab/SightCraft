package com.sightcraft.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** M5-03 编辑器草稿与已保存预设的一致性判定（草稿恢复提示 / 自动清除）。 */
class PresetDraftTest {

    private val preset = Preset(
        id = "p1",
        name = "红点圈",
        shape = ReticleShape.DOT_RING,
        params = ReticleParams(color = "#FF3B30", size = 24, thickness = 3, outline = 1, gap = 30, alpha = 100),
        isBuiltin = false,
    )

    private fun draft(
        name: String = preset.name,
        shape: ReticleShape = preset.shape,
        params: ReticleParams = preset.params,
    ) = PresetDraft(presetId = preset.id, name = name, shape = shape, params = params)

    @Test
    fun matchesSaved_identicalContent() {
        assertTrue(draft().matchesSaved(preset))
    }

    @Test
    fun matchesSaved_nameIsTrimmedBeforeComparing() {
        assertTrue(draft(name = "  红点圈 ").matchesSaved(preset))
    }

    @Test
    fun differsWhenNameShapeOrAnyParamChanges() {
        assertFalse(draft(name = "红点圈 2").matchesSaved(preset))
        assertFalse(draft(name = "").matchesSaved(preset))
        assertFalse(draft(shape = ReticleShape.CROSS).matchesSaved(preset))
        assertFalse(draft(params = preset.params.copy(size = 25)).matchesSaved(preset))
        assertFalse(draft(params = preset.params.copy(color = "#00E5FF")).matchesSaved(preset))
        assertFalse(draft(params = preset.params.copy(alpha = 80)).matchesSaved(preset))
        assertFalse(draft(params = preset.params.copy(outlineColor = "#FFFFFF")).matchesSaved(preset))
    }
}
