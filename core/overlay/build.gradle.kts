plugins {
    id("sightcraft.android.library")
}

android {
    namespace = "com.sightcraft.core.overlay"
}

dependencies {
    // 悬浮准星引擎（E1，M1-01 ~ M1-05）：CrosshairRenderer / 悬浮窗管理 / OverlayService / 更新管线
    api(project(":core:model"))

    // StateFlow（OverlayRuntime / OverlayController.status）
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
