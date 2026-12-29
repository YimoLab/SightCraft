package com.sightcraft.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/** Android 库模块约定：统一 compileSdk / minSdk / JDK 17；namespace 由各模块自行声明。 */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("org.jetbrains.kotlin.android")

            extensions.configure<LibraryExtension> {
                compileSdk = AndroidConfig.COMPILE_SDK
                buildToolsVersion = AndroidConfig.BUILD_TOOLS_VERSION

                defaultConfig {
                    minSdk = AndroidConfig.MIN_SDK
                }

                compileOptions {
                    sourceCompatibility = AndroidConfig.JAVA_VERSION
                    targetCompatibility = AndroidConfig.JAVA_VERSION
                }

                buildFeatures {
                    buildConfig = false
                }

                testOptions {
                    unitTests.isReturnDefaultValues = true
                }

                lint {
                    abortOnError = true
                }
            }

            extensions.configure<KotlinAndroidProjectExtension> {
                compilerOptions {
                    jvmTarget.set(JvmTarget.JVM_17)
                }
            }
        }
    }
}
