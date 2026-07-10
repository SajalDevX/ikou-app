# Phase 7 — Polish, CI/CD & Production Readiness

> **Goal:** Design system, auth-driven navigation, static analysis, automated CI/CD, crash reporting, and release automation.

---

## 7.1 Design System & Tokens

### Token Structure

```
core/ui/theme/
├── Tokens.kt              # Single source of truth
├── Color.kt               # Light / Dark palettes
├── Typography.kt          # Text styles
├── Spacing.kt             # 4dp base scale
├── Shape.kt               # Corner radii
├── Elevation.kt           # Shadow levels
├── Motion.kt              # Durations, easings
├── Breakpoints.kt         # Window size classes
└── Theme.kt               # Material3 wrapper
```

### `Tokens.kt` (Platform-agnostic)
```kotlin
// commonMain/core/ui/theme/Tokens.kt
object Tokens {
    object Color {
        val Primary = Color(0xFF6366F1)
        val PrimaryContainer = Color(0xFFE0E7FF)
        val OnPrimary = Color.White
        val Secondary = Color(0xFF14B8A6)
        val Tertiary = Color(0xFFF59E0B)
        val Error = Color(0xFFEF4444)
        val ErrorContainer = Color(0xFFFEF2F2)
        val Surface = Color(0xFFF8FAFC)
        val OnSurface = Color(0xFF0F172A)
        val Outline = Color(0xFF94A3B8)
        val Background = Color(0xFFFFFFFF)
        val OnBackground = Color(0xFF0F172A)
    }
    
    object Typography {
        val DisplayLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 57.sp, lineHeight = 64.sp)
        val DisplayMedium = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 45.sp, lineHeight = 52.sp)
        val HeadlineLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 40.sp)
        val TitleLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp)
        val BodyLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp)
        val LabelLarge = TextStyle(fontFamily = FontFamily.Default, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
    }
    
    object Spacing {
        val XS = 4.dp
        val SM = 8.dp
        val MD = 16.dp
        val LG = 24.dp
        val XL = 32.dp
        val XXL = 48.dp
    }
    
    object Shape {
        val None = RoundedCornerShape(0.dp)
        val Small = RoundedCornerShape(4.dp)
        val Medium = RoundedCornerShape(8.dp)
        val Large = RoundedCornerShape(16.dp)
        val Full = RoundedCornerShape(50.dp)
    }
    
    object Motion {
        val Short = 150.milliseconds
        val Medium = 300.milliseconds
        val Long = 500.milliseconds
        val EasingStandard = FastOutSlowInEasing
        val EasingEmphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    }
}
```

### `Theme.kt`
```kotlin
// commonMain/core/ui/theme/Theme.kt
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = Tokens.Typography.toTypography()
    val shapes = Tokens.Shape.toShapes()
    
    CompositionLocalProvider(LocalTokens provides Tokens) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}

private val LightColorScheme = lightColorScheme(
    primary = Tokens.Color.Primary,
    onPrimary = Tokens.Color.OnPrimary,
    primaryContainer = Tokens.Color.PrimaryContainer,
    secondary = Tokens.Color.Secondary,
    tertiary = Tokens.Color.Tertiary,
    error = Tokens.Color.Error,
    errorContainer = Tokens.Color.ErrorContainer,
    surface = Tokens.Color.Surface,
    onSurface = Tokens.Color.OnSurface,
    outline = Tokens.Color.Outline,
    background = Tokens.Color.Background,
    onBackground = Tokens.Color.OnBackground,
)

private val DarkColorScheme = darkColorScheme(
    primary = Tokens.Color.Primary.copy(alpha = 0.9f),
    onPrimary = Tokens.Color.OnPrimary,
    primaryContainer = Tokens.Color.PrimaryContainer.copy(alpha = 0.3f),
    secondary = Tokens.Color.Secondary.copy(alpha = 0.9f),
    tertiary = Tokens.Color.Tertiary.copy(alpha = 0.9f),
    error = Tokens.Color.Error.copy(alpha = 0.9f),
    errorContainer = Tokens.Color.ErrorContainer.copy(alpha = 0.3f),
    surface = Tokens.Color.Surface.copy(alpha = 0.9f),
    onSurface = Tokens.Color.OnSurface.copy(alpha = 0.9f),
    outline = Tokens.Color.Outline.copy(alpha = 0.7f),
    background = Color(0xFF0F172A),
    onBackground = Tokens.Color.OnBackground,
)
```

