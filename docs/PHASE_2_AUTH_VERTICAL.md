# Phase 2 — Auth Vertical Slice

> **Goal:** End-to-end login flow: UI → ViewModel → UseCase → Repository → Ktor API → Secure token storage → Auth state → Navigation.

---

## 2.1 Domain Layer

### Files

| File | Purpose |
|------|---------|
| `domain/model/AuthToken.kt` | Access + refresh token pair |
| `domain/model/AuthState.kt` | Sealed UI state (Unauthenticated, Authenticated, Loading) |
| `domain/model/User.kt` | Domain user entity |
| `domain/repository/AuthRepository.kt` | Interface |
| `domain/usecase/LoginUseCase.kt` | Email/password login |
| `domain/usecase/LogoutUseCase.kt` | Clear tokens, revoke server-side |
| `domain/usecase/RefreshTokenUseCase.kt` | Silent token refresh |
| `domain/usecase/GetCurrentUserUseCase.kt` | Fetch profile after login |

```kotlin
// domain/model/AuthToken.kt
@Serializable data class AuthToken(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long, // seconds
    val tokenType: String = "Bearer",
) {
    val isExpired: Boolean get() = (System.currentTimeMillis() / 1000) >= (issuedAt + expiresIn - 60)
    private val issuedAt: Long = System.currentTimeMillis() / 1000
}
```

```kotlin
// domain/model/AuthState.kt
sealed interface AuthState {
    data class Authenticated(val user: User, val token: AuthToken) : AuthState
    data object Unauthenticated : AuthState
    data class Loading(val message: String? = null) : AuthState
    data class Error(val error: DomainError) : AuthState
}
```

```kotlin
// domain/model/User.kt
@Serializable data class User(
    val id: String,
    val email: String,
    val name: String,
    val avatarUrl: String?,
    val roles: List<String>,
    val createdAt: Instant,
)
```

```kotlin
// domain/repository/AuthRepository.kt
interface AuthRepository {
    suspend fun login(email: String, password: String): Result<AuthToken>
    suspend fun logout(): Result<Unit>
    suspend fun refreshToken(): Result<AuthToken>
    suspend fun getCurrentUser(): Result<User>
    val authState: StateFlow<AuthState>
}
```

```kotlin
// domain/usecase/LoginUseCase.kt
class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val dispatcherProvider: DispatcherProvider,
) {
    operator fun invoke(email: String, password: String): Result<AuthToken> =
        dispatcherProvider.io.safeResult { authRepository.login(email, password) }
}
```

---

## 2.2 Data Layer

### Files

| File | Purpose |
|------|---------|
| `data/auth/remote/AuthApi.kt` | Ktor interface |
| `data/auth/remote/dto/*.kt` | Request/Response DTOs |
| `data/auth/remote/mapper/AuthMapper.kt` | DTO ↔ Domain |
| `data/auth/local/TokenStorage.kt` | SecureStorage wrapper |
| `data/auth/repository/AuthRepositoryImpl.kt` | Implements interface |

```kotlin
// data/auth/remote/AuthApi.kt
interface AuthApi {
    @POST("/auth/login")
    suspend fun login(@Body request: LoginRequest): HttpResponse<LoginResponse>

    @POST("/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): HttpResponse<LoginResponse>

    @POST("/auth/logout")
    suspend fun logout(): HttpResponse<Unit>

    @GET("/users/me")
    suspend fun getCurrentUser(): HttpResponse<UserResponse>
}
```

```kotlin
// data/auth/remote/dto/AuthDtos.kt
@Serializable data class LoginRequest(val email: String, val password: String)
@Serializable data class RefreshRequest(val refreshToken: String)

@Serializable data class LoginResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val tokenType: String,
    val user: UserResponse,
)

@Serializable data class UserResponse(
    val id: String,
    val email: String,
    val name: String,
    val avatarUrl: String?,
    val roles: List<String>,
    val createdAt: String, // ISO8601
)
```

```kotlin
// data/auth/remote/mapper/AuthMapper.kt
object AuthMapper {
    fun toDomain(response: LoginResponse): Pair<AuthToken, User> =
        AuthToken(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            expiresIn = response.expiresIn,
            tokenType = response.tokenType,
        ) to response.user.toDomain()

    fun UserResponse.toDomain(): User = User(
        id = id,
        email = email,
        name = name,
        avatarUrl = avatarUrl,
        roles = roles,
        createdAt = Instant.parse(createdAt),
    )
}
```

