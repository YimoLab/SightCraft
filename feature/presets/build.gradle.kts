plugins {
    id("sightcraft.android.feature")
}

android {
    namespace = "com.sightcraft.feature.presets"
}

dependencies {
    // 准星库 / 官方模板（P04，M5-02，W8）
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
