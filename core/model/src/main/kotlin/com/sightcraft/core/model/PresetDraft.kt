package com.sightcraft.core.model

import kotlinx.serialization.Serializable

/**
 * 编辑器草稿（PRD 5.3 FR-03-05 草稿自动保存）。
 *
 * 编辑器里尚未「保存 / 应用」的修改写入草稿并落盘：返回保留、再次进入提示恢复、杀进程后仍可恢复。
 *
 * @property presetId 草稿对应的预设 id；新建尚未保存时为 null
 * @property name 草稿名称
 * @property shape 草稿形状
 * @property params 草稿参数
 * @property updatedAt 最近一次自动保存时间，epoch millis
 */
@Serializable
data class PresetDraft(
    val presetId: String? = null,
    val name: String = "",
    val shape: ReticleShape = ReticleShape.DOT,
    val params: ReticleParams = ReticleParams(),
    val updatedAt: Long = 0L,
)
