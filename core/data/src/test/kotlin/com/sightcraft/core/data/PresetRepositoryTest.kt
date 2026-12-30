package com.sightcraft.core.data

import androidx.datastore.core.DataStore
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.PresetDraft
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3-01 预设仓库验收（FR-03-02）：新建 / 保存编辑 / 重命名 / 复制 / 删除 / 排序 / 设为当前，
 * 免费 3 套上限（官方模板不计入）、名称 ≤16 字、参数范围校验、内置模板只读、删除清理引用与草稿。
 */
class PresetRepositoryTest {

    private class FakeDataStore<T>(initial: T) : DataStore<T> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<T> = state
        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private class Harness(initial: PersistedState = PersistedState()) {
        val state = StateRepository(FakeDataStore(initial), MutableStateFlow(null))
        var now = 1_000L
        private var seq = 0
        val repo = PresetRepository(state, clock = { now }, newId = { "id-${++seq}" })

        suspend fun snapshot(): PersistedState = state.state.first()
        suspend fun presets(): List<Preset> = repo.presets.first()
    }

    private fun builtin(id: String, name: String = "模板", sortOrder: Int = 0) = Preset(
        id = id,
        name = name,
        shape = ReticleShape.DOT_RING,
        isBuiltin = true,
        sortOrder = sortOrder,
    )

    private fun custom(id: String, name: String = "自定义", sortOrder: Int = 0) = Preset(
        id = id,
        name = name,
        shape = ReticleShape.CROSS,
        isBuiltin = false,
        sortOrder = sortOrder,
    )

    private fun <T> PresetResult<T>.ok(): T = when (this) {
        is PresetResult.Success -> value
        is PresetResult.Failure -> throw AssertionError("期望成功，实际失败：$error")
    }

    private fun PresetResult<*>.err(): PresetError = when (this) {
        is PresetResult.Failure -> error
        is PresetResult.Success -> throw AssertionError("期望失败，实际成功：$value")
    }

    @Test
    fun `create assigns id timestamps and sort order after existing presets`() = runBlocking {
        val h = Harness(PersistedState(presets = listOf(builtin("b-1", "官方", sortOrder = 0))))
        h.now = 5_000L
        val created = h.repo.create("  我的红点  ", ReticleShape.DOT_RING, ReticleParams(size = 30)).ok()
        assertEquals("id-1", created.id)
        assertEquals("我的红点", created.name)
        assertEquals(ReticleShape.DOT_RING, created.shape)
        assertEquals(30, created.params.size)
        assertEquals(false, created.isBuiltin)
        assertEquals(5_000L, created.createdAt)
        assertEquals(5_000L, created.updatedAt)
        assertEquals(1, created.sortOrder)
        assertEquals(listOf("b-1", "id-1"), h.presets().map { it.id })
    }

