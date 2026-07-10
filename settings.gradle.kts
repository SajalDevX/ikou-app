rootProject.name = "Ikou"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        maven { url = uri("https://maven.pkg.jetbrains.space/public/p/compose/dev") } // Compose Multiplatform
        maven { url = uri("https://dl.bintray.com/kotlin/kotlin-eap") } // Kotlin EAP (sometimes needed)
        maven { url = uri("https://repo1.maven.org/maven2") } // Explicit Maven Central mirror
    }
}

include(":androidApp")
include(":shared")