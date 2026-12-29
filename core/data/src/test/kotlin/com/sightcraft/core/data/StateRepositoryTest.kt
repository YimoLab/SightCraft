package com.sightcraft.core.data

import androidx.datastore.core.DataStore
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import com.sightcraft.core.model.ThemeMode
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * M0-04 验收：默认值、读写持久化、损坏文件回退默认并提示（PRD 6.5）。
 *
 * 已知环境限制（仅 Windows 本机 JVM 单测）：DataStore 的 Android 产物在单测里 SDK_INT = 0，
 * 原子移动退化为 `File.renameTo`，而 Windows 上 renameTo 不能覆盖已存在文件——同一 DataStore
 * 文件在同一实例上连续写第二次会抛 IOException。真机（API 26+ 走 Os.rename）与 Linux CI 不受影响。
 * 因此：
 * - 真实 DataStore 用例每个实例最多写一次（首次写时目标文件尚不存在）；
 * - 同一实例连续多次写的用例用内存替身 [FakeDataStore]，并在非 Windows 环境用真实 DataStore 再验一遍。
 */
class StateRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val timeoutMs = 10_000L

    private class Harness(val file: File) {
        val job = SupervisorJob()
        val scope = CoroutineScope(job + Dispatchers.IO)
        val repo = StateRepository.create(produceFile = { file }, scope = scope)

        suspend fun close() {
            job.cancelAndJoin()
        }
    }

    /** 内存替身：只实现 StateRepository 用到的 data / updateData 语义。 */
    private class FakeDataStore<T>(initial: T) : DataStore<T> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<T> = state
        override suspend fun updateData(transform: suspend (t: T) -> T): T {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private fun isWindows(): Boolean =
        System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)

    @Test
    fun `missing file emits defaults and no notice`() = runBlocking {
        val h = Harness(File(tmp.root, "state.json"))
        try {
            val state = withTimeout(timeoutMs) { h.repo.state.first() }
            assertEquals(PersistedState(), state)
            assertNull(h.repo.storageNotice.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun `an update is persisted and visible to a new instance`() = runBlocking {
        val file = File(tmp.root, "state.json")

        val first = Harness(file)
        try {
            withTimeout(timeoutMs) { first.repo.state.first() }
            first.repo.update { current ->
                current.copy(
                    presets = listOf(
                        Preset(
                            id = "p-1",
                            name = "红点圈",
                            shape = ReticleShape.DOT_RING,
                            params = ReticleParams(size = 18),
                            isBuiltin = false,
                        ),
                    ),
                    overlay = OverlayState(
                        enabled = true,
                        activePresetId = "p-1",
                        offsetXRatio = 0.125f,
                        offsetYRatio = -0.5f,
                    ),
                    settings = current.settings.copy(hapticsEnabled = false),
                )
            }
        } finally {
            first.close()
        }

        val second = Harness(file)
        try {
            val state = withTimeout(timeoutMs) { second.repo.state.first() }
            assertTrue(state.overlay.enabled)
            assertEquals("p-1", state.overlay.activePresetId)
            assertEquals(0.125f, state.overlay.offsetXRatio, 0f)
            assertEquals(-0.5f, state.overlay.offsetYRatio, 0f)
            assertFalse(state.settings.hapticsEnabled)
            assertEquals(1, state.presets.size)
            assertEquals("红点圈", state.presets[0].name)
            assertEquals(ReticleShape.DOT_RING, state.presets[0].shape)
            assertEquals(18, state.presets[0].params.size)
        } finally {
            second.close()
        }
    }

    @Test
    fun `state flow reflects an update after first read`() = runBlocking {
        val h = Harness(File(tmp.root, "state.json"))
        try {
            withTimeout(timeoutMs) { h.repo.state.first() }
            h.repo.updateOverlay { it.copy(ballVisible = false) }
            val updated = withTimeout(timeoutMs) { h.repo.state.first { !it.overlay.ballVisible } }
            assertFalse(updated.overlay.ballVisible)
        } finally {
            h.close()
        }
    }

    @Test
    fun `corrupt file falls back to defaults and raises a notice`() = runBlocking {
        val file = File(tmp.root, "state.json")
        file.writeText("{\"presets\": [ not-json")

        val h = Harness(file)
        try {
            val state = withTimeout(timeoutMs) { h.repo.state.first() }
            assertEquals(PersistedState(), state)

            val notice = h.repo.storageNotice.value
            assertTrue("应有 FallbackToDefaults 提示，实际：$notice", notice is StorageNotice.FallbackToDefaults)

            // 再次读取不再失败：损坏文件已被默认数据替换
            val again = withTimeout(timeoutMs) { h.repo.state.first() }
            assertEquals(PersistedState(), again)
            assertTrue(file.length() > 0)

            h.repo.acknowledgeStorageNotice()
            assertNull(h.repo.storageNotice.value)
        } finally {
            h.close()
        }
    }

    @Test
    fun `empty file is treated as corrupt and recovered with defaults`() = runBlocking {
        val file = File(tmp.root, "state.json")
        file.writeText("")

        val h = Harness(file)
        try {
            val state = withTimeout(timeoutMs) { h.repo.state.first() }
            assertEquals(PersistedState(), state)
            assertTrue(h.repo.storageNotice.value is StorageNotice.FallbackToDefaults)
        } finally {
            h.close()
        }
    }

    @Test
    fun `update helpers compose on a single store instance`() = runBlocking {
        val repo = StateRepository(FakeDataStore(PersistedState()), MutableStateFlow(null))

        repo.updateOverlay { it.copy(enabled = true, activePresetId = "p-1", ballVisible = false) }
        repo.updateSettings { it.copy(hapticsEnabled = false, themeMode = ThemeMode.LIGHT) }
        repo.update { it.copy(presets = listOf(Preset(id = "p-1", name = "红点圈"))) }

        val state = repo.state.first()
        assertTrue(state.overlay.enabled)
        assertEquals("p-1", state.overlay.activePresetId)
        assertFalse(state.overlay.ballVisible)
        assertFalse(state.settings.hapticsEnabled)
        assertEquals(ThemeMode.LIGHT, state.settings.themeMode)
        assertEquals(listOf(Preset(id = "p-1", name = "红点圈")), state.presets)
    }

    @Test
    fun `multiple sequential updates persist with a real DataStore`() = runBlocking {
        assumeFalse("Windows JVM 单测下 DataStore FileStorage 的 renameTo 无法覆盖已有文件，见类注释", isWindows())

        val file = File(tmp.root, "state.json")

        val first = Harness(file)
        try {
            withTimeout(timeoutMs) { first.repo.state.first() }
            first.repo.updateOverlay { it.copy(enabled = true, activePresetId = "p-1") }
            first.repo.updateSettings { it.copy(hapticsEnabled = false) }
            first.repo.update {
                it.copy(presets = listOf(Preset(id = "p-1", name = "红点圈", shape = ReticleShape.DOT_RING, params = ReticleParams(size = 18))))
            }
        } finally {
            first.close()
        }

        val second = Harness(file)
        try {
            val state = withTimeout(timeoutMs) { second.repo.state.first() }
            assertTrue(state.overlay.enabled)
            assertEquals("p-1", state.overlay.activePresetId)
            assertFalse(state.settings.hapticsEnabled)
            assertEquals(1, state.presets.size)
            assertEquals(18, state.presets[0].params.size)
        } finally {
            second.close()
        }
    }
}
