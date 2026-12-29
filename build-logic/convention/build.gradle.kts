import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.sightcraft.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // 约定插件只编译期引用 AGP / KGP，运行时由根构建的 plugins 块提供
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "sightcraft.android.application"
            implementationClass = "com.sightcraft.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "sightcraft.android.library"
            implementationClass = "com.sightcraft.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidFeature") {
            id = "sightcraft.android.feature"
            implementationClass = "com.sightcraft.buildlogic.AndroidFeatureConventionPlugin"
        }
        register("jvmLibrary") {
            id = "sightcraft.jvm.library"
            implementationClass = "com.sightcraft.buildlogic.JvmLibraryConventionPlugin"
        }
    }
}
