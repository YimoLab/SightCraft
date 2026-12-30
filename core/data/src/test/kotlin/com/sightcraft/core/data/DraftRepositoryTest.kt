package com.sightcraft.core.data

import androidx.datastore.core.DataStore
import com.sightcraft.core.model.PresetDraft
import com.sightcraft.core.model.ReticleAnimation
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * M3-06 草稿自动保存验收（FR-03-05）：保存 / 覆盖 / 清除，与预设共用一个持久化文件，
 * 以及「杀进程后仍可恢复」——真实 DataStore 写入一次 → 关闭 → 新实例重新打开读回草稿。
 */
class DraftRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val timeoutMs = 10_000L

    private class FakeDataStore<T>(initial: T) : DataStore<T> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<T> = state
        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    @Test
    fun `save writes draft with timestamp and overwrite replaces it`() = runBlocking {
        val store = StateRepository(FakeDataStore(PersistedState()), MutableStateFlow(null))
        var now = 100L
        val drafts = DraftRepository(store, clock = { now })

        assertNull(drafts.draft.first())
        val saved = drafts.save(
            presetId = "p-1",
            name = "红点圈",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(size = 26, color = "#00E5FF", rotation = 30, animation = ReticleAnimation.NONE),
        )
        assertEquals(PresetDraft(
            presetId = "p-1",
            name = "红点圈",
            shape = ReticleShape.DOT_RING,
            params = ReticleParams(size = 26, color = "#00E5FF", rotation = 30, animation = ReticleAnimation.NONE),
            updatedAt = 100L,
        ), saved)
        assertEquals(saved, drafts.draft.first())

        now = 250L
        val second = drafts.save(presetId = null, name = "新预设", shape = ReticleShape.TEE, params = ReticleParams(size = 18))
        assertNull(second.presetId)
        assertEquals("新预设", second.name)
        assertEquals(250L, second.updatedAt)
        assertEquals(second, drafts.draft.first())
    }

    @Test
    fun `clear removes the draft`() = runBlocking {
        val store = StateRepository(FakeDataStore(PersistedState()), MutableStateFlow(null))
        val drafts = DraftRepository(store, clock = { 1L })
        drafts.save("p-1", "草稿", ReticleShape.CROSS, ReticleParams())
        drafts.clear()
        assertNull(drafts.draft.first())
        assertNull(store.state.first().draft)
    }

    @Test
    fun `clearIfOwnedBy only clears the draft of the given preset`() = runBlocking {
        val store = StateRepository(FakeDataStore(PersistedState()), MutableStateFlow(null))
        val drafts = DraftRepository(store, clock = { 5L })
        drafts.save("p-1", "甲的草稿", ReticleShape.DOT, ReticleParams(size = 20))

        // 草稿属于别的预设：不清除
        drafts.clearIfOwnedBy("p-2")
        assertEquals("p-1", drafts.draft.first()?.presetId)

        // 草稿属于当前预设：清除
        drafts.clearIfOwnedBy("p-1")
        assertNull(drafts.draft.first())

        // 无草稿时调用无副作用
        drafts.clearIfOwnedBy(null)
        assertNull(drafts.draft.first())

        // presetId 为 null 的草稿只被 null 清除
        drafts.save(null, "新建草稿", ReticleShape.TEE, ReticleParams())
        drafts.clearIfOwnedBy("p-1")
        assertEquals("新建草稿", drafts.draft.first()?.name)
        drafts.clearIfOwnedBy(null)
        assertNull(drafts.draft.first())
    }

    @Test
    fun `draft and preset edits compose without clobbering each other`() = runBlocking {
        val store = StateRepository(FakeDataStore(PersistedState()), MutableStateFlow(null))
        val drafts = DraftRepository(store, clock = { 10L })
        val presets = PresetRepository(store, clock = { 20L }, newId = { "id-1" })

        drafts.save("p-1", "草稿", ReticleShape.CORNER, ReticleParams(size = 40))
        val created = presets.create("正式预设", ReticleShape.DOT, ReticleParams()) as PresetResult.Success
        assertEquals("id-1", created.value.id)
        val state = store.state.first()
        assertEquals("草稿", state.draft?.name)
        assertEquals(1, state.presets.size)
        assertEquals("正式预设", state.presets.first().name)
    }

    @Test
    fun `draft survives closing and reopening the state file`() = runBlocking {
        val file = File(tmp.root, "sightcraft_state.json")
        val job1 = SupervisorJob()
        val scope1 = CoroutineScope(job1 + Dispatchers.IO)
        val store1 = StateRepository.create(produceFile = { file }, scope = scope1)
        try {
            withTimeout(timeoutMs) { store1.state.first() }
            // 首次写入：目标文件尚不存在，Windows 下 renameTo 也可成功
            DraftRepository(store1, clock = { 1_700_000_000_000L }).save(
                presetId = "p-9",
                name = "未保存修改",
                shape = ReticleShape.CROSS_RING,
                params = ReticleParams(color = "#32D74B", size = 52, thickness = 5, gap = 20),
            )
        } finally {
            job1.cancelAndJoin()
        }

        val job2 = SupervisorJob()
        val scope2 = CoroutineScope(job2 + Dispatchers.IO)
        val store2 = StateRepository.create(produceFile = { file }, scope = scope2)
        try {
            val restored = withTimeout(timeoutMs) { DraftRepository(store2).draft.first() }
            assertEquals("p-9", restored?.presetId)
            assertEquals("未保存修改", restored?.name)
            assertEquals(ReticleShape.CROSS_RING, restored?.shape)
            assertEquals("#32D74B", restored?.params?.color)
            assertEquals(52, restored?.params?.size)
            assertEquals(1_700_000_000_000L, restored?.updatedAt)
        } finally {
            job2.cancelAndJoin()
        }
    }
}
