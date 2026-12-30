package com.sightcraft.core.data

import com.sightcraft.core.model.PresetDraft
import com.sightcraft.core.model.ReticleParams
import com.sightcraft.core.model.ReticleShape
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * 编辑器草稿仓库（M3-06，FR-03-05 草稿自动保存）。
 *
 * 草稿写入与预设同一个 DataStore 文件（`PersistedState.draft`），每次 [save] 原子落盘：
 * - 编辑器返回时保留未应用的修改；再次进入可提示恢复；
 * - 杀进程后重新启动仍可从磁盘读回（DataStore 已 fsync 的 JSON）。
 *
 * 「何时自动保存」（输入停顿防抖等）由编辑器 UI（M5-03）决定，本仓库只负责持久化语义。
 */
class DraftRepository(
    private val state: StateRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /** 当前草稿流；null = 无草稿。 */
    val draft: Flow<PresetDraft?> = state.state
        .map { it.draft }
        .distinctUntilChanged()

    /** 保存（覆盖）草稿并刷新 [PresetDraft.updatedAt]。 */
    suspend fun save(
        presetId: String?,
        name: String,
        shape: ReticleShape,
        params: ReticleParams,
    ): PresetDraft {
        val value = PresetDraft(
            presetId = presetId,
            name = name,
            shape = shape,
            params = params,
            updatedAt = clock(),
        )
        state.updateDraft { value }
        return value
    }

    /** 清除草稿（保存 / 应用 / 用户放弃修改后调用）。 */
    suspend fun clear() {
        state.clearDraft()
    }

    /**
     * 仅当草稿属于 [presetId] 时清除（M5-03 编辑器）：编辑某预设期间状态回到已保存值（重置 / 撤销）时调用，
     * 避免误删其它预设留下的草稿（草稿为单槽位）。原子读改写，不做任何事时不会触发 DataStore 写入。
     */
    suspend fun clearIfOwnedBy(presetId: String?) {
        state.updateDraft { draft -> if (draft != null && draft.presetId == presetId) null else draft }
    }
}
