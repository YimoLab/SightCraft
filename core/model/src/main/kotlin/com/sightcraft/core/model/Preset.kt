package com.sightcraft.core.model

import kotlinx.serialization.Serializable

/**
 * 准星预设（PRD 8.3）。
 *
 * @property id 稳定唯一标识（UUID 字符串；内置模板为固定 id）
 * @property name 显示名称，≤ 16 字（[ReticleLimits.NAME_MAX_LENGTH]）
 * @property shape 形状
 * @property params 可调参数
 * @property isBuiltin 是否为官方内置模板（不计入免费 3 套上限）
 * @property createdAt 创建时间，epoch millis
 * @property updatedAt 最近修改时间，epoch millis
 * @property sortOrder 排序序号，越小越靠前
 */
@Serializable
data class Preset(
    val id: String,
    val name: String,
    val shape: ReticleShape = ReticleShape.DOT,
    val params: ReticleParams = ReticleParams(),
    val isBuiltin: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sortOrder: Int = 0,
)
