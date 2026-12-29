package com.sightcraft.core.data

import androidx.datastore.core.DataStore
import com.sightcraft.core.model.BuiltinTemplates
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3-02 首装写入验收（FR-03-01）：3 套推荐（我的预设，可编辑，占免费名额）+ 12 套官方模板（只读，不占名额），
 * 幂等（只写一次）、不覆盖已有自定义预设与当前选择；与 M3-01 仓库规则衔接（3 套上限 / 内置只读）。
 */
class PresetSeederTest {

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
        val store = StateRepository(FakeDataStore(initial), MutableStateFlow(null))
        var now = 1_000L
        val seeder = PresetSeeder(store, clock = { now })
        private var seq = 0
        val repo = PresetRepository(store, clock = { now }, newId = { "custom-${++seq}" })

        suspend fun snapshot(): PersistedState = store.state.first()
        suspend fun presets(): List<Preset> = repo.presets.first()
    }

    @Test
    fun `fresh install seeds three recommendations and twelve official templates`() = runBlocking {
        val h = Harness()
        assertTrue(h.seeder.seedIfNeeded())
        val state = h.snapshot()
        assertEquals(BuiltinTemplates.SEED_VERSION, state.seedVersion)
        assertEquals(15, state.presets.size)
        val mine = state.presets.filter { !it.isBuiltin }
        val official = state.presets.filter { it.isBuiltin }
        assertEquals(listOf("recommend-dot-ring", "recommend-cross", "recommend-ring"), mine.map { it.id })
        assertEquals(listOf("红点圈", "竞技十字", "高对比圆环"), mine.map { it.name })
        assertEquals(12, official.size)
        assertTrue(official.all { it.id.startsWith("builtin-") })
        assertEquals(1_000L, mine.first().createdAt)
        // 推荐在前、官方在后
        assertEquals(mine.map { it.id } + official.map { it.id }, state.presets.sortedBy { it.sortOrder }.map { it.id })
        // 默认当前预设 = 红点圈
        assertEquals("recommend-dot-ring", state.overlay.activePresetId)
        // 首装参数与 PRD 15.1 一致
        val redDot = mine.first()
        assertEquals(ReticleShape.DOT_RING, redDot.shape)
        assertEquals(18, redDot.params.size)
        assertEquals("#FF3B30", redDot.params.color)
    }

    @Test
    fun `seeding is idempotent and never re-adds after first run`() = runBlocking {
        val h = Harness()
        assertTrue(h.seeder.seedIfNeeded())
        val first = h.snapshot()
        h.now = 9_000L
        assertFalse(h.seeder.seedIfNeeded())
        assertEquals(first, h.snapshot())

        // 用户删除推荐预设后不会在下次启动被写回
        val deleted = h.repo.delete("recommend-ring")
        assertTrue(deleted is PresetResult.Success)
        assertFalse(h.seeder.seedIfNeeded())
        assertEquals(14, h.snapshot().presets.size)
        assertTrue(h.snapshot().presets.none { it.id == "recommend-ring" })
    }

    @Test
    fun `seeding preserves existing custom presets and active selection`() = runBlocking {
        val existing = Preset(
            id = "custom-old",
            name = "我的红点",
            shape = ReticleShape.DOT,
            params = ReticleParams(size = 30),
            isBuiltin = false,
            createdAt = 500L,
            updatedAt = 500L,
            sortOrder = 7,
        )
        val initial = PersistedState(
            presets = listOf(existing),
            overlay = OverlayState(activePresetId = "custom-old"),
        )
        val h = Harness(initial)
        assertTrue(h.seeder.seedIfNeeded())
        val state = h.snapshot()
        assertEquals("custom-old", state.overlay.activePresetId)
        assertEquals(16, state.presets.size)
        assertEquals(existing, state.presets.first { it.id == "custom-old" })
        assertEquals(7, state.presets.first { it.id == "custom-old" }.sortOrder)
        // 新增条目的 sortOrder 接在已有最大序号之后，不冲突
        val orders = state.presets.map { it.sortOrder }
        assertEquals(orders.size, orders.toSet().size)
        assertTrue(orders.filter { it != 7 }.all { it > 7 })
    }

    @Test
    fun `existing ids are not duplicated`() = runBlocking {
        val already = Preset(
            id = "recommend-dot-ring",
            name = "我改过的红点",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(size = 26),
            isBuiltin = false,
            sortOrder = 0,
        )
        val h = Harness(PersistedState(presets = listOf(already)))
        assertTrue(h.seeder.seedIfNeeded())
        val state = h.snapshot()
        assertEquals(15, state.presets.size)
        assertEquals(1, state.presets.count { it.id == "recommend-dot-ring" })
        assertEquals("我改过的红点", state.presets.first { it.id == "recommend-dot-ring" }.name)
        assertEquals("recommend-dot-ring", state.overlay.activePresetId)
    }

    @Test
    fun `seeded free recommendations fill the three preset quota while official templates stay free`() = runBlocking {
        val h = Harness()
        h.seeder.seedIfNeeded()
        // 推荐 3 套占满免费自定义名额 → 新建第 4 套被拒
        val fourth = h.repo.create("新的", ReticleShape.DOT, ReticleParams())
        assertTrue(fourth is PresetResult.Failure)
        assertEquals(PresetError.LIMIT_REACHED, (fourth as PresetResult.Failure).error)
        // 官方模板只读
        val editBuiltin = h.repo.update("builtin-cross", "改名", ReticleShape.CROSS, ReticleParams())
        assertEquals(PresetError.BUILTIN_IMMUTABLE, (editBuiltin as PresetResult.Failure).error)
        // 删除一套推荐后可新建
        assertTrue(h.repo.delete("recommend-ring") is PresetResult.Success)
        assertTrue(h.repo.create("新的", ReticleShape.DOT, ReticleParams()) is PresetResult.Success)
        // 官方模板可以复制为自定义（此时又满 3 套上限 → 拒绝），先删一套再复制成功
        assertTrue(h.repo.delete("recommend-cross") is PresetResult.Success)
        val copy = h.repo.duplicate("builtin-violet-ring")
        assertNotNull((copy as PresetResult.Success).value)
        assertFalse(copy.value.isBuiltin)
    }
}
