# Phase 1 — Core Infrastructure

> **Goal:** Build cross-cutting infrastructure used by every feature: coroutines, network, error handling, secure storage, theme, navigation foundation.

---

## 1.1 Coroutine Dispatchers (`core/coroutines`)

### Files

| File | Purpose |
|------|---------|
| `DispatcherProvider.kt` | Interface for testable dispatchers |
| `DefaultDispatcherProvider.kt` | Production implementation |

```kotlin
// commonMain/core/coroutines/DispatcherProvider.kt
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val main: CoroutineDispatcher
    val default: CoroutineDispatcher
    val unconfined: CoroutineDispatcher
}

// commonMain/core/coroutines/DefaultDispatcherProvider.kt
class DefaultDispatcherProvider : DispatcherProvider {
    override val io = Dispatchers.IO
    override val main = Dispatchers.Main
    override val default = Dispatchers.Default
    override val unconfined = Dispatchers.Unconfined
}
```

**Test impl** in `commonTest`: use `StandardTestDispatcher` from `kotlinx-coroutines-test`.

---

## 1.2 Error Handling (`core/error`)

### Files

| File | Purpose |
|------|---------|
| `DomainError.kt` | Sealed hierarchy of business errors |
| `Either.kt` / `Result.kt` | Re-export `kotlin-result` or custom `Either` |
| `NetworkErrorMapper.kt` | Map Ktor exceptions → `DomainError.Network` |

```kotlin
// commonMain/core/error/DomainError.kt
sealed interface DomainError {
    data class Network(val cause: Throwable?, val statusCode: Int?) : DomainError
    data class Auth(val message: String) : DomainError
    data class Validation(val field: String, val message: String) : DomainError
    data class NotFound(val entity: String, val id: String) : DomainError
    data class Conflict(val entity: String, val message: String) : DomainError
    data class Unknown(val cause: Throwable?) : DomainError
    data class Offline : DomainError
    data class SessionExpired : DomainError
    data class PermissionDenied(val feature: String) : DomainError
}

// commonMain/core/error/Either.kt
// Re-export: typealias Either<L, R> = Result<R, L>  // or use Arrow/Result
```

---

## 1.3 Ktor HttpClient (`core/network`)

### Files

| File | Purpose |
|------|---------|
| `HttpClientFactory.kt` | Creates configured client per platform |
| `AuthInterceptor.kt` | Adds Bearer token, handles 401 refresh |
| `LoggingInterceptor.kt` | Dev logging (chuck/ktor-logging) |
| `WebSocketClient.kt` | Reconnecting WebSocket flow (Phase 4) |
| `NetworkErrorMapper.kt` | Ktor exceptions → DomainError |

```kotlin
// commonMain/core/network/HttpClientFactory.kt
class HttpClientFactory @Inject constructor(
    private val secureStorage: SecureStorage,
    private val dispatcherProvider: DispatcherProvider,
) {
    fun create(): HttpClient = HttpClient(createEngine()) {
        install(ContentNegotiation) { json() }
        install(Logging) { logger = Logger.DEFAULT; level = LogLevel.ALL }
        install(Auth) { bearer { loadTokens(); refreshTokens() } }
        defaultRequest { timeout { connectTimeout = 10.seconds; requestTimeout = 30.seconds } }
        expectSuccess = false
    }

    private fun createEngine(): HttpClientEngine =
        when (Platform.current) {
            is Platform.Android -> AndroidEngine()
            is Platform.IOS -> DarwinEngine()
        }
}
```

```kotlin
// commonMain/core/network/AuthInterceptor.kt
class AuthInterceptor @Inject constructor(
    private val secureStorage: SecureStorage,
) : HttpRequestInterceptor {
    override suspend fun intercept(request: HttpRequestBuilder, chain: HttpRequestInterceptorChain) {
        val token = secureStorage.get("access_token") ?: return@intercept chain.proceed(request)
        request.headers.append("Authorization", "Bearer $token")
        chain.proceed(request)
    }
}

// Token refresh logic (401 handling)
private fun HttpClientConfig<*>.refreshTokens() {
    onResponse { response ->
        if (response.status == HttpStatusCode.Unauthorized) {
            val refreshed = tryRefreshToken() ?: return@onResponse
            // Retry original request with new token
        }
    }
}
```

---

## 1.4 Secure Storage (`core/storage`)

### Files

| File | Platform | Implementation |
|------|----------|----------------|
| `SecureStorage.kt` (expect) | commonMain | Interface |
| `SecureStorage.android.kt` | androidMain | `EncryptedSharedPreferences` |
| `SecureStorage.ios.kt` | iosMain | `Keychain` via `Swift` interop |

