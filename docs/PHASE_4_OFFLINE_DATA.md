# Phase 4 — Offline-First Data Layer (SQLDelight)

> **Goal:** Local-first architecture where UI always reads from local DB; network refreshes in background.

---

## 4.1 Architecture Overview

```
┌─────────────────────────────────────────────────────────────────────┐
│                         PRESENTATION                                │
│  ViewModel → StateFlow<UiState> ← Repository (single source)       │
└─────────────────────────────────┬───────────────────────────────────┘
                                  │
                                  ▼
┌─────────────────────────────────────────────────────────────────────┐
│                          DOMAIN                                     │
│  UserRepository (interface)                                        │
│  User (entity)                                                     │
└─────────────────────────────────┬───────────────────────────────────┘
                                  │ implements
                                  ▼
┌─────────────────────────────────────────────────────────────────────┐
│                          DATA                                       │
│  ┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐ │
│  │  UserRepository │    │  UserRemoteDS   │    │  UserLocalDS    │ │
│  │    Impl         │───▶│  (Ktor API)     │    │  (SQLDelight)   │ │
│  └────────┬────────┘    └─────────────────┘    └────────┬────────┘ │
│           │                                            │           │
│           ▼                                            ▼           │
│    ┌─────────────────────────────────────────────────────────────┐ │
│    │              SyncEngine (background)                        │ │
│    │  - Poll / WebSocket → remote changes → local DB             │ │
│    │  - Optimistic writes → local DB → background sync           │ │
│    └─────────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────────┘
```

---

## 4.2 SQLDelight Setup

### `gradle/libs.versions.toml` (add)
```toml
sqldelight = "2.1.0"
sqldelight-runtime = { module = "com.squareup.sqldelight:runtime", version.ref = "sqldelight" }
sqldelight-android = { module = "com.squareup.sqldelight:android-driver", version.ref = "sqldelight" }
sqldelight-native = { module = "com.squareup.sqldelight:native-driver", version.ref = "sqldelight" }
sqldelight-gradle = { module = "com.squareup.sqldelight:gradle-plugin", version.ref = "sqldelight" }
```

### `shared/build.gradle.kts` (add)
```kotlin
plugins {
    alias(libs.plugins.sqldelight)
}

sqldelight {
    databases {
        create("AppDatabase") {
            packageName.set("com.ikou.data.database")
        }
    }
}
```

---

## 4.3 Schema Definition

### `shared/src/commonMain/sqldelight/com/ikou/data/database/AppDatabase.sq`
```sql
CREATE TABLE UserEntity (
    id TEXT NOT NULL PRIMARY KEY,
    email TEXT NOT NULL,
    name TEXT NOT NULL,
    avatar_url TEXT,
    roles TEXT NOT NULL, -- JSON array
    created_at INTEGER NOT NULL, -- epoch millis
    updated_at INTEGER NOT NULL,
    is_synced INTEGER NOT NULL DEFAULT 1 -- 1 = synced, 0 = dirty
);

CREATE TABLE AuthTokenEntity (
    id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
    access_token TEXT NOT NULL,
    refresh_token TEXT NOT NULL,
    expires_at INTEGER NOT NULL, -- epoch millis
    token_type TEXT NOT NULL,
    created_at INTEGER NOT NULL DEFAULT (strftime('%s', 'now') * 1000)
);

CREATE TABLE SyncMetadataEntity (
    key TEXT NOT NULL PRIMARY KEY,
    value TEXT NOT NULL,
    updated_at INTEGER NOT NULL
);

-- Indexes
CREATE INDEX idx_user_email ON UserEntity(email);
CREATE INDEX idx_user_synced ON UserEntity(is_synced);
```

---

## 4.4 Generated DAOs (auto-generated, but you call them)

```kotlin
// data/database/dao/UserDao.kt (generated interface)
interface UserDao {
    suspend fun insert(user: UserEntity): Long
    suspend fun update(user: UserEntity): Int
    suspend fun delete(id: String): Int
    suspend fun findById(id: String): UserEntity?
    fun observeById(id: String): Flow<UserEntity?>
    suspend fun findAll(): List<UserEntity>
    fun observeAll(): Flow<List<UserEntity>>
    suspend fun markSynced(id: String): Int
    suspend fun markDirty(id: String): Int
    suspend fun findDirty(): List<UserEntity>
}
```

---

## 4.5 Local Data Source

