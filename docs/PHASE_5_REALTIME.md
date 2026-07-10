# Phase 5 — Realtime / WebSocket

> **Goal:** Live updates via Ktor WebSocket → merge into local DB → UI reacts instantly via Flow.

---

## 5.1 Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                          PRESENTATION                                       │
│  observeUser(id) → Flow<User?> ←── merges ──← observeRealtimeEvents()      │
└────────────────────────────────────┬────────────────────────────────────────┘
                                     │
                                     ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                              DATA                                           │
│  ┌──────────────┐    ┌─────────────────┐    ┌────────────────────────────┐ │
│  │ Realtime     │───▶│ EventParser     │───▶│ UserLocalDataSource        │ │
│  │ Client       │    │ (DTO → Domain)  │    │ (DB upsert + notify Flow)  │ │
│  └──────┬───────┘    └─────────────────┘    └────────────────────────────┘ │
│         │                                                 ▲                 │
│         │              ┌─────────────────┐               │                 │
│         └─────────────▶│ Connection      │───────────────┘                 │
│                        │ Manager         │                                   │
│                        │ (reconnect,     │                                   │
│                        │  auth, backoff) │                                   │
│                        └─────────────────┘                                   │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 5.2 WebSocket Client (`core/network/realtime`)

### Files

| File | Purpose |
|------|---------|
| `RealtimeClient.kt` | High-level API: `connect()`, `events: Flow<RealtimeEvent>` |
| `ConnectionManager.kt` | Lifecycle, reconnection, backoff, auth |
| `WebSocketMessageParser.kt` | JSON → `RealtimeEvent` sealed class |
| `AuthTokenProvider.kt` | Supplies fresh access token for WS handshake |

```kotlin
// commonMain/core/network/realtime/RealtimeEvent.kt
@Serializable sealed interface RealtimeEvent {
    @Serializable data class UserUpdated(val user: UserResponse) : RealtimeEvent
    @Serializable data class UserDeleted(val userId: String) : RealtimeEvent
    @Serializable data class NotificationCreated(val notification: NotificationResponse) : RealtimeEvent
    @Serializable data class MessageReceived(val message: MessageResponse) : RealtimeEvent
    @Serializable data class PresenceChanged(val presence: PresenceResponse) : RealtimeEvent
    @Serializable data object Ping : RealtimeEvent
    @Serializable data class Error(val code: Int, val message: String) : RealtimeEvent
}
```

```kotlin
// commonMain/core/network/realtime/ConnectionManager.kt
class ConnectionManager @Inject constructor(
    private val httpClient: HttpClient,
    private val tokenProvider: AuthTokenProvider,
    private val dispatcherProvider: DispatcherProvider,
) {
    private var job: Job? = null
    private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 64, replay = 0)
    val events: SharedFlow<RealtimeEvent> = _events

    fun connect() {
        job?.cancel()
        job = dispatcherProvider.io.launch { runConnection() }
    }

    fun disconnect() { job?.cancel() }

    private suspend fun runConnection() {
        var backoff = 1.seconds
        while (true) {
            val token = tokenProvider.getAccessToken() ?: return
            val webSocketSession = httpClient.webSocket(
                method = HttpMethod.Get,
                url = "wss://api.ikou.app/ws",
                headers = { append("Authorization", "Bearer $token") }
            ) { incoming ->
                incoming.consumeAsFlow().collect { frame ->
                    when (frame) {
                        is Frame.Text -> parseAndEmit(frame.readText())
                        is Frame.Binary -> parseAndEmit(frame.readBytes().decodeToString())
                        is Frame.Close -> return@webSocketSession
                        is Frame.Pong -> Unit
                    }
                }
            }
            
            // Connected - reset backoff
            backoff = 1.seconds
            
            // Keep alive
            webSocketSession.send(Frame.Text("""{"type":"ping"}"""))
            delay(30.seconds)
        }
    }

    private fun parseAndEmit(text: String) {
        try {
            val event = Json.decodeFromString<RealtimeEvent>(text)
            _events.tryEmit(event)
        } catch (e: SerializationException) {
            // Log and ignore malformed
        }
    }
}
```

```kotlin
// commonMain/core/network/realtime/AuthTokenProvider.kt
interface AuthTokenProvider {
    suspend fun getAccessToken(): String?
}

class SecureStorageTokenProvider @Inject constructor(
    private val secureStorage: SecureStorage,
) : AuthTokenProvider {
    override suspend fun getAccessToken(): String? = secureStorage.get("auth_access_token")
}
```

---

## 5.3 Integration with Local DB

```kotlin
// data/user/local/UserLocalDataSource.kt (add)
class UserLocalDataSource @Inject constructor(
    private val db: AppDatabase,
) {
    // ... existing ...

    suspend fun applyRealtimeEvent(event: RealtimeEvent) = when (event) {
        is RealtimeEvent.UserUpdated -> saveUser(event.user.toDomain())
        is RealtimeEvent.UserDeleted -> delete(event.userId)
        else -> Unit
    }
}
```

