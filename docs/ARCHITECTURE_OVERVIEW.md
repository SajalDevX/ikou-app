# Ikou - Compose Multiplatform Architecture Overview

> **Project:** ikou | **Platforms:** Android + iOS | **UI:** Compose Multiplatform | **DI:** Koin | **Backend:** Spring Boot (REST + WebSocket)

---

## 1. Guiding Principles

| Principle | Application |
|-----------|-------------|
| **Clean Architecture (4 layers + cross-cutting)** | Domain → Data → Presentation; `core/*` for infrastructure |
| **Dependency Rule** | UI → Presentation → Domain ← Data. Domain is pure Kotlin, zero framework deps. |
| **KMP-First** | All non-platform code in `shared/src/commonMain`; platform glue in `androidMain` / `iosMain` |
| **Reactive State** | Single `StateFlow<UiState>` per screen owned by ViewModel; UI is dumb |
| **Testable in `commonTest`** | Domain, UseCases, ViewModels, Repositories fully unit-tested on JVM |
| **Offline-First (optional)** | SQLDelight cache → local DB is source of truth; network refreshes silently |

---

## 2. Layer Diagram

```
┌─────────────────────────────────────────────────────────────┐
│                      PRESENTATION                           │
│  (Compose UI + ViewModels + Navigation + Design System)    │
└──────────────────────────────┬──────────────────────────────┘
                               │ calls
                               ▼
┌─────────────────────────────────────────────────────────────┐
│                        DOMAIN                               │
│  (Models, Repository Interfaces, UseCases, Domain Errors)  │
└──────────────────────────────▲──────────────────────────────┘
                               │ implements
                               │
┌──────────────────────────────┴──────────────────────────────┐
│                          DATA                               │
│  (Repository Impl, Remote API, Local DB, Secure Storage)   │
└─────────────────────────────────────────────────────────────┘
                               │
              ┌────────────────┼────────────────┐
              ▼                ▼                ▼
        ┌──────────┐    ┌────────────┐    ┌─────────────┐
        │ NETWORK  │    │  STORAGE   │    │  DATABASE   │
        │  (Ktor)  │    │(Settings / │    │(SQLDelight) │
        │          │    │ Secure)    │    │             │
        └──────────┘    └────────────┘    └─────────────┘
              ▲                ▲                ▲
              └────────────────┼────────────────┘
                               │
              ┌────────────────┴────────────────┐
              ▼                                 ▼
      ┌───────────────┐                 ┌───────────────┐
      │   androidMain │                 │    iosMain    │
      │ (expect impl) │                 │ (expect impl) │
      └───────────────┘                 └───────────────┘
```

---

## 3. Source-Set Layout

```
ikou/
├── androidApp/                    # Android entry (Activity, navigation host)
├── iosApp/                        # iOS entry (SwiftUI, ComposeUIViewController)
└── shared/
    └── src/
        ├── commonMain/kotlin/com/ikou/
        │   ├── App.kt                     # Root composable + Koin start
        │   ├── MainViewController.kt      # iOS entry point (kept here)
        │   ├── di/                        # Koin modules
        │   │   ├── AppModule.kt
        │   │   ├── RepositoryModule.kt
        │   │   ├── UseCaseModule.kt
        │   │   ├── ViewModelModule.kt
        │   │   └── PlatformModule.kt
        │   ├── core/                      # Cross-cutting infrastructure
        │   │   ├── network/               # Ktor client, interceptors, WebSocket
        │   │   ├── storage/               # Settings + SecureStorage (expect/actual)
        │   │   ├── database/              # SQLDelight generated code
        │   │   ├── error/                 # DomainError, Either/Result
        │   │   ├── coroutines/            # DispatcherProvider
        │   │   ├── ui/                    # Theme, tokens, components, navigation
        │   │   └── analytics/             # expect/actual trackers
        │   ├── data/                      # Data layer (implements domain interfaces)
        │   │   ├── auth/
        │   │   │   ├── remote/            # AuthApi, DTOs, mappers
        │   │   │   ├── local/             # TokenStorage
        │   │   │   └── repository/        # AuthRepositoryImpl
        │   │   └── user/                  # (similar structure)
        │   ├── domain/                    # Pure Kotlin, zero framework deps
        │   │   ├── model/                 # User, AuthToken, AuthState, etc.
        │   │   ├── repository/            # Interfaces
        │   │   ├── usecase/               # One class per action
        │   │   └── util/                  # Pure helpers
        │   ├── presentation/              # Compose UI + ViewModels
        │   │   ├── auth/
        │   │   │   └── login/             # LoginScreen + LoginViewModel + UiState/Event
        │   │   ├── home/
        │   │   └── navigation/            # NavGraph, destinations
        │   └── feature/                   # Large features (optional)
        │       ├── realtime/              # WebSocket client + streams
        │       └── social/                # Google/Apple login orchestration
        ├── commonTest/kotlin/com/ikou/    # Unit tests (domain + presentation + data)
        │   ├── domain/
        │   ├── presentation/
        │   └── data/
        ├── androidMain/kotlin/com/ikou/
        │   ├── Platform.android.kt        # expect/actual: engine, storage, analytics
        │   ├── di/AndroidModule.kt        # Android-specific bindings
        │   └── feature/social/
        │       └── GoogleSignInAndroid.kt
        └── iosMain/kotlin/com/ikou/
            ├── Platform.ios.kt            # expect/actual: Keychain, NSURLSession
            └── feature/social/
                └── AppleSignInIos.swift   # Swift interop
```

