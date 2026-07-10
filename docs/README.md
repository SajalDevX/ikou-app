# Documentation Index — Ikou Compose Multiplatform Architecture

> **Project:** ikou | **Platforms:** Android + iOS | **UI:** Compose Multiplatform

---

## 📋 Phase Overview

| Phase | Document | Focus | Est. Days | Status |
|-------|----------|-------|-----------|--------|
| **0** | [PHASE_0_SKELETON.md](./PHASE_0_SKELETON.md) | Project skeleton, Gradle, Koin, folder structure, tooling | 1 | 📝 Planned |
| **1** | [PHASE_1_CORE_INFRA.md](./PHASE_1_CORE_INFRA.md) | Dispatchers, Ktor HttpClient, SecureStorage, Error types, Theme, Navigation foundation | 2 | 📝 Planned |
| **2** | [PHASE_2_AUTH_VERTICAL.md](./PHASE_2_AUTH_VERTICAL.md) | Email/password login, ViewModel, UseCase, Repository, Token storage, Auto-login | 2 | 📝 Planned |
| **3** | [PHASE_3_SOCIAL_LOGIN.md](./PHASE_3_SOCIAL_LOGIN.md) | Google Sign-In (Android) + Apple Sign-In (iOS), platform abstraction | 2 | 📝 Planned |
| **4** | [PHASE_4_OFFLINE_DATA.md](./PHASE_4_OFFLINE_DATA.md) | SQLDelight schema, local-first repo, optimistic writes, SyncEngine | 2 | 📝 Planned |
| **5** | [PHASE_5_REALTIME.md](./PHASE_5_REALTIME.md) | Ktor WebSocket client, reconnection, merge into local DB, SSE fallback | 2 | 📝 Planned |
| **6** | [PHASE_6_PUSH_NOTIFICATIONS.md](./PHASE_6_PUSH_NOTIFICATIONS.md) | FCM / APNs, notification channels, deep linking, in-app handling | 2 | 📝 Planned |
| **7** | [PHASE_7_POLISH_CI.md](./PHASE_7_POLISH_CI.md) | Design tokens, detekt/ktlint, GitHub Actions CI, Crashlytics, release pipeline | 2 | 📝 Planned |

**Total estimated effort:** ~15 working days

---

## 🎯 Quick Start

```bash
# 1. Open in Android Studio (Ladybug+)
# 2. Run Phase 0 setup
./gradlew :shared:compileKotlinJvm :shared:compileKotlinIosSimulatorArm64

# 3. Verify Android
./gradlew :androidApp:assembleDebug

# 4. Verify iOS (requires Xcode)
open iosApp/iosApp.xcodeproj
```

---

## 🏗️ Architecture at a Glance

```
shared/src/commonMain/kotlin/com/ikou/
├── di/                    # Koin modules (App, Repository, UseCase, ViewModel, Platform)
├── core/                  # Cross-cutting infrastructure
│   ├── coroutines/        # DispatcherProvider
│   ├── error/             # DomainError, Either/Result
│   ├── network/           # HttpClientFactory, AuthInterceptor, WebSocket
│   ├── storage/           # SecureStorage, Settings (expect/actual)
│   ├── database/          # SQLDelight generated code
│   ├── ui/                # Theme, Tokens, Navigation (Voyager)
│   ├── analytics/         # CrashReporter, Analytics (expect/actual)
│   └── startup/           # App initialization order
├── data/                  # Data layer (implements domain)
│   ├── auth/              # AuthRepositoryImpl, remote/local, mappers
│   ├── user/              # UserRepositoryImpl, local/remote/sync
│   └── realtime/          # RealtimeSync, ConnectionManager
├── domain/                # Pure Kotlin domain layer
│   ├── model/             # User, AuthToken, AuthState, etc.
│   ├── repository/        # Interfaces (AuthRepository, UserRepository)
│   └── usecase/           # Single-action classes
├── presentation/          # Compose UI + ViewModels
│   ├── auth/              # Login, Register, Social
│   ├── home/              # Home screen
│   └── navigation/        # NavGraph, Destinations
└── feature/               # Large features (optional)
    ├── realtime/
    └── social/
```

---

## 🔑 Key Technology Choices

| Category | Choice | Why |
|----------|--------|-----|
| **DI** | Koin | Pure Kotlin, multiplatform, runtime, testable |
| **Network** | Ktor Client | Multiplatform, coroutines, WebSocket, pluggable |
| **Serialization** | kotlinx.serialization | Kotlin-first, multi-format, sealed class support |
| **Secure Storage** | expect/actual → Keychain / EncryptedSharedPreferences | Platform-native security |
| **Settings** | Multiplatform-Settings | Simple key-value, works everywhere |
| **Database** | SQLDelight | Type-safe, Kotlin-first, generates DAOs, iOS/Android |
| **Navigation** | Voyager | Multiplatform, type-safe, Compose-native |
| **Error Handling** | `Result` / `Either` (kotlin-result) | No exceptions in domain, exhaustive |
| **Testing** | Turbine + MockK + kotlinx-coroutines-test | Fast commonTest, no device needed |
| **Linting** | detekt + ktlint | Consistent style, architecture rules |
| **CI** | GitHub Actions | Linux (Android/JVM) + macOS (iOS) |

---

## 📦 Dependency Versions (from `gradle/libs.versions.toml`)

```toml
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
```

---

## 🧪 Testing Strategy

| Layer | Tools | Location |
|-------|-------|----------|
| Domain (UseCases, Models) | kotest, MockK | `commonTest` |
| Presentation (ViewModels) | Turbine, MockK | `commonTest` |
| Data (Repositories, Mappers) | MockK, MockKtorEngine | `commonTest` |
| Platform-specific | JUnit (Android), XCTest (iOS) | `androidTest` / `iosTest` |

**Target:** >80% coverage in `commonTest`, run on every PR.

---

## 🔄 Development Workflow

1. **Pick a phase** → work vertically (domain → data → presentation)
2. **Write tests first** in `commonTest`
3. **Implement** in `commonMain`
4. **Add platform actuals** in `androidMain` / `iosMain` if needed
5. **Run** `./gradlew :shared:allTests :shared:detekt :shared:ktlintCheck`
6. **Commit** → CI validates
7. **Move to next phase**

---

## 📱 Platform-Specific Notes

### Android (`androidMain`)
- `HttpClientEngine` → `AndroidEngine`
- `SecureStorage` → `EncryptedSharedPreferences`
- Google Sign-In → Play Services Auth
- FCM → `FirebaseMessagingService`

### iOS (`iosMain`)
- `HttpClientEngine` → `DarwinEngine`
- `SecureStorage` → Keychain (via Swift bridge)
- Apple Sign-In → `AuthenticationServices`
- APNs → `UNUserNotificationCenter` + Swift bridge

---

## 🚀 Next Actions

1. **Start Phase 0** — Run the skeleton setup commands in `PHASE_0_SKELETON.md`
2. **Verify builds** on both platforms before adding business logic
3. **Proceed sequentially** — each phase builds on the previous

---

## 📚 Reference Links

- [Kotlin Multiplatform Docs](https://kotlinlang.org/docs/multiplatform.html)
- [Compose Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/compose-multiplatform.html)
- [Ktor Client](https://ktor.io/docs/client.html)
- [SQLDelight](https://cashapp.github.io/sqldelight/)
- [Voyager Navigation](https://voyager.adamkeith.dev/)
- [Koin](https://insert-koin.io/)
- [Multiplatform Settings](https://github.com/russhwolf/multiplatform-settings)

---

*Generated from architecture planning session. Update as implementation progresses.*