```kotlin
// data/user/local/UserLocalDataSource.kt
class UserLocalDataSource @Inject constructor(
    private val db: AppDatabase,
) {
    private val userDao = db.userDao

    suspend fun saveUser(user: User) {
        val entity = user.toEntity()
        userDao.insert(entity).also { if (it == -1L) userDao.update(entity) }
    }

    suspend fun getUser(id: String): User? = userDao.findById(id)?.toDomain()

    fun observeUser(id: String): Flow<User?> = userDao.observeById(id).map { it?.toDomain() }

    suspend fun getAllUsers(): List<User> = userDao.findAll().map { it.toDomain() }

    fun observeAllUsers(): Flow<List<User>> = userDao.observeAll().map { it.map { it.toDomain() } }

    suspend fun markSynced(id: String) = userDao.markSynced(id)
    suspend fun markDirty(id: String) = userDao.markDirty(id)
    suspend fun getDirtyUsers(): List<User> = userDao.findDirty().map { it.toDomain() }
}
```

```kotlin
// data/user/local/mapper/UserEntityMapper.kt
fun User.toEntity(): UserEntity = UserEntity(
    id = id,
    email = email,
    name = name,
    avatarUrl = avatarUrl,
    roles = roles.jsonEncode(),
    createdAt = createdAt.toEpochMilli(),
    updatedAt = Instant.now().toEpochMilli(),
    isSynced = 1,
)

fun UserEntity.toDomain(): User = User(
    id = id,
    email = email,
    name = name,
    avatarUrl = avatarUrl,
    roles = roles.jsonDecodeOrEmpty(),
    createdAt = Instant.ofEpochMilli(createdAt),
)
```

---

## 4.6 Remote Data Source

```kotlin
// data/user/remote/UserRemoteDataSource.kt
class UserRemoteDataSource @Inject constructor(
    private val api: UserApi,
    private val dispatcherProvider: DispatcherProvider,
) {
    suspend fun fetchUser(id: String): Result<User> = dispatcherProvider.io.safeResult {
        api.getUser(id).takeBodyOrThrow().toDomain()
    }

    suspend fun fetchAllUsers(): Result<List<User>> = dispatcherProvider.io.safeResult {
        api.getUsers().takeBodyOrThrow().map { it.toDomain() }
    }

    suspend fun updateUser(user: User): Result<User> = dispatcherProvider.io.safeResult {
        api.updateUser(user.id, user.toUpdateRequest()).takeBodyOrThrow().toDomain()
    }
}
```

---

## 4.7 Repository Implementation (The Key Piece)

```kotlin
// data/user/repository/UserRepositoryImpl.kt
class UserRepositoryImpl @Inject constructor(
    private val local: UserLocalDataSource,
    private val remote: UserRemoteDataSource,
    private val syncEngine: SyncEngine,
    private val dispatcherProvider: DispatcherProvider,
) : UserRepository {

    override fun observeUser(id: String): Flow<User?> = local.observeUser(id)

    override suspend fun getUser(id: String): Result<User> = dispatcherProvider.io.safeResult {
        // 1. Try local first (instant)
        val localUser = local.getUser(id)
        if (localUser != null) {
            // 2. Trigger background refresh
            dispatcherProvider.io.launch { refreshUser(id) }
            localUser
        } else {
            // 3. No local data → fetch from network
            fetchAndSaveUser(id)
        }
    }

    override suspend fun getAllUsers(): Result<List<User>> = dispatcherProvider.io.safeResult {
        val local = local.getAllUsers()
        if (local.isNotEmpty()) {
            dispatcherProvider.io.launch { syncEngine.syncAllUsers() }
            local
        } else {
            fetchAndSaveAllUsers()
        }
    }

    override suspend fun updateUser(user: User): Result<User> = dispatcherProvider.io.safeResult {
        // Optimistic update: write locally immediately
        local.saveUser(user.copy(updatedAt = Instant.now()))
        local.markDirty(user.id)
        
        // Background sync
        dispatcherProvider.io.launch { syncEngine.syncUser(user.id) }
        
        user
    }

    private suspend fun fetchAndSaveUser(id: String): User {
        val user = remote.fetchUser(id).getOrThrow()
        local.saveUser(user)
        user
    }

    private suspend fun fetchAndSaveAllUsers(): List<User> {
        val users = remote.fetchAllUsers().getOrThrow()
        users.forEach { local.saveUser(it) }
        users
    }

    private suspend fun refreshUser(id: String) {
        remote.fetchUser(id).onSuccess { user ->
            local.saveUser(user)
            local.markSynced(id)
        }.onFailure { /* keep local, mark dirty */ local.markDirty(id) }
    }
}
```