```kotlin
// data/auth/local/TokenStorage.kt
class TokenStorage @Inject constructor(
    private val secureStorage: SecureStorage,
) {
    companion object {
        const val ACCESS_TOKEN = "auth_access_token"
        const val REFRESH_TOKEN = "auth_refresh_token"
    }

    suspend fun save(token: AuthToken) {
        secureStorage.put(ACCESS_TOKEN, token.accessToken)
        secureStorage.put(REFRESH_TOKEN, token.refreshToken)
    }

    suspend fun getAccessToken(): String? = secureStorage.get(ACCESS_TOKEN)
    suspend fun getRefreshToken(): String? = secureStorage.get(REFRESH_TOKEN)
    suspend fun clear() {
        secureStorage.delete(ACCESS_TOKEN)
        secureStorage.delete(REFRESH_TOKEN)
    }
}
```

```kotlin
// data/auth/repository/AuthRepositoryImpl.kt
class AuthRepositoryImpl @Inject constructor(
    private val api: AuthApi,
    private val tokenStorage: TokenStorage,
    private val dispatcherProvider: DispatcherProvider,
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    override val authState: StateFlow<AuthState> = _authState

    init { checkAuthState() }

    private suspend fun checkAuthState() {
        val access = tokenStorage.getAccessToken()
        val refresh = tokenStorage.getRefreshToken()
        if (access != null && refresh != null) {
            val result = refreshToken()
            if (result.isSuccess) {
                getCurrentUser().onSuccess { user ->
                    _authState.value = AuthState.Authenticated(user, result.getOrThrow())
                }
            } else {
                tokenStorage.clear()
                _authState.value = AuthState.Unauthenticated
            }
        } else {
            _authState.value = AuthState.Unauthenticated
        }
    }

    override suspend fun login(email: String, password: String): Result<AuthToken> =
        dispatcherProvider.io.safeResult {
            val response = api.login(LoginRequest(email, password))
            response.takeBodyOrThrow()
                .let(AuthMapper::toDomain)
                .also { (token, user) ->
                    tokenStorage.save(token)
                    _authState.value = AuthState.Authenticated(user, token)
                }
                .first
        }

    override suspend fun refreshToken(): Result<AuthToken> =
        dispatcherProvider.io.safeResult {
            val refresh = tokenStorage.getRefreshToken() ?: return@safeResult Failure(DomainError.Auth("No refresh token"))
            val response = api.refresh(RefreshRequest(refresh))
            response.takeBodyOrThrow()
                .let(AuthMapper::toDomain)
                .also { (token, _) -> tokenStorage.save(token) }
                .first
        }

    override suspend fun logout(): Result<Unit> =
        dispatcherProvider.io.safeResult {
            api.logout()
            tokenStorage.clear()
            _authState.value = AuthState.Unauthenticated
        }

    override suspend fun getCurrentUser(): Result<User> =
        dispatcherProvider.io.safeResult {
            api.getCurrentUser().takeBodyOrThrow().toDomain()
        }
}
```

---

## 2.3 Presentation Layer

### Files

| File | Purpose |
|------|---------|
| `presentation/auth/login/LoginScreen.kt` | Compose UI |
| `presentation/auth/login/LoginViewModel.kt` | State + events |
| `presentation/auth/login/LoginUiState.kt` | UiState + UiEvent |

```kotlin
// presentation/auth/login/LoginUiState.kt
sealed interface LoginUiState {
    data class Form(
        val email: String = "",
        val password: String = "",
        val emailError: String? = null,
        val passwordError: String? = null,
        val isLoading: Boolean = false,
        val isValid: Boolean = false,
    ) : LoginUiState

    data class Success(val user: User) : LoginUiState
    data class Error(val message: String) : LoginUiState
}

sealed interface LoginEvent {
    data class OnEmailChange(val email: String) : LoginEvent
    data class OnPasswordChange(val password: String) : LoginEvent
    data class OnLoginClick : LoginEvent
    data class OnNavigateToRegister : LoginEvent
    data class OnNavigateToForgotPassword : LoginEvent
}
```

```kotlin
// presentation/auth/login/LoginViewModel.kt
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val dispatcherProvider: DispatcherProvider,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Form())
    val uiState: StateFlow<LoginUiState> = _uiState

    private val _events = MutableSharedFlow<LoginEvent>()
    val events: SharedFlow<LoginEvent> = _events

    fun onEvent(event: LoginEvent) = when (event) {
        is LoginEvent.OnEmailChange -> updateForm { it.copy(email = event.email) }
        is LoginEvent.OnPasswordChange -> updateForm { it.copy(password = event.password) }
        is LoginEvent.OnLoginClick -> login()
        is LoginEvent.OnNavigateToRegister -> _events.emit(event)
        is LoginEvent.OnNavigateToForgotPassword -> _events.emit(event)
    }

    private fun updateForm(reducer: LoginUiState.Form.() -> LoginUiState.Form) {
        _uiState.update { state ->
            val form = (state as? LoginUiState.Form) ?: return@update state
            form.reducer().also { it.isValid = it.email.contains("@") && it.password.length >= 8 }
        }
    }

    private fun login() {
        _uiState.update { (it as? LoginUiState.Form)?.copy(isLoading = true) ?: it }
        viewModelScope.launch(dispatcherProvider.io) {
            val result = loginUseCase(
                (_uiState.value as LoginUiState.Form).email,
                (_uiState.value as LoginUiState.Form).password,
            )
            _uiState.update {
                when (result) {
                    is Result.Success -> LoginUiState.Success(result.value.second)
                    is Result.Failure -> LoginUiState.Error(result.exception.userMessage)
                }
            }
        }
    }
}
```