---

## 4. Key Technology Choices

| Concern | Choice | Rationale |
|---------|--------|-----------|
| **DI** | Koin | Pure Kotlin, multiplatform, runtime, testable |
| **Network** | Ktor Client | Multiplatform, coroutines-first, WebSocket support |
| **Serialization** | kotlinx.serialization | Kotlin-native, polymorphic, multiplatform |
| **Secure Storage** | expect/actual → Keychain (iOS) / EncryptedSharedPreferences (Android) | Platform-native security |
| **Settings** | Multiplatform-Settings | Simple key-value, works everywhere |
| **Database** | SQLDelight | Type-safe, Kotlin-first, works on iOS/Android |
| **Navigation** | Voyager | Multiplatform-first, type-safe, works with Compose |
| **Error Handling** | `Either<L,R>` (kotlin-result) + sealed `DomainError` | Exhaustive, no exceptions in domain |
| **Testing** | Turbine + MockK + kotlinx-coroutines-test | Fast commonTest, no device needed |

---

## 5. Implementation Phases

| Phase | Focus | Deliverable | Est. Days |
|-------|-------|-------------|-----------|
| [Phase 0](./PHASE_0_SKELETON.md) | Skeleton & Tooling | Folder structure, libs.versions.toml, Koin, plugins | 1 |
| [Phase 1](./PHASE_1_CORE_INFRA.md) | Core Infrastructure | DispatcherProvider, HttpClient, SecureStorage, Error types, Theme | 2 |
| [Phase 2](./PHASE_2_AUTH_VERTICAL.md) | Auth Vertical Slice | Login screen, VM, UseCase, Repo, Ktor API, Token storage | 2 |
| [Phase 3](./PHASE_3_SOCIAL_LOGIN.md) | Social Login | Google (Android) + Apple (iOS) native SDK integration | 2 |
| [Phase 4](./PHASE_4_REALTIME.md) | Realtime / WebSocket | Ktor WS client, reconnection, Flow<RealtimeEvent> | 2 |
| [Phase 5](./PHASE_5_OFFLINE_FIRST.md) | Offline-First (Optional) | SQLDelight schema, local cache, background sync | 2 |
| [Phase 6](./PHASE_6_POLISH_CI.md) | Polish & CI | Design tokens, Auth-driven nav, detekt, CI pipeline | 2 |

**Total:** ~11 working days for full production-grade setup

---

## 6. Anti-Patterns to Avoid

- ❌ Compose calling HttpClient/Repository directly — always via VM → UseCase
- ❌ Domain depending on kotlinx.serialization / Ktor / SQLDelight
- ❌ UseCases calling other UseCases — compose with orchestrating UseCase
- ❌ Hardcoding `Dispatchers.IO` in commonMain — inject `DispatcherProvider`
- ❌ Storing JWT in plain Settings — always `SecureStorage`
- ❌ Two nav graphs (per platform) — single graph in shared
- ❌ Platform-specific code leaking into commonMain

---

## 7. Testing Strategy

| Layer | Tools | Location |
|-------|-------|----------|
| Domain | kotlin.test, MockK | `commonTest` |
| UseCases / VM | Turbine, MockK, runTest | `commonTest` |
| Data | MockKtorEngine, in-memory repos | `commonTest` |
| Platform | androidHostTest / iosTest | Per-platform |

**Goal:** 80%+ tests in `commonTest` — fast, deterministic, runs on every commit.

---

## 8. Quick Start Commands

```bash
# Android
./gradlew :androidApp:assembleDebug

# iOS (open in Xcode)
open iosApp/iosApp.xcodeproj

# Shared tests
./gradlew :shared:allTests

# Lint & static analysis
./gradlew :shared:detekt :shared:lint
```

---

*Generated from architecture planning session. See individual phase docs for detailed tasks.*