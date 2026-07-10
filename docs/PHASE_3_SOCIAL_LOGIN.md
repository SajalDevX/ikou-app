# Phase 3 — Social Login (Google + Apple)

> **Goal:** Add passwordless onboarding via Google Sign-In (Android) and Sign in with Apple (iOS) while reusing the existing Auth domain model.

---

## 3.1 Domain Additions

### `domain/model/SocialAuthProvider.kt`
```kotlin
enum class SocialAuthProvider { GOOGLE, APPLE }
```

### `domain/repository/AuthRepository.kt` (extend)
```kotlin
interface AuthRepository {
    // ... existing ...
    
    suspend fun socialLogin(provider: SocialAuthProvider, idToken: String): Result<AuthToken>
    suspend fun linkSocialAccount(provider: SocialAuthProvider, idToken: String): Result<Unit>
    suspend fun unlinkSocialAccount(provider: SocialAuthProvider): Result<Unit>
}
```

### `domain/usecase/SocialLoginUseCase.kt`
```kotlin
class SocialLoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val dispatcherProvider: DispatcherProvider,
) {
    operator fun invoke(provider: SocialAuthProvider, idToken: String): Result<AuthToken> =
        dispatcherProvider.io.safeResult {
            authRepository.socialLogin(provider, idToken)
        }
}
```

---

## 3.2 Data Layer

### `data/auth/remote/dto/SocialAuthDtos.kt`
```kotlin
@Serializable data class SocialLoginRequest(
    val provider: String, // "google" | "apple"
    val idToken: String,
)

@Serializable data class SocialLoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val tokenType: String,
    val user: UserResponse,
    val isNewUser: Boolean,
)
```

### `data/auth/remote/AuthApi.kt` (extend)
```kotlin
interface AuthApi {
    // ... existing ...
    
    @POST("/auth/social")
    suspend fun socialLogin(@Body request: SocialLoginRequest): HttpResponse<SocialLoginResponse>
    
    @POST("/auth/link")
    suspend fun linkAccount(@Body request: SocialLoginRequest): HttpResponse<Unit>
    
    @DELETE("/auth/unlink/{provider}")
    suspend fun unlinkAccount(@Path provider: String): HttpResponse<Unit>
}
```

### `data/auth/repository/AuthRepositoryImpl.kt` (extend)
```kotlin
class AuthRepositoryImpl @Inject constructor(...) : AuthRepository {
    // ... existing ...
    
    override suspend fun socialLogin(provider: SocialAuthProvider, idToken: String): Result<AuthToken> =
        safeResult {
            val response = api.socialLogin(SocialLoginRequest(provider.name.lowercase(), idToken))
            val (token, user) = AuthMapper.toDomain(response.takeBodyOrThrow())
            tokenStorage.save(token)
            _authState.value = AuthState.Authenticated(user, token)
            token
        }
    
    override suspend fun linkSocialAccount(provider: SocialAuthProvider, idToken: String): Result<Unit> =
        safeResult {
            api.linkAccount(SocialLoginRequest(provider.name.lowercase(), idToken)).takeBodyOrThrow()
        }
    
    override suspend fun unlinkSocialAccount(provider: SocialAuthProvider): Result<Unit> =
        safeResult {
            api.unlinkAccount(provider.name.lowercase()).takeBodyOrThrow()
        }
}
```

---

## 3.3 Platform Abstraction (expect/actual)

### `commonMain/core/auth/SocialAuthController.kt`
```kotlin
expect class SocialAuthController @Inject constructor() {
    interface Callback {
        fun onSuccess(idToken: String, provider: SocialProvider)
        fun onError(error: DomainError)
        fun onCancel()
    }
    
    enum class SocialProvider { GOOGLE, APPLE }
    
    fun signIn(provider: SocialProvider, callback: Callback)
    fun signOut(provider: SocialProvider)
    fun revokeAccess(provider: SocialProvider)
    fun isSignedIn(provider: SocialProvider): Boolean
}
```

---

## 3.4 Android — Google Sign-In

