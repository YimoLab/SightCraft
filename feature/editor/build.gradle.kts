plugins {
    id("sightcraft.android.feature")
}

android {
    namespace = "com.sightcraft.feature.editor"
}

dependencies {
    // 准星编辑页（P05，M5-03，W9）
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