### Reusable Components
```kotlin
// commonMain/core/ui/components/Buttons.kt
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: @Composable (() -> Unit)? = null,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
        shape = Tokens.Shape.Medium,
    ) {
        Row(
            modifier = Modifier.padding(vertical = Tokens.Spacing.SM, horizontal = Tokens.Spacing.MD),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.invoke()
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
```

---

## 7.2 Auth-Driven Navigation

```kotlin
// presentation/navigation/AuthNavHost.kt
@Composable
fun AuthNavHost(
    navController: Navigator<Destination> = rememberNavigator(),
    authRepository: AuthRepository = koin(),
) {
    val authState by authRepository.authState.collectAsStateWithLifecycle()
    
    LaunchedEffect(authState) {
        when (authState) {
            is AuthState.Authenticated -> {
                if (navController.currentBackStackEntry?.destination != Destination.Home) {
                    navController.replace(Destination.Home)
                }
            }
            is AuthState.Unauthenticated -> {
                if (navController.currentBackStackEntry?.destination != Destination.Login) {
                    navController.replace(Destination.Login)
                }
            }
            is AuthState.Loading -> Unit // Stay on Splash
            is AuthState.Error -> navController.replace(Destination.Login)
        }
    }
    
    NavHost(navController, startDestination = Destination.Splash) {
        composable<Destination.Splash> { SplashScreen() }
        
        // Auth Graph (when unauthenticated)
        navigation(startDestination = Destination.Login, route = "auth") {
            composable<Destination.Login> { LoginScreen() }
            composable<Destination.Register> { RegisterScreen() }
            composable<Destination.ForgotPassword> { ForgotPasswordScreen() }
        }
        
        // Main Graph (when authenticated)
        navigation(startDestination = Destination.Home, route = "main") {
            composable<Destination.Home> { HomeScreen() }
            composable<Destination.Profile> { ProfileScreen(userId = it.userId) }
            composable<Destination.Settings> { SettingsScreen() }
            // ... other screens
        }
    }
}
```

---

## 7.3 Static Analysis (detekt)

### `shared/detekt.yml`
```yaml
build:
  maxIssues: 10
  weights:
    complexity: 2
    style: 1
    comments: 1
    
config:
  validation: true
  warnsAsErrors: true
  
formatting:
  Indentation:
    indentSize: 4
  MaximumLineLength:
    maxLineLength: 120
  WildcardImport:
    active: false
    
naming:
  MatchingDeclarationName:
    active: true
  FunctionParameterNaming:
    active: true
    excludeFunctionParameterNames: "_"
    
complexity:
  LongMethod:
    threshold: 40
  ComplexMethod:
    threshold: 15
  LargeClass:
    threshold: 600
  TooManyFunctions:
    thresholdInClass: 20
    thresholdInInterface: 15
    
exceptions:
  TooGenericExceptionCaught:
    active: true
  ThrowingExceptionFromFinally:
    active: true
    
style:
  MagicNumber:
    active: true
    ignoreNumbers: "-1,0,1,2,3,4,5,10,100"
  UnusedImports:
    active: true
  ReturnCount:
    max: 5
    
comments:
  MissingClassDocumentation:
    active: false
  MissingFunctionDocumentation:
    active: false
    
architecture:
  ForbiddenComment:
    active: true
    values: ["TODO:", "FIXME:", "STUB:"]
```

### `shared/build.gradle.kts` (detekt config)
```kotlin
detekt {
    toolVersion = libs.versions.detekt.get()
    config = files("$projectDir/detekt.yml")
    baseline = file("$projectDir/detekt-baseline.xml")
    reports {
        html.enabled = true
        xml.enabled = true
        txt.enabled = true
    }
}
```

---

## 7.4 CI/CD Pipeline (GitHub Actions)

