package com.sightcraft.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 准星动态效果（V1 交付，Pro 权益；MVP 仅持久化默认值 NONE）。 */
@Serializable
enum class ReticleAnimation {
    @SerialName("none") NONE,
    @SerialName("breathing") BREATHING,
    @SerialName("rotating") ROTATING,
}