### `androidMain/core/auth/SocialAuthController.android.kt`
```kotlin
actual class SocialAuthController @Inject constructor(
    private val context: Context,
) {
    private val googleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(BuildConfig.GOOGLE_CLIENT_ID) // from gradle.properties
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }
    
    private var pendingCallback: Callback? = null
    
    actual fun signIn(provider: SocialProvider, callback: Callback) {
        when (provider) {
            SocialProvider.GOOGLE -> {
                pendingCallback = callback
                val intent = googleSignInClient.signInIntent
                // Use ActivityResultContracts in Compose
                SocialSignInActivity.launch(context, intent)
            }
            SocialProvider.APPLE -> callback.onError(DomainError.Unsupported("Apple Sign-In not available on Android"))
        }
    }
    
    actual fun signOut(provider: SocialProvider) {
        when (provider) {
            SocialProvider.GOOGLE -> googleSignInClient.signOut()
        }
    }
    
    actual fun revokeAccess(provider: SocialProvider) {
        when (provider) {
            SocialProvider.GOOGLE -> googleSignInClient.revokeAccess()
        }
    }
    
    actual fun isSignedIn(provider: SocialProvider): Boolean = when (provider) {
        SocialProvider.GOOGLE -> GoogleSignIn.getLastSignedInAccount(context) != null
    }
    
    fun handleResult(result: GoogleSignInResult) {
        pendingCallback?.let { callback ->
            try {
                val account = result.getSignInAccount()
                val idToken = account?.idToken ?: throw DomainError.Auth("No ID token")
                callback.onSuccess(idToken, SocialProvider.GOOGLE)
            } catch (e: ApiException) {
                callback.onError(DomainError.Auth(e.message ?: "Sign in failed"))
            } catch (e: Exception) {
                callback.onError(DomainError.Unknown(e))
            }
            pendingCallback = null
        }
    }
}
```

### `androidMain/presentation/auth/social/SocialSignInActivity.kt`
```kotlin
class SocialSignInActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtras(intent.extras)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
        finish()
    }
    
    companion object {
        fun launch(context: Context, signInIntent: Intent) {
            context.startActivity(Intent(context, SocialSignInActivity::class.java)
                .putExtra("sign_in_intent", signInIntent)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
```

### `androidMain/AndroidManifest.xml`
```xml
<activity
    android:name=".presentation.auth.social.SocialSignInActivity"
    android:exported="false"
    android:theme="@style/Theme.Transparent" />
```

### Compose Button: `androidMain/presentation/auth/social/GoogleSignInButton.kt`
```kotlin
@Composable
fun GoogleSignInButton(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val signInResult = Auth.GoogleSignInApi.getSignInResultFromIntent(data)
        SocialAuthControllerHolder.instance?.handleResult(signInResult)
        // Controller will callback to onResult/onError via ViewModel
    }
    
    Button(
        onClick = {
            val client = GoogleSignIn.getClient(context, GoogleSignInOptions.Builder(...).build())
            launcher.launch(client.signInIntent)
        },
        modifier = modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.padding(vertical = Tokens.Spacing.SM, horizontal = Tokens.Spacing.MD),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(id = Res.drawable.ic_google), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
            Text("Continue with Google", style = MaterialTheme.typography.labelLarge)
        }
    }
}
```

---

## 3.5 iOS — Sign in with Apple

### `iosMain/core/auth/SocialAuthController.ios.kt`
```kotlin
actual class SocialAuthController @Inject constructor() {
    private var pendingCallback: Callback? = null
    
    actual fun signIn(provider: SocialProvider, callback: Callback) {
        when (provider) {
            SocialProvider.APPLE -> {
                pendingCallback = callback
                performAppleSignIn()
            }
            SocialProvider.GOOGLE -> callback.onError(DomainError.Unsupported("Google Sign-In not available on iOS"))
        }
    }
    
    private fun performAppleSignIn() {
        // Called via Swift interop
        AppleSignInBridge.signIn { result ->
            when (result) {
                is AppleSignInResult.Success -> pendingCallback?.onSuccess(result.idToken, SocialProvider.APPLE)
                is AppleSignInResult.Cancelled -> pendingCallback?.onCancel()
                is AppleSignInResult.Error -> pendingCallback?.onError(DomainError.Auth(result.message))
            }
            pendingCallback = null
        }
    }
    
    actual fun signOut(provider: SocialProvider) { /* Apple doesn't require explicit sign out */ }
    actual fun revokeAccess(provider: SocialProvider) { /* Call ASAuthorizationAppleIDProvider.revokeToken */ }
    actual fun isSignedIn(provider: SocialProvider): Boolean = false // Check keychain for credential state
}
```