### `.github/workflows/ci.yml`
```yaml
name: CI

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main]

env:
  GRADLE_OPTS: "-Dorg.gradle.jvmargs=-Xmx4g -Dkotlin.daemon.jvm.options=-Xmx2g"

jobs:
  lint-and-test:
    name: Lint & Test
    runs-on: ubuntu-latest
    timeout-minutes: 30
    
    steps:
      - name: Checkout
        uses: actions/checkout@v4
        with:
          fetch-depth: 0  # For detekt baseline
      
      - name: Setup JDK 21
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21
          cache: gradle
      
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3
      
      - name: Run ktlint
        run: ./gradlew ktlintCheck
      
      - name: Run detekt
        run: ./gradlew detekt
      
      - name: Run Tests (JVM)
        run: ./gradlew :shared:jvmTest
      
      - name: Run Tests (Android)
        run: ./gradlew :shared:testDebugUnitTest
      
      - name: Upload Test Reports
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: test-reports
          path: |
            **/build/reports/tests/
            **/build/test-results/

  android-build:
    name: Android Build
    runs-on: ubuntu-latest
    needs: lint-and-test
    timeout-minutes: 20
    
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21
          cache: gradle
      - uses: gradle/actions/setup-gradle@v3
      
      - name: Assemble Debug
        run: ./gradlew :androidApp:assembleDebug
      
      - name: Upload APK
        uses: actions/upload-artifact@v4
        with:
          name: app-debug-apk
          path: androidApp/build/outputs/apk/debug/*.apk

  ios-build:
    name: iOS Build
    runs-on: macos-latest
    needs: lint-and-test
    timeout-minutes: 30
    
    steps:
      - uses: actions/checkout@v4
      - name: Setup Xcode
        uses: maxim-lobanov/setup-xcode@v1
        with:
          xcode-version: latest-stable
      
      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v3
      
      - name: Build iOS Framework
        run: ./gradlew :shared:linkDebugFrameworkIosSimulatorArm64
      
      - name: Build iOS App
        run: |
          cd iosApp
          xcodebuild -workspace iosApp.xcworkspace -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 15' build
        env:
          DEVELOPER_DIR: /Applications/Xcode.app/Contents/Developer

  release:
    name: Release
    runs-on: ubuntu-latest
    needs: [android-build, ios-build]
    if: github.event_name == 'push' && startsWith(github.ref, 'refs/tags/v')
    timeout-minutes: 40
    
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 21
          cache: gradle
      - uses: gradle/actions/setup-gradle@v3
      
      - name: Build Release AAB
        run: ./gradlew :androidApp:bundleRelease
        env:
          ORG_GRADLE_PROJECT_signingKey: ${{ secrets.ANDROID_SIGNING_KEY }}
          ORG_GRADLE_PROJECT_signingPassword: ${{ secrets.ANDROID_SIGNING_PASSWORD }}
          ORG_GRADLE_PROJECT_keyAlias: ${{ secrets.ANDROID_KEY_ALIAS }}
          ORG_GRADLE_PROJECT_keyPassword: ${{ secrets.ANDROID_KEY_PASSWORD }}
      
      - name: Upload AAB
        uses: actions/upload-artifact@v4
        with:
          name: app-release-aab
          path: androidApp/build/outputs/bundle/release/*.aab
      
      - name: Create GitHub Release
        uses: softprops/action-gh-release@v1
        with:
          files: androidApp/build/outputs/bundle/release/*.aab
          generate_release_notes: true
```

---

## 7.5 Crash Reporting

### `core/analytics/CrashReporter.kt` (expect)
```kotlin
expect class CrashReporter {
    fun init()
    fun recordException(throwable: Throwable, customData: Map<String, String> = emptyMap())
    fun setUserId(userId: String?)
    fun addBreadcrumb(message: String, category: String, level: BreadcrumbLevel)
}

enum class BreadcrumbLevel { DEBUG, INFO, WARNING, ERROR }
```

### Android: `CrashReporter.android.kt` (Firebase Crashlytics)
```kotlin
actual class CrashReporter @Inject constructor(
    private val context: Context,
) {
    actual fun init() {
        FirebaseApp.initializeApp(context)
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(true)
    }
    
    actual fun recordException(throwable: Throwable, customData: Map<String, String> = emptyMap()) {
        customData.forEach { (k, v) -> FirebaseCrashlytics.getInstance().setCustomKey(k, v) }
        FirebaseCrashlytics.getInstance().recordException(throwable)
    }
    
    actual fun setUserId(userId: String?) {
        FirebaseCrashlytics.getInstance().setUserId(userId ?: "")
    }
    
    actual fun addBreadcrumb(message: String, category: String, level: BreadcrumbLevel) {
        FirebaseCrashlytics.getInstance().log("${level.name} [$category] $message")
    }
}
```