    @Test
    fun `name must be 1 to 16 code points after trimming`() = runBlocking {
        val h = Harness()
        assertEquals(PresetError.INVALID_NAME, h.repo.create("", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(PresetError.INVALID_NAME, h.repo.create("   ", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(PresetError.INVALID_NAME, h.repo.create("a".repeat(17), ReticleShape.DOT, ReticleParams()).err())
        assertEquals("a".repeat(16), h.repo.create("  " + "a".repeat(16) + "  ", ReticleShape.DOT, ReticleParams()).ok().name)
        // 代理对（emoji）按 1 个字符计数
        assertEquals(PresetError.INVALID_NAME, h.repo.create("😀".repeat(17), ReticleShape.DOT, ReticleParams()).err())
        assertEquals("😀".repeat(16), h.repo.create("😀".repeat(16), ReticleShape.DOT, ReticleParams()).ok().name)
    }

    @Test
    fun `params outside reticle limits are rejected`() = runBlocking {
        val h = Harness()
        assertEquals(
            PresetError.INVALID_PARAMS,
            h.repo.create("越界", ReticleShape.DOT, ReticleParams(size = 7)).err(),
        )
        assertEquals(
            PresetError.INVALID_PARAMS,
            h.repo.create("坏色", ReticleShape.DOT, ReticleParams(color = "red")).err(),
        )
        assertEquals(PresetError.INVALID_PARAMS, h.repo.create("描边", ReticleShape.DOT, ReticleParams(outline = 7)).err())
        assertTrue(h.presets().isEmpty())
    }

    @Test
    fun `free tier caps custom presets at three while builtin templates are not counted`() = runBlocking {
        val h = Harness(PersistedState(presets = listOf(builtin("b-1"), builtin("b-2"), builtin("b-3"))))
        h.repo.create("一", ReticleShape.DOT, ReticleParams()).ok()
        h.repo.create("二", ReticleShape.DOT, ReticleParams()).ok()
        h.repo.create("三", ReticleShape.DOT, ReticleParams()).ok()
        assertEquals(PresetError.LIMIT_REACHED, h.repo.create("四", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(3, h.presets().count { !it.isBuiltin })
        assertEquals(6, h.presets().size)
        assertEquals("免费版最多保存 3 套自定义预设，升级 Pro 不限", PresetError.LIMIT_REACHED.message)
    }

    @Test
    fun `update edits custom preset and keeps created time and sort order`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(
                    custom("c-1", "旧名", sortOrder = 2).copy(createdAt = 10L, updatedAt = 10L),
                    builtin("b-1", sortOrder = 0),
                ),
            ),
        )
        h.now = 90L
        val updated = h.repo.update("c-1", "新名", ReticleShape.RING, ReticleParams(size = 44, gap = 10)).ok()
        assertEquals("新名", updated.name)
        assertEquals(ReticleShape.RING, updated.shape)
        assertEquals(44, updated.params.size)
        assertEquals(10, updated.params.gap)
        assertEquals(10L, updated.createdAt)
        assertEquals(90L, updated.updatedAt)
        assertEquals(2, updated.sortOrder)
        assertEquals(PresetError.NOT_FOUND, h.repo.update("missing", "x", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(PresetError.INVALID_NAME, h.repo.update("c-1", "", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(PresetError.INVALID_PARAMS, h.repo.update("c-1", "ok", ReticleShape.DOT, ReticleParams(alpha = 10)).err())
    }

    @Test
    fun `builtin presets are immutable for update rename and delete but can be duplicated`() = runBlocking {
        val h = Harness(PersistedState(presets = listOf(builtin("b-1", "官方模板"))))
        assertEquals(PresetError.BUILTIN_IMMUTABLE, h.repo.update("b-1", "改", ReticleShape.DOT, ReticleParams()).err())
        assertEquals(PresetError.BUILTIN_IMMUTABLE, h.repo.rename("b-1", "改").err())
        assertEquals(PresetError.BUILTIN_IMMUTABLE, h.repo.delete("b-1").err())
        assertEquals(1, h.presets().size)

        val copy = h.repo.duplicate("b-1").ok()
        assertEquals("官方模板 副本", copy.name)
        assertEquals(false, copy.isBuiltin)
        assertEquals(ReticleShape.DOT_RING, copy.shape)
        assertEquals(2, h.presets().size)
        // 副本可编辑 / 可删
        assertEquals("我的模板", h.repo.rename(copy.id, "我的模板").ok().name)
    }

    @Test
    fun `rename trims and validates name`() = runBlocking {
        val h = Harness(PersistedState(presets = listOf(custom("c-1", "旧名"))))
        h.now = 42L
        val renamed = h.repo.rename("c-1", "  新名  ").ok()
        assertEquals("新名", renamed.name)
        assertEquals(42L, renamed.updatedAt)
        assertEquals(PresetError.INVALID_NAME, h.repo.rename("c-1", "12345678901234567").err())
        assertEquals(PresetError.NOT_FOUND, h.repo.rename("nope", "x").err())
    }

    @Test
    fun `duplicate generates unique names within 16 code points and counts toward the limit`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(
                    custom("c-1", "红点", sortOrder = 0),
                    custom("c-2", "红点 副本", sortOrder = 1),
                    builtin("b-long", "这是一个非常非常长的官方模板名称", sortOrder = 0),
                ),
            ),
        )
        // 已有 2 套自定义：还能复制 1 套；重名时改用「 2」
        val copy = h.repo.duplicate("c-1").ok()
        assertEquals("红点 2", copy.name)
        assertEquals(false, copy.isBuiltin)
        assertEquals("id-1", copy.id)
        assertEquals(PresetError.LIMIT_REACHED, h.repo.duplicate("c-1").err())
        assertEquals(PresetError.LIMIT_REACHED, h.repo.duplicate("b-long").err())
        assertEquals(PresetError.NOT_FOUND, h.repo.duplicate("missing").err())
        assertEquals(4, h.presets().size)

        // 超长内置模板名称：副本截断到 16 字以内
        val h2 = Harness(PersistedState(presets = listOf(builtin("b-long", "这是一个非常非常长的官方模板名称"))))
        val longCopy = h2.repo.duplicate("b-long").ok()
        assertTrue(longCopy.name.length <= 16)
        assertTrue(longCopy.name.endsWith(" 副本"))
    }

    @Test
    fun `delete removes custom preset and clears active reference and matching draft`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(builtin("b-1"), custom("c-1"), custom("c-2")),
                overlay = OverlayState(enabled = true, activePresetId = "c-1"),
                draft = PresetDraft(presetId = "c-1", name = "草稿"),
            ),
        )
        h.repo.delete("c-1").ok()
        val state = h.snapshot()
        assertEquals(listOf("b-1", "c-2"), state.presets.map { it.id })
        assertNull(state.overlay.activePresetId)
        assertNull(state.draft)
        // enabled 等其余字段不受影响
        assertTrue(state.overlay.enabled)

        // 删除其它预设时不动当前预设与草稿
        h.state.updateOverlay { it.copy(activePresetId = "b-1") }
        h.state.updateDraft { PresetDraft(presetId = "b-1", name = "草稿") }
        h.repo.delete("c-2").ok()
        assertEquals("b-1", h.snapshot().overlay.activePresetId)
        assertEquals("b-1", h.snapshot().draft?.presetId)
        assertEquals(PresetError.NOT_FOUND, h.repo.delete("c-2").err())
    }

    @Test
    fun `delete keeps active preset when it points elsewhere`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(builtin("b-1"), custom("c-1")),
                overlay = OverlayState(activePresetId = "b-1"),
                draft = PresetDraft(presetId = "b-1", name = "模板草稿"),
            ),
        )
        h.repo.delete("c-1").ok()
        val state = h.snapshot()
        assertEquals("b-1", state.overlay.activePresetId)
        assertEquals("b-1", state.draft?.presetId)
    }

    @Test
    fun `reorder accepts only a full permutation and rewrites sort order`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(
                    builtin("b-1", sortOrder = 0),
                    custom("c-1", sortOrder = 1),
                    custom("c-2", sortOrder = 2),
                ),
            ),
        )
        assertEquals(listOf("b-1", "c-1", "c-2"), h.presets().map { it.id })
        h.repo.reorder(listOf("c-2", "b-1", "c-1")).ok()
        assertEquals(listOf("c-2", "b-1", "c-1"), h.presets().map { it.id })
        assertEquals(listOf(0, 1, 2), h.presets().map { it.sortOrder })
        assertEquals(listOf("c-2", "b-1", "c-1"), h.snapshot().presets.map { it.id })

        assertEquals(PresetError.INVALID_ORDER, h.repo.reorder(listOf("c-2", "b-1")).err())
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorder(listOf("c-2", "b-1", "b-1")).err())
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorder(listOf("c-2", "b-1", "ghost")).err())
        assertEquals(listOf("c-2", "b-1", "c-1"), h.presets().map { it.id })
    }

    @Test
    fun `reorderCustom rewrites only custom presets and leaves builtin untouched`() = runBlocking {
        // 典型首装布局：自定义 sortOrder 0/1 + 官方模板 2/3 之后新加的自定义 4
        val h = Harness(
            PersistedState(
                presets = listOf(
                    custom("c-1", sortOrder = 0),
                    custom("c-2", sortOrder = 1),
                    builtin("b-1", sortOrder = 2),
                    builtin("b-2", sortOrder = 3),
                    custom("c-3", sortOrder = 4),
                ),
            ),
        )
        assertEquals(listOf("c-1", "c-2", "c-3"), h.presets().filter { !it.isBuiltin }.map { it.id })

        h.repo.reorderCustom(listOf("c-3", "c-1", "c-2")).ok()
        assertEquals(listOf("c-3", "c-1", "c-2"), h.presets().filter { !it.isBuiltin }.map { it.id })
        // 官方模板的 sortOrder 保持不变
        assertEquals(listOf(2, 3), h.presets().filter { it.isBuiltin }.map { it.sortOrder })
        assertEquals(listOf(0, 1, 2), h.presets().filter { !it.isBuiltin }.map { it.sortOrder })
        assertEquals(listOf("c-3", "c-1", "c-2"), h.snapshot().presets.filter { !it.isBuiltin }.sortedBy { it.sortOrder }.map { it.id })
    }

    @Test
    fun `reorderCustom rejects lists that are not an exact permutation of custom presets`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(
                    custom("c-1", sortOrder = 0),
                    custom("c-2", sortOrder = 1),
                    builtin("b-1", sortOrder = 2),
                ),
            ),
        )
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorderCustom(listOf("c-2")).err())
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorderCustom(listOf("c-2", "c-2")).err())
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorderCustom(listOf("c-2", "ghost")).err())
        // 官方模板不参与自定义排序：混入 builtin id 视为非法
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorderCustom(listOf("c-2", "b-1")).err())
        assertEquals(PresetError.INVALID_ORDER, h.repo.reorderCustom(listOf("c-2", "c-1", "b-1")).err())
        assertEquals(listOf("c-1", "c-2"), h.presets().filter { !it.isBuiltin }.map { it.id })
    }

    @Test
    fun `reorderCustom accepts empty list when there are no custom presets and single preset trivially`() = runBlocking {
        val none = Harness(PersistedState(presets = listOf(builtin("b-1"))))
        none.repo.reorderCustom(emptyList()).ok()
        assertEquals(PresetError.INVALID_ORDER, none.repo.reorderCustom(listOf("b-1")).err())

        val single = Harness(PersistedState(presets = listOf(custom("c-1"), builtin("b-1", sortOrder = 1))))
        single.repo.reorderCustom(listOf("c-1")).ok()
        assertEquals(listOf("c-1"), single.presets().filter { !it.isBuiltin }.map { it.id })
    }

    @Test
    fun `presets flow is sorted by sort order even if stored unsorted`() = runBlocking {
        val h = Harness(
            PersistedState(
                presets = listOf(
                    custom("c-b", sortOrder = 2),
                    builtin("b-a", sortOrder = 0),
                    custom("c-a", sortOrder = 1),
                ),
            ),
        )
        assertEquals(listOf("b-a", "c-a", "c-b"), h.presets().map { it.id })
    }

    @Test
    fun `set active accepts existing id or null and rejects unknown ids`() = runBlocking {
        val h = Harness(PersistedState(presets = listOf(builtin("b-1"), custom("c-1"))))
        h.repo.setActive("c-1").ok()
        assertEquals("c-1", h.snapshot().overlay.activePresetId)
        h.repo.setActive(null).ok()
        assertNull(h.snapshot().overlay.activePresetId)
        assertEquals(PresetError.NOT_FOUND, h.repo.setActive("ghost").err())
        assertNull(h.snapshot().overlay.activePresetId)
    }
}
