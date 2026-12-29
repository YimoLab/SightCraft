package com.sightcraft.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** 外观模式（tokens.css 深色为默认，浅色主题预留）。 */
@Serializable
enum class ThemeMode {
    @SerialName("system") SYSTEM,
    @SerialName("light") LIGHT,
    @SerialName("dark") DARK,
}