```kotlin
// data/realtime/RealtimeSync.kt
class RealtimeSync @Inject constructor(
    private val connectionManager: ConnectionManager,
    private val localDataSource: UserLocalDataSource,
    private val dispatcherProvider: DispatcherProvider,
) {
    private val scope = CoroutineScope(dispatcherProvider.io + SupervisorJob())

    fun start() {
        scope.launch {
            connectionManager.events.collect { event ->
                localDataSource.applyRealtimeEvent(event)
            }
        }
        connectionManager.connect()
    }

    fun stop() {
        scope.cancel()
        connectionManager.disconnect()
    }
}
```

---

## 5.4 Repository Consumption

```kotlin
// data/user/repository/UserRepositoryImpl.kt (updated)
class UserRepositoryImpl @Inject constructor(
    private val local: UserLocalDataSource,
    private val remote: UserRemoteDataSource,
    private val syncEngine: SyncEngine,
    private val realtimeSync: RealtimeSync, // NEW
    private val dispatcherProvider: DispatcherProvider,
) : UserRepository {

    init {
        // Start realtime on repository creation (singleton)
        realtimeSync.start()
    }

    override fun observeUser(id: String): Flow<User?> = local.observeUser(id)
    // ... rest unchanged
}
```

---

## 5.5 Connection Lifecycle & Auth

```kotlin
// commonMain/core/network/realtime/ConnectionLifecycle.kt
class ConnectionLifecycle @Inject constructor(
    private val connectionManager: ConnectionManager,
    private val authRepository: AuthRepository,
) : LifecycleObserver {

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onStart() {
        authRepository.authState
            .filter { it is AuthState.Authenticated }
            .first()
            .collect { connectionManager.connect() }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onStop() {
        connectionManager.disconnect()
    }
}
```

**Note:** On iOS, WebSocket needs `NSAppTransportSecurity` config for non-localhost.

---

## 5.6 Server-Sent Events (SSE) Alternative

If WebSocket is problematic (proxies, corporate firewalls), Ktor supports SSE:

```kotlin
// commonMain/core/network/realtime/SseClient.kt
class SseClient @Inject constructor(
    private val httpClient: HttpClient,
    private val tokenProvider: AuthTokenProvider,
) {
    fun events(): Flow<RealtimeEvent> = callbackFlow {
        val token = tokenProvider.getAccessToken() ?: return@callbackFlow
        httpClient.get<HttpResponse> {
            url("https://api.ikou.app/events")
            headers { append("Authorization", "Bearer $token") }
            accept = ContentType.Text.EventStream
        }.bodyAsChannel().consumeEach { chunk ->
            chunk.readText().lines().forEach { line ->
                if (line.startsWith("data: ")) {
                    val json = line.substring(6)
                    try { offer(Json.decodeFromString<RealtimeEvent>(json)) } catch (e: Exception) { /* ignore */ }
                }
            }
        }
        awaitClose { /* cleanup */ }
    }
}
```

---

## 5.7 Testing

```kotlin
// commonTest/core/network/realtime/ConnectionManagerTest.kt
class ConnectionManagerTest {
    private val mockClient = mockk<HttpClient>(relaxed = true)
    private val mockToken = mockk<AuthTokenProvider>(relaxed = true)
    private val dispatcher = TestDispatcherProvider()
    private val manager = ConnectionManager(mockClient, mockToken, dispatcher)

    @Test
    fun `parses and emits events`() = runTest {
        coEvery { mockToken.getAccessToken() } returns "test-token"
        
        val wsSession = mockk<DefaultClientWebSocketSession>(relaxed = true)
        coEvery { mockClient.webSocket(any(), any(), any(), any()) } returns wsSession
        
        val frameFlow = mutableSharedFlow<Frame>()
        coEvery { wsSession.incoming } returns frameFlow.asFlow()
        
        manager.connect()
        
        // Emit a test frame
        frameFlow.tryEmit(Frame.Text("""{"type":"user.updated","user":{"id":"1","name":"Test"}}"""))
        
        val event = manager.events.first()
        assertTrue(event is RealtimeEvent.UserUpdated)
        assertEquals("Test", (event as RealtimeEvent.UserUpdated).user.name)
    }
}
```

---

## 5.8 Verification Checklist

- [ ] WebSocket connects on Android & iOS
- [ ] Auth token attached to handshake
- [ ] Reconnection with exponential backoff works (test: kill server, restart)
- [ ] `UserUpdated` event → local DB upsert → UI updates within 50ms
- [ ] `UserDeleted` event → local DB delete → UI removes item
- [ ] App background/foreground cycles handled correctly
- [ ] Token refresh mid-session: WS reconnects with new token
- [ ] `detekt` + `ktlintCheck` pass

---

## Next Phase

→ **[Phase 6: Push Notifications](./PHASE_6_PUSH_NOTIFICATIONS.md)** — FCM / APNs integration, deep links