### `iosApp/iosApp/AppleSignInBridge.swift`
```swift
import AuthenticationServices

@objc class AppleSignInBridge: NSObject, ASAuthorizationControllerDelegate {
    typealias Callback = (AppleSignInResult) -> Void
    private static var completion: Callback?
    
    @objc static func signIn(completion: @escaping Callback) {
        self.completion = completion
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]
        let controller = ASAuthorizationController(authorizationRequests: [request])
        controller.delegate = AppleSignInBridge()
        controller.performRequests()
    }
    
    func authorizationController(controller: ASAuthorizationController, didCompleteWithAuthorization authorization: ASAuthorization) {
        if let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
           let identityToken = credential.identityToken,
           let tokenString = String(data: identityToken, encoding: .utf8) {
            completion?(.success(idToken: tokenString))
        } else {
            completion?(.error("No identity token"))
        }
    }
    
    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: Error) {
        let nsError = error as NSError
        if nsError.code == ASAuthorizationError.canceled.rawValue {
            completion?(.cancelled)
        } else {
            completion?(.error(error.localizedDescription))
        }
    }
}

enum AppleSignInResult {
    case success(idToken: String)
    case cancelled
    case error(String)
}
```

### `iosMain/core/auth/AppleSignInBridge.kt` (SKIE-generated or manual)
```kotlin
@ObjCName("AppleSignInBridge")
@OptIn(ExperimentalForeignApi::class)
object AppleSignInBridge {
    @JvmStatic
    fun signIn(callback: (AppleSignInResult) -> Unit) {
        // SKIE will bridge the Swift closure
    }
}

sealed interface AppleSignInResult {
    data class Success(val idToken: String) : AppleSignInResult
    object Cancelled : AppleSignInResult
    data class Error(val message: String) : AppleSignInResult
}
```

### Compose Button: `iosMain/presentation/auth/social/AppleSignInButton.kt`
```kotlin
@Composable
fun AppleSignInButton(
    onResult: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = { SocialAuthControllerHolder.instance?.signIn(SocialProvider.APPLE) { result ->
            when (result) {
                is SocialAuthController.Result.Success -> onResult(result.idToken)
                is SocialAuthController.Result.Error -> onError(result.error.message)
                is SocialAuthController.Result.Cancel -> onError("Cancelled")
            }
        }},
        modifier = modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.onSurface,
            contentColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Row(
            modifier = Modifier.padding(vertical = Tokens.Spacing.SM, horizontal = Tokens.Spacing.MD),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Spacing.SM),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(id = Res.drawable.ic_apple), contentDescription = null, tint = MaterialTheme.colorScheme.surface)
            Text("Continue with Apple", style = MaterialTheme.typography.labelLarge)
        }
    }
}
```

---

## 3.6 Presentation Layer

### `presentation/auth/social/SocialLoginViewModel.kt`
```kotlin
@HiltViewModel
class SocialLoginViewModel @Inject constructor(
    private val googleLogin: SocialLoginUseCase,
    private val appleLogin: SocialLoginUseCase,
    private val socialAuthController: SocialAuthController,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {
    
    private val _events = MutableSharedFlow<SocialLoginEvent>()
    val events: SharedFlow<SocialLoginEvent> = _events
    
    fun signInWithGoogle() {
        viewModelScope.launch(dispatcherProvider.io) {
            socialAuthController.signIn(SocialProvider.GOOGLE) { result ->
                when (result) {
                    is SocialAuthController.Result.Success -> handleResult(SocialProvider.GOOGLE, result.idToken)
                    is SocialAuthController.Result.Error -> _events.tryEmit(SocialLoginEvent.Error(result.error.userMessage))
                    is SocialAuthController.Result.Cancel -> Unit
                }
            }
        }
    }
    
    fun signInWithApple() { /* similar */ }
    
    private suspend fun handleResult(provider: SocialProvider, idToken: String) {
        val result = when (provider) {
            SocialProvider.GOOGLE -> googleLogin(provider, idToken)
            SocialProvider.APPLE -> appleLogin(provider, idToken)
        }
        
        when (result) {
            is Result.Success -> _events.tryEmit(SocialLoginEvent.Success(result.value.second))
            is Result.Failure -> _events.tryEmit(SocialLoginEvent.Error(result.exception.userMessage))
        }
    }
}
```

