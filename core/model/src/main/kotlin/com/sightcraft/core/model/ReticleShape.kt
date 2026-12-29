package com.sightcraft.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 准星形状（PRD 5.1.1，共 7 种）。
 * 序列化名与准星码 CrossCode 的 `s` 字段口径一致（如 `dot_ring`）。
 */
@Serializable
enum class ReticleShape(val wireName: String) {
    @SerialName("dot") DOT("dot"),
    @SerialName("cross") CROSS("cross"),
    @SerialName("ring") RING("ring"),
    @SerialName("tee") TEE("tee"),
    @SerialName("dot_ring") DOT_RING("dot_ring"),
    @SerialName("cross_ring") CROSS_RING("cross_ring"),
    @SerialName("corner") CORNER("corner");

    companion object {
        fun fromWireName(value: String): ReticleShape? = entries.firstOrNull { it.wireName == value }
    }
}

/** 形状中文名（PRD 5.1.1 参数表口径），用于准星码卡片、分享卡片与参数摘要。 */
val ReticleShape.label: String
    get() = when (this) {
        ReticleShape.DOT -> "点"
        ReticleShape.CROSS -> "十字"
        ReticleShape.RING -> "圆环"
        ReticleShape.TEE -> "T 形"
        ReticleShape.DOT_RING -> "点 + 环"
        ReticleShape.CROSS_RING -> "十字 + 环"
        ReticleShape.CORNER -> "四角点"
    }
