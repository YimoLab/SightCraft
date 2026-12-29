package com.sightcraft.core.data

import com.sightcraft.core.model.AppSettings
import com.sightcraft.core.model.OverlayState
import com.sightcraft.core.model.Preset
import kotlinx.serialization.Serializable

/**
 * 本地持久化根对象（DataStore JSON，PRD 8.3）。
 * 一个文件 `sightcraft_state.json` 原子写入；字段只增不改，读取时忽略未知字段（[SightCraftStateSerializer]）。
 *
 * @property schemaVersion 结构版本号，用于后续迁移（mvp = 1）
 * @property presets 全部预设（内置模板 + 用户预设）；首装 3 套推荐与 12 套官方模板数据在 M3-02 写入
 * @property overlay 悬浮层状态
 * @property settings 应用设置
 */
@Serializable
data class PersistedState(
    val schemaVersion: Int = SCHEMA_VERSION,
    val presets: List<Preset> = emptyList(),
    val overlay: OverlayState = OverlayState(),
    val settings: AppSettings = AppSettings(),
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}
