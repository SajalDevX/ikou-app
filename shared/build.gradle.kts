import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    // alias(libs.plugins.sqldelight) // Temporarily disabled - add in Phase 4
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
            freeCompilerArgs += listOf("-Xbinary=bundleId=com.ikou.ai.shared")
        }
    }

    android {
       namespace = "com.ikou.ai.shared"
       compileSdk = libs.versions.android.compileSdk.get().toInt()
       minSdk = libs.versions.android.minSdk.get().toInt()

       compilerOptions {
           jvmTarget = JvmTarget.JVM_11
       }
       androidResources {
           enable = true
       }
       withHostTest {
           isIncludeAndroidResources = true
       }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                // Compose
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
                implementation(libs.compose.ui)
                implementation(libs.compose.components.resources)
                implementation(libs.compose.uiToolingPreview)

                // Lifecycle
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)

                // Core KMP
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlin.result)

                // DI
                implementation(libs.koin.core)
                implementation(libs.koin.compose)
                implementation(libs.koin.compose.viewmodel)
                // Network
                implementation(libs.ktor.client.core)
                implementation(libs.ktor.client.content.negotiation)
                implementation(libs.ktor.client.serialization)
                implementation(libs.ktor.client.auth)
                implementation(libs.ktor.client.logging)
                implementation(libs.ktor.client.websockets)
                implementation(libs.ktor.serialization.kotlinx.json)

                // Settings
                implementation(libs.multisettings)
                implementation(libs.multisettings.no.arg)

                // Database
                // implementation(libs.sqldelight.runtime) // Temporarily disabled - add in Phase 4

                // Navigation
                implementation(libs.voyager)

                // Test utilities (for test factories in commonMain)
                implementation(libs.kotlin.test)
            }
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)

            // Platform-specific implementations
            implementation(libs.ktor.client.android)
            implementation(libs.androidx.security.crypto)
            // implementation(libs.sqldelight.android) // Temporarily disabled - add in Phase 4
            implementation(libs.koin.android) // koin-android for Context
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.ios)
            // implementation(libs.sqldelight.ios) // Temporarily disabled - add in Phase 4
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}
