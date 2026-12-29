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
