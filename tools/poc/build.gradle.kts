plugins {
    id("sightcraft.android.application")
}

// M0-01 PoC 专用测试包：独立 applicationId，不进入 :app 正式包与正式 Manifest（权限红线不受影响）
android {
    namespace = "com.sightcraft.poc"

    defaultConfig {
        applicationId = "com.sightcraft.poc"
        versionCode = 1
        versionName = "0.1.0-poc"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