```kotlin
// androidMain/core/storage/SecureStorage.android.kt
actual class SecureStorage @Inject constructor(
    @Suppress("UNUSED_PARAMETER") context: Context
) {
    private val prefs by lazy { EncryptedSharedPreferences.create(...) }

    actual suspend fun put(key: String, value: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(key, value).apply()
    }

    actual suspend fun get(key: String): String? = withContext(Dispatchers.IO) {
        prefs.getString(key)
    }

    actual suspend fun delete(key: String) = withContext(Dispatchers.IO) {
        prefs.edit().remove(key).apply()
    }
}
```

```kotlin
// iosMain/core/storage/SecureStorage.ios.kt
actual class SecureStorage {
    actual suspend fun put(key: String, value: String) = ...
    actual suspend fun get(key: String): String? = ...
    actual suspend fun delete(key: String) = ...
}
```

---

## 1.5 Settings / Preferences (`core/storage`)

```kotlin
// commonMain/core/storage/Settings.kt
class Settings @Inject constructor(
    private val settings: MultiPlatformSettings  // Multiplatform-Settings wrapper
) {
    fun getOnboardingSeen(): Boolean = settings.getBoolean("onboarding_seen", false)
    fun setOnboardingSeen(seen: Boolean) = settings.putBoolean("onboarding_seen", seen)

    fun getLocale(): String? = settings.getString("locale")
    fun setLocale(locale: String) = settings.putString("locale", locale)
}
```

---

## 1.6 Theme & Design Tokens (`core/ui/theme`)

### Files

| File | Purpose |
|------|---------|
| `Color.kt` | Light/dark color palette |
| `Typography.kt` | Text styles |
| `Shape.kt` | Corner radii |
| `Spacing.kt` | Spacing scale |
| `Theme.kt` | `MaterialTheme` wrapper |
| `Tokens.kt` | Single source of truth (platform-agnostic) |

```kotlin
// commonMain/core/ui/theme/Color.kt
object Colors {
    val Primary = Color(0xFF6366F1)
    val PrimaryContainer = Color(0xFFE0E7FF)
    val OnPrimary = Color.White
    val Secondary = Color(0xFF14B8A6)
    val Error = Color(0xFFEF4444)
    val Surface = Color(0xFFF8FAFC)
    val OnSurface = Color(0xFF0F172A)
    // ... dark variants
}
```

```kotlin
// commonMain/core/ui/theme/Theme.kt
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors.toColorScheme(),
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
```

---

## 1.7 Navigation Foundation (`core/ui/navigation`)

Using **Voyager** for type-safe, multiplatform navigation.

```kotlin
// commonMain/core/ui/navigation/Destinations.kt
@Serializable sealed interface Destination {
    @Serializable data object Splash : Destination
    @Serializable data object Login : Destination
    @Serializable data object Home : Destination
    @Serializable data class Profile(val userId: String) : Destination
}
```

```kotlin
// commonMain/core/ui/navigation/NavGraph.kt
@Composable
fun AppNavHost(navController: Navigator<Destination> = rememberNavigator()) {
    NavHost(navController, startDestination = Destination.Splash) {
        composable<Destination.Splash> { SplashScreen() }
        composable<Destination.Login> { LoginScreen() }
        composable<Destination.Home> { HomeScreen() }
        composable<Destination.Profile> { ProfileScreen(it.userId) }
    }
}
```

---

## 1.8 Koin Modules (Complete Set)

### `di/RepositoryModule.kt`
```kotlin
val repositoryModule = module {
    // Will be filled in Phase 2+
}
```

### `di/UseCaseModule.kt`
```kotlin
val useCaseModule = module {
    // Will be filled in Phase 2+
}
```

### `di/ViewModelModule.kt`
```kotlin
val viewModelModule = module {
    // Will be filled in Phase 2+
}
```

### `di/PlatformModule.kt` (expect/actual bindings)
```kotlin
// commonMain/di/PlatformModule.kt
val platformModule = module {
    // Overridden per platform
}
```

```kotlin
// androidMain/di/AndroidModule.kt
val platformModule = module {
    single<SecureStorage> { SecureStorage(androidContext()) }
    single<HttpClientEngine> { AndroidEngine() }
}
```

```kotlin
// iosMain/di/IosModule.kt
val platformModule = module {
    single<SecureStorage> { SecureStorage() }
    single<HttpClientEngine> { DarwinEngine() }
}
```

---

## 1.9 Verification Checklist

- [ ] `HttpClient` builds on Android & iOS
- [ ] `SecureStorage` stores/retrieves on both platforms
- [ ] `DispatcherProvider` injectable & testable
- [ ] `DomainError` sealed class compiles in commonTest
- [ ] Theme renders light/dark on both platforms
- [ ] Voyager navigation compiles (no runtime nav yet)
- [ ] `detekt` passes with custom rules
- [ ] `commonTest` runs and passes (empty tests OK)

---

## Next Phase

→ **[Phase 2: Auth Vertical Slice](./PHASE_2_AUTH_VERTICAL.md)** — Login screen, ViewModel, UseCase, Repository, Ktor API, Token storage