### iOS: `CrashReporter.ios.kt` (Firebase Crashlytics via Swift)
```kotlin
actual class CrashReporter {
    actual fun init() { CrashlyticsBridge.init() }
    actual fun recordException(throwable: Throwable, customData: Map<String, String>) { 
        CrashlyticsBridge.recordException(throwable.message!!, customData.toJson()) 
    }
    actual fun setUserId(userId: String?) { CrashlyticsBridge.setUserId(userId) }
    actual fun addBreadcrumb(message: String, category: String, level: BreadcrumbLevel) {
        CrashlyticsBridge.addBreadcrumb(message, category, level.name)
    }
}
```

---

## 7.6 App Startup & Init Order

```kotlin
// commonMain/App.kt
@Composable
fun App() {
    val ctx = KoinAndroidContext()
    val startup = remember { AppStartup() }
    
    LaunchedEffect(Unit) {
        startup.initialize(ctx)
    }
    
    if (!startup.isInitialized) {
        SplashScreen() // Minimal loading
    } else {
        MaterialTheme {
            AuthNavHost()
        }
    }
}
```

```kotlin
// commonMain/core/startup/AppStartup.kt
class AppStartup @Inject constructor(
    private val crashReporter: CrashReporter,
    private val pushManager: PushNotificationManager,
    private val authRepository: AuthRepository,
    private val dispatcherProvider: DispatcherProvider,
) {
    var isInitialized = false
        private set
    
    suspend fun initialize(context: Context) {
        crashReporter.init()
        pushManager.requestPermission()
        // Auth check happens via AuthRepository.init() which is called in its constructor
        isInitialized = true
    }
}
```

---

## 7.7 Performance & Size Optimization

### R8 / ProGuard (Android)
```proguard
# androidApp/proguard-rules.pro
-keep class com.ikou.** { *; }
-keepclassmembers class com.ikou.** { *; }

# Koin
-keep class org.koin.** { *; }
-keepclassmembers class org.koin.** { *; }

# Ktor
-keep class io.ktor.** { *; }
-keepclassmembers class io.ktor.** { *; }

# SQLDelight
-keep class com.squareup.sqldelight.** { *; }

# kotlinx.serialization
-keep class kotlinx.serialization.** { *; }

# Voyager
-keep class com.adamk33n3r.voyager.** { *; }
```

### `androidApp/build.gradle.kts`
```kotlin
android {
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }
    
    bundle {
        language {
            enableSplit = true
        }
        density {
            enableSplit = true
        }
        abi {
            enableSplit = true
        }
    }
}
```

---

## 7.8 Verification Checklist

- [ ] Design tokens used consistently across all screens
- [ ] Light/Dark theme works on Android & iOS
- [ ] Auth state drives navigation correctly (login/logout/auto-login)
- [ ] `detekt` passes with zero warnings (warnings as errors)
- [ ] `ktlintCheck` passes
- [ ] CI pipeline runs on PR + push to main
- [ ] Android: AAB builds, signs, uploads to Play Console (manual)
- [ ] iOS: Archive builds, uploads to TestFlight (manual)
- [ ] Crashlytics receives test crashes on both platforms
- [ ] Push notifications work end-to-end
- [ ] App size: Android < 15MB (base), iOS < 50MB
- [ ] Cold start < 1.5s on mid-range devices

---

## Phase Complete 🎉

You now have a **production-grade Compose Multiplatform architecture** with:

| Layer | Status |
|-------|--------|
| **Domain** | Pure Kotlin, tested |
| **Data** | Ktor + SQLDelight + SecureStorage |
| **Presentation** | Compose + Voyager + ViewModels |
| **Core** | Network, Storage, Theme, Analytics, Crashlytics |
| **Auth** | Email/Password + Google + Apple |
| **Realtime** | WebSocket + SSE fallback |
| **Offline** | Local-first with background sync |
| **Push** | FCM + APNs + Deep links |
| **CI/CD** | GitHub Actions + Release automation |
| **Quality** | detekt + ktlint + commonTest |

---

## Next Steps

1. **Implement Phase 0** → scaffold folders, Gradle, Koin
2. **Implement Phase 1** → core infrastructure
3. **Implement Phase 2** → auth vertical slice
4. **Iterate** → each phase is shippable

Happy coding! 🚀