### `presentation/auth/login/LoginScreen.kt` (updated)
```kotlin
@Composable
fun LoginScreen(
    viewModel: LoginViewModel = hiltViewModel(),
    socialViewModel: SocialLoginViewModel = hiltViewModel(),
    onLoginSuccess: (User) -> Unit,
) {
    // ... existing form ...
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Tokens.Spacing.LG),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ... email/password form ...
        
        DividerWithText(text = "Or continue with")
        
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GoogleSignInButton(
                onResult = { socialViewModel.onGoogleResult(it) },
                onError = { socialViewModel.onError(it) },
            )
            
            Spacer(modifier = Modifier.height(Tokens.Spacing.SM))
            
            AppleSignInButton(
                onResult = { socialViewModel.onAppleResult(it) },
                onError = { socialViewModel.onError(it) },
            )
        }
    }
    
    // Observe social events
    LaunchedEffect(socialViewModel.events) {
        socialViewModel.events.collect { event ->
            when (event) {
                is SocialLoginEvent.Success -> onLoginSuccess(event.user)
                is SocialLoginEvent.Error -> { /* show snackbar */ }
            }
        }
    }
}
```

---

## 3.7 Koin Wiring

```kotlin
// di/PlatformModule.kt (androidMain)
val platformModule = module {
    single<SocialAuthController> { SocialAuthController(androidContext()) }
    single { GoogleSignInClientProvider(androidContext()) }
}

// di/PlatformModule.kt (iosMain)
val platformModule = module {
    single<SocialAuthController> { SocialAuthController() }
}
```

---

## 3.8 Backend Requirements

| Endpoint | Method | Body | Response |
|----------|--------|------|----------|
| `/auth/social` | POST | `{ provider, idToken }` | `SocialLoginResponse` |
| `/auth/link` | POST | `{ provider, idToken }` | `204` |
| `/auth/unlink/{provider}` | DELETE | - | `204` |

**Server must:**
1. Verify Google ID token (aud = your client ID, iss = accounts.google.com)
2. Verify Apple ID token (aud = your client ID, iss = appleid.apple.com)
3. Find or create user by email
4. Return standard `AuthToken` + `User` + `isNewUser` flag

---

## 3.9 Testing

```kotlin
// commonTest/domain/usecase/SocialLoginUseCaseTest.kt
class SocialLoginUseCaseTest {
    private val repo = mockk<AuthRepository>(relaxed = true)
    private val useCase = SocialLoginUseCase(repo, TestDispatcherProvider())
    
    @Test
    fun `google login success`() = runTest {
        coEvery { repo.socialLogin(SocialAuthProvider.GOOGLE, "valid_token") } returns Result.success(AuthToken(...))
        val result = useCase(SocialAuthProvider.GOOGLE, "valid_token")
        assertTrue(result.isSuccess)
    }
}
```

---

## 3.10 Verification Checklist

- [ ] Google Sign-In works on Android (debug + release SHA-1 in Firebase)
- [ ] Apple Sign-In works on iOS (capability enabled, team ID configured)
- [ ] Both return valid ID tokens accepted by backend
- [ ] New user → account created, `isNewUser = true` → onboarding flow
- [ ] Existing user → logged in, tokens stored, home screen
- [ ] Link account works (settings → link Google/Apple)
- [ ] Unlink account works
- [ ] Error states: cancelled, network error, invalid token
- [ ] `detekt` + `ktlintCheck` pass

---

## Next Phase

→ **[Phase 4: Offline-First Data](./PHASE_4_OFFLINE_DATA.md)** — SQLDelight, local cache, background sync