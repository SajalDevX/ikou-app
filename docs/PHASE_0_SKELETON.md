# Phase 0 — Skeleton & Tooling

> **Goal:** Establish project structure, build config, dependency management, and DI bootstrap so every later phase starts from a solid foundation.

---

## 0.1 Gradle & Dependency Management

### Files to Create / Modify

| File | Purpose |
|------|---------|
| `gradle/libs.versions.toml` | Centralized version catalog (Kotlin, Compose, Ktor, Koin, SQLDelight, etc.) |
| `build.gradle.kts` (root) | Plugin management, repositories |
| `settings.gradle.kts` | Project includes, plugin aliases |
| `shared/build.gradle.kts` | KMP config, source-sets, Koin, KSP, Compose, SQLDelight |

### Key Configurations

```toml
# libs.versions.toml (selected entries)
[versions]
kotlin = "2.1.0"
compose = "1.7.0"
koin = "4.0.0"
ktor = "3.0.0"
serialization = "1.7.0"
sqldelight = "2.1.0"
voyager = "0.6.0"
multisettings = "0.9.0"
coroutines = "1.8.1"
result = "5.0.1"
detekt = "1.23.0"
mockk = "1.13.13"
turbine = "1.0.0"

[libraries]
# Core
kotlin-stdlib = { module = "org.jetbrains.kotlin:kotlin-stdlib", version.ref = "kotlin" }
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
kotlin-result = { module = "com.michaelbull.kotlin-result:kotlin-result", version.ref = "result" }

# KMP
koin-core = { module = "io.insert-koin:koin-core", version.ref = "koin" }
koin-compose = { module = "io.insert-koin:koin-compose", version.ref = "koin" }
koin-test = { module = "io.insert-koin:koin-test", version.ref = "koin" }

# Network
ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-android = { module = "io.ktor:ktor-client-android", version.ref = "ktor" }
ktor-client-ios = { module = "io.ktor:ktor-client-darwin", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-client-serialization = { module = "io.ktor:ktor-client-serialization-kotlinx", version.ref = "ktor" }
ktor-client-auth = { module = "io.ktor:ktor-client-auth", version.ref = "ktor" }
ktor-client-logging = { module = "io.ktor:ktor-client-logging", version.ref = "ktor" }
ktor-client-websockets = { module = "io.ktor:ktor-client-websockets", version.ref = "ktor" }

# Compose
compose-runtime = { module = "androidx.compose.runtime:runtime", version.ref = "compose" }
compose-foundation = { module = "androidx.compose.foundation:foundation", version.ref = "compose" }
compose-material3 = { module = "androidx.compose.material3:material3", version.ref = "compose" }
compose-ui = { module = "androidx.compose.ui:ui", version.ref = "compose" }
compose-compiler = { module = "org.jetbrains.kotlin:kotlin-compose-compiler-plugin", version.ref = "kotlin" }
compose-resources = { module = "org.jetbrains.compose.resources:resources", version.ref = "compose" }
compose-tooling = { module = "androidx.compose.ui:ui-tooling", version.ref = "compose" }
compose-tooling-preview = { module = "androidx.compose.ui:ui-tooling-preview", version.ref = "compose" }

# Navigation
voyager = { module = "com.adamk33n3r:voyager", version.ref = "voyager" }

# Settings / Storage
multisettings = { module = "com.russhwolf:multiplatform-settings", version.ref = "multisettings" }

# Database
sqldelight-runtime = { module = "com.squareup.sqldelight:runtime", version.ref = "sqldelight" }
sqldelight-android = { module = "com.squareup.sqldelight:android-driver", version.ref = "sqldelight" }
sqldelight-ios = { module = "com.squareup.sqldelight:native-driver", version.ref = "sqldelight" }
sqldelight-gradle = { module = "com.squareup.sqldelight:gradle-plugin", version.ref = "sqldelight" }

# Test
kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
kotlin-test-junit = { module = "org.jetbrains.kotlin:kotlin-test-junit", version.ref = "kotlin" }
mockk = { module = "io.mockk:mockk", version.ref = "mockk" }
mockk-common = { module = "io.mockk:mockk-common", version.ref = "mockk" }
turbine = { module = "app.cash.turbine:turbine", version.ref = "turbine" }
```

