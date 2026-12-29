package com.sightcraft.buildlogic

import org.gradle.api.JavaVersion

/** 全工程统一的 Android 工具链口径（PRD 8.1：minSdk 26 / Android 8.0）。 */
internal object AndroidConfig {
    const val COMPILE_SDK = 36
    const val TARGET_SDK = 36
    const val MIN_SDK = 26
    const val BUILD_TOOLS_VERSION = "36.0.0"
    val JAVA_VERSION: JavaVersion = JavaVersion.VERSION_17
}
