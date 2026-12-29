plugins {
    id("sightcraft.android.library")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.sightcraft.core.data"
}

dependencies {
    // 领域模型随仓库一起暴露给上层（:app / :feature:* 无需重复声明 :core:model）
    api(project(":core:model"))

    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