```kotlin
// presentation/auth/login/LoginScreen.kt
@Composable
fun LoginScreen(
    viewModel: LoginViewModel = hiltViewModel(),
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onLoginSuccess: (User) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.events) {
        viewModel.events.collect { event ->
            when (event) {
                is LoginEvent.OnNavigateToRegister -> onNavigateToRegister()
                is LoginEvent.OnNavigateToForgotPassword -> onNavigateToForgotPassword()
            }
        }
    }

    when (uiState) {
        is LoginUiState.Form -> LoginForm(form = uiState, onEvent = viewModel::onEvent)
        is LoginUiState.Success -> {
            LaunchedEffect(uiState) { onLoginSuccess(uiState.user) }
            Box(modifier = Modifier.fillMaxSize()) { CircularProgressIndicator() }
        }
        is LoginUiState.Error -> ErrorScreen(message = uiState.message, onRetry = { viewModel.onEvent(LoginEvent.OnLoginClick) })
    }
}
```

---

## 2.4 Koin Wiring (Update Modules)

```kotlin
// di/RepositoryModule.kt
val repositoryModule = module {
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get()) }
    single<TokenStorage> { TokenStorage(get()) }
    single<AuthApi> { HttpClientFactory(get(), get()).create().createAuthApi() }
}

// di/UseCaseModule.kt
val useCaseModule = module {
    factory { LoginUseCase(get(), get()) }
    factory { LogoutUseCase(get()) }
    factory { RefreshTokenUseCase(get()) }
    factory { GetCurrentUserUseCase(get()) }
}

// di/ViewModelModule.kt
val viewModelModule = module {
    viewModel { LoginViewModel(get(), get(), get()) }
}
```

---

## 2.5 Navigation Integration

```kotlin
// core/ui/navigation/NavGraph.kt (updated)
@Composable
fun AppNavHost(navController: Navigator<Destination> = rememberNavigator()) {
    NavHost(navController, startDestination = Destination.Splash) {
        composable<Destination.Splash> { SplashScreen(onAuthChecked = { navController.push(Destination.Login) }) }
        composable<Destination.Login> {
            LoginScreen(
                onNavigateToRegister = { navController.push(Destination.Register) },
                onNavigateToForgotPassword = { navController.push(Destination.ForgotPassword) },
                onLoginSuccess = { user -> navController.replace(Destination.Home) },
            )
        }
        composable<Destination.Home> { HomeScreen() }
        composable<Destination.Profile> { ProfileScreen(userId = it.userId) }
    }
}
```

---

## 2.6 Tests (commonTest)

```kotlin
// domain/usecase/LoginUseCaseTest.kt
class LoginUseCaseTest {
    private val repo = mockk<AuthRepository>(relaxed = true)
    private val dispatcher = TestDispatcherProvider()
    private val useCase = LoginUseCase(repo, dispatcher)

    @Test
    fun `login success returns token`() = runTest {
        coEvery { repo.login("test@test.com", "password") } returns Result.success(AuthToken(...))
        val result = useCase("test@test.com", "password")
        assertTrue(result.isSuccess)
    }
}

// presentation/auth/login/LoginViewModelTest.kt
class LoginViewModelTest {
    private val loginUseCase = mockk<LoginUseCase>(relaxed = true)
    private val dispatcher = TestDispatcherProvider()
    private val vm = LoginViewModel(loginUseCase, dispatcher, SavedStateHandle())

    @Test
    fun `email change updates form`() = runTest {
        vm.onEvent(LoginEvent.OnEmailChange("test@test.com"))
        val state = vm.uiState.first()
        (state as LoginUiState.Form).email shouldBe "test@test.com"
    }
}
```

---

## 2.7 Verification Checklist

- [ ] Login screen renders on Android & iOS
- [ ] Valid credentials → token stored in SecureStorage → Home screen
- [ ] Invalid credentials → inline error message
- [ ] Token refresh works silently on 401
- [ ] Logout clears tokens + navigates to Login
- [ ] App restart with valid token → auto-login to Home
- [ ] All UseCase / ViewModel tests pass in `commonTest`
- [ ] `detekt` + `ktlintCheck` pass

---

## Next Phase

→ **[Phase 3: Social Login](./PHASE_3_SOCIAL_LOGIN.md)** — Google Sign-In (Android) + Apple Sign-In (iOS)