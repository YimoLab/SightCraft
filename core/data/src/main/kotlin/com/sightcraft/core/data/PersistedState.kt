package com.sightcraft.core.data

import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import com.sightcraft.core.model.PresetDraft
import kotlinx.serialization.Serializable

/**
 * 本地持久化根对象（DataStore JSON，PRD 8.3）。
 * 一个文件 `sightcraft_state.json` 原子写入；字段只增不改，读取时忽略未知字段（[SightCraftStateSerializer]）。
 *
 * @property schemaVersion 结构版本号，用于后续迁移（mvp = 1）
 * @property seedVersion 内置模板目录版本（M3-02）：0 = 尚未写入；[PresetSeeder] 写入后等于 `BuiltinTemplates.SEED_VERSION`
 * @property presets 全部预设（首装 3 套推荐 + 12 套官方模板 + 用户自定义）
 * @property overlay 悬浮层状态
 * @property settings 应用设置
 * @property draft 编辑器草稿（FR-03-05 草稿自动保存；null 表示无草稿）
 */
@Serializable
data class PersistedState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val seedVersion: Int = 0,
    val presets: List<Preset> = emptyList(),
    val overlay: OverlayState = OverlayState(),
    val settings: AppSettings = AppSettings(),
    val draft: PresetDraft? = null,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}