---

## 4.8 Sync Engine (Background Reconciliation)

```kotlin
// data/sync/SyncEngine.kt
class SyncEngine @Inject constructor(
    private val local: UserLocalDataSource,
    private val remote: UserRemoteDataSource,
    private val dispatcherProvider: DispatcherProvider,
) {
    private val scope = CoroutineScope(dispatcherProvider.io + SupervisorJob())

    fun syncAllUsers() = scope.launch {
        val dirty = local.getDirtyUsers()
        dirty.forEach { syncUser(it.id) }
    }

    fun syncUser(userId: String) = scope.launch {
        val localUser = local.getUser(userId) ?: return@launch
        val result = remote.updateUser(localUser)
        result.onSuccess { serverUser ->
            local.saveUser(serverUser)
            local.markSynced(userId)
        }.onFailure { local.markDirty(userId) }
    }

    // Periodic full sync (e.g., every 15 min or on connectivity change)
    fun startPeriodicSync(interval: Duration = 15.minutes) = scope.launch {
        while (true) {
            delay(interval)
            syncAllUsers()
        }
    }
}
```

---

## 4.9 Database Driver Setup (expect/actual)

### `commonMain/di/DatabaseModule.kt`
```kotlin
expect fun provideDatabaseDriver(): SqlDriver
```

### `androidMain/di/DatabaseModule.android.kt`
```kotlin
actual fun provideDatabaseDriver(): SqlDriver = AndroidSqliteDriver(
    AppDatabase.Schema,
    context = LocalContext.current.applicationContext,
    name = "ikou.db",
)
```

### `iosMain/di/DatabaseModule.ios.kt`
```kotlin
actual fun provideDatabaseDriver(): SqlDriver = NativeSqliteDriver(
    AppDatabase.Schema,
    "ikou.db",
)
```

### Koin Module
```kotlin
// di/DatabaseModule.kt
val databaseModule = module {
    single { AppDatabase(provideDatabaseDriver()) }
    single<SqlDriver> { provideDatabaseDriver() }
}
```

---

## 4.10 Migrations (Future-Proofing)

```sql
-- shared/src/commonMain/sqldelight/com/ikou/data/database/migrations/1_to_2.sqm
-- Add new column for push token
ALTER TABLE UserEntity ADD COLUMN push_token TEXT;
```

---

## 4.11 Testing

```kotlin
// commonTest/data/user/repository/UserRepositoryImplTest.kt
class UserRepositoryImplTest {
    private val local = mockk<UserLocalDataSource>(relaxed = true)
    private val remote = mockk<UserRemoteDataSource>(relaxed = true)
    private val syncEngine = mockk<SyncEngine>(relaxed = true)
    private val dispatcher = TestDispatcherProvider()
    private val repo = UserRepositoryImpl(local, remote, syncEngine, dispatcher)

    @Test
    fun `getUser returns local immediately then refreshes`() = runTest {
        coEvery { local.getUser("1") } returns User(id = "1", name = "Local")
        coEvery { remote.fetchUser("1") } returns Result.success(User(id = "1", name = "Remote"))
        
        val user = repo.getUser("1").getOrThrow()
        user.name shouldBe "Local" // Local returned first
        
        advanceUntilIdle() // Background refresh
        coVerify { local.saveUser(any()) } // Remote saved
    }
}
```

---

## 4.12 Verification Checklist

- [ ] `./gradlew :shared:generateAppDatabase` runs cleanly
- [ ] Android: `AppDatabase` builds, driver works on API 24+
- [ ] iOS: Native driver compiles, runs on Simulator + Device
- [ ] Local-first read: UI shows cached data instantly on cold start
- [ ] Background refresh updates UI via Flow within 100ms of network response
- [ ] Optimistic write: UI updates immediately, sync happens in background
- [ ] Conflict handling: server wins on refresh, local dirty flag preserved on failure
- [ ] `detekt` + `ktlintCheck` pass

---

## Next Phase

→ **[Phase 5: Realtime / WebSocket](./PHASE_5_REALTIME.md)** — Live updates via Ktor WebSocket, merge with local DB