---

## 0.2 Folder Structure Creation

```bash
# Run from project root
mkdir -p shared/src/commonMain/kotlin/com/ikou/{di,core,domain,data,presentation,feature}
mkdir -p shared/src/commonMain/kotlin/com/ikou/core/{network,storage,database,error,coroutines,ui,analytics}
mkdir -p shared/src/commonMain/kotlin/com/ikou/domain/{model,repository,usecase}
mkdir -p shared/src/commonMain/kotlin/com/ikou/presentation/{auth,home,navigation}
mkdir -p shared/src/commonTest/kotlin/com/ikou/{domain,presentation,data}
mkdir -p shared/src/androidMain/kotlin/com/ikou
mkdir -p shared/src/iosMain/kotlin/com/ikou
```

---

## 0.3 Koin Bootstrap (`shared/src/commonMain/kotlin/com/ikou/di/AppModule.kt`)

```kotlin
package com.ikou.di

import com.ikou.core.coroutines.DispatcherProvider
import com.ikou.core.coroutines.DefaultDispatcherProvider
import com.ikou.core.error.DomainError
import com.ikou.core.network.HttpClientFactory
import com.ikou.core.storage.SecureStorage
import io.koin.core.module.Module
import io.koin.core.qualifier.named

val appModule = module {
    // Core infrastructure
    single<DispatcherProvider> { DefaultDispatcherProvider() }
    single<HttpClientFactory> { HttpClientFactory() }
    single<SecureStorage> { SecureStorage() } // expect/actual resolved at runtime
}
```

---

## 0.4 App Entry Point (`shared/src/commonMain/kotlin/com/ikou/App.kt`)

```kotlin
package com.ikou

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import io.koin.core.context.startKoin
import io.koin.compose.KoinAndroidContext
import io.koin.core.module.loadKoinModules

@Composable
fun App() {
    val ctx = KoinAndroidContext()
    startKoin {
        modules(
            listOf(appModule, repositoryModule, useCaseModule, viewModelModule, platformModule)
        )
        androidContext(ctx)
    }
    MaterialTheme {
        // NavHost goes here (Phase 2)
    }
}
```

---

## 0.5 Platform Expect/Actual Pattern

| Expect (`commonMain`) | Android (`androidMain`) | iOS (`iosMain`) |
|----------------------|------------------------|-----------------|
| `SecureStorage` | `EncryptedSharedPreferences` | `Keychain` |
| `DispatcherProvider` | `DefaultDispatcherProvider` | `DefaultDispatcherProvider` (same) |
| `HttpClientEngine` | `AndroidEngine` | `DarwinEngine` |
| `Analytics` | `FirebaseAnalytics` | `FirebaseAnalytics` |

```kotlin
// commonMain/core/storage/SecureStorage.kt
expect class SecureStorage {
    suspend fun put(key: String, value: String)
    suspend fun get(key: String): String?
    suspend fun delete(key: String)
}
```

---

## 0.6 Tooling & Quality Gates

| Tool | Config Location | CI Step |
|------|----------------|---------|
| **detekt** | `shared/detekt.yml` | `./gradlew detekt` |
| **ktlint** | `.editorconfig` + ktlint gradle plugin | `./gradlew ktlintCheck` |
| **KSP** | Applied in `shared/build.gradle.kts` | For SQLDelight, Voyager, Koin |
| **Gradle Version Catalog** | `gradle/libs.versions.toml` | Single source of truth |

---

## 0.7 Verification Checklist

- [ ] `./gradlew :shared:compileKotlinJvm` succeeds
- [ ] `./gradlew :shared:compileKotlinIosSimulatorArm64` succeeds
- [ ] `./gradlew :shared:allTests` passes (empty but runs)
- [ ] `./gradlew :androidApp:assembleDebug` builds APK
- [ ] `open iosApp/iosApp.xcodeproj` opens and builds in Xcode
- [ ] `detekt` and `ktlintCheck` pass

---

## Next Phase

→ **[Phase 1: Core Infrastructure](./PHASE_1_CORE_INFRA.md)** — DispatcherProvider, Ktor HttpClient with auth interceptor, Error handling, Theme system