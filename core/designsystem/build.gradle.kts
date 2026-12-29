plugins {
    id("sightcraft.android.library")
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.sightcraft.core.designsystem"

    buildFeatures {
        compose = true
    }
}

dependencies {
    // 设计系统（M0-03，W2）：tokens.css → Compose Theme / 组件 / 图标
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
