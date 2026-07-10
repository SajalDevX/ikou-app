# Phase 6 — Push Notifications

> **Goal:** FCM (Android) + APNs (iOS) integration with deep linking, notification channels, and in-app handling.

---

## 6.1 Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                            PLATFORM SPECIFIC                                │
│  ┌─────────────────────────────┐         ┌─────────────────────────────┐   │
│  │ Android (FCM)               │         │ iOS (APNs)                  │   │
│  │ - FirebaseMessagingService  │         │ - AppDelegate / UNUser      │   │
│  │ - Notification Channels     │         │   NotificationCenter        │   │
│  │ - Data + Notification msgs  │         │ - Silent pushes (content-  │   │
│  │ - Auto-init token           │         │   available)                │   │
│  └──────────────┬──────────────┘         └──────────────┬──────────────┘   │
└─────────────────┼───────────────────────────────────────┼────────────────────┘
                  │                                       │
                  ▼                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                          SHARED (expect/actual)                             │
│  ┌──────────────────────────────────────────────────────────────────────┐   │
│  │ PushNotificationManager                                               │   │
│  │ - requestPermission()                                                 │   │
│  │ - getToken(): String?                                                 │   │
│  │ - onTokenRefresh: Flow<String>                                        │   │
│  │ - onNotificationOpened: Flow<NotificationPayload>                     │   │
│  │ - onNotificationReceived: Flow<NotificationPayload> (foreground)      │   │
│  └──────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                            APPLICATION LAYER                                │
│  ┌─────────────────────┐  ┌─────────────────────────────────────────────┐  │
│  │ NotificationPayload │  │ DeepLinkRouter                              │  │
│  │ - type: String      │  │ - parse(payload) → Destination              │  │
│  │ - title, body       │  │ - navigate(navController, destination)      │  │
│  │ - data: Map<String> │  └─────────────────────────────────────────────┘  │
│  └─────────────────────┘                                                │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 6.2 Shared Interface

### `commonMain/core/push/PushNotificationManager.kt`
```kotlin
@Serializable data class NotificationPayload(
    val type: String,
    val title: String,
    val body: String,
    val data: Map<String, String> = emptyMap(),
    val collapseKey: String? = null,
)

expect class PushNotificationManager {
    suspend fun requestPermission(): Boolean
    suspend fun getToken(): String?
    val tokenUpdates: MutableSharedFlow<String>
    val notificationOpened: MutableSharedFlow<NotificationPayload>
    val notificationReceived: MutableSharedFlow<NotificationPayload>
}
```

---

## 6.3 Android Implementation

### `androidMain/core/push/PushNotificationManager.android.kt`
```kotlin
actual class PushNotificationManager @Inject constructor(
    private val context: Context,
) {
    private val _tokenUpdates = MutableSharedFlow<String>(replay = 1)
    actual val tokenUpdates: MutableSharedFlow<String> = _tokenUpdates

    private val _notificationOpened = MutableSharedFlow<NotificationPayload>()
    actual val notificationOpened: MutableSharedFlow<NotificationPayload> = _notificationOpened

    private val _notificationReceived = MutableSharedFlow<NotificationPayload>()
    actual val notificationReceived: MutableSharedFlow<NotificationPayload> = _notificationReceived

    init {
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            _tokenUpdates.tryEmit(token)
        }
        
        // Channel creation (Android 8+)
        createNotificationChannels()
    }

    actual suspend fun requestPermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val result = NotificationManagerCompat.from(context)
                .areNotificationsEnabled()
            if (!result) {
                // Request via ActivityResultContracts.RequestPermission
            }
        }
        return true // Pre-TIRAMISU: granted at install
    }

    actual suspend fun getToken(): String? = FirebaseMessaging.getInstance().token.await()

    fun handleIntent(intent: Intent) {
        intent.extras?.let { bundle ->
            val payload = parsePayload(bundle)
            _notificationOpened.tryEmit(payload)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            listOf(
                NotificationChannel("default", "Default", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "General notifications" },
                NotificationChannel("messages", "Messages", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Chat messages"; setShowBadge(true) },
                NotificationChannel("alerts", "Alerts", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Critical alerts" },
            ).forEach { manager.createNotificationChannel(it) }
        }
    }

    private fun parsePayload(bundle: Bundle): NotificationPayload {
        val data = bundle.keySet().associateWith { bundle.getString(it) ?: "" }
        return NotificationPayload(
            type = data["type"] ?: "default",
            title = data["gcm.notification.title"] ?: data["title"] ?: "",
            body = data["gcm.notification.body"] ?: data["body"] ?: "",
            data = data.filterKeys { it !in setOf("type", "gcm.notification.title", "gcm.notification.body", "google.c.a.e", "google.c.a.c_id") },
        )
    }
}
```

### `androidMain/core/push/FcmService.kt`
```kotlin
class FcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Token sent via PushNotificationManager._tokenUpdates (via DI)
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        val payload = NotificationPayload(
            type = remoteMessage.data["type"] ?: "default",
            title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "",
            body = remoteMessage.notification?.body ?: remoteMessage.data["body"] ?: "",
            data = remoteMessage.data,
        )
        
        if (isAppInForeground()) {
            // Foreground: emit to flow
            PushNotificationManagerHolder.instance?.notificationReceived?.tryEmit(payload)
        } else {
            // Background: show notification
            showNotification(payload)
        }
    }

    private fun isAppInForeground(): Boolean = /* ActivityLifecycleCallbacks check */ false

    private fun showNotification(payload: NotificationPayload) {
        val channelId = when (payload.type) { "message" -> "messages"; "alert" -> "alerts"; else -> "default" }
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("notification_payload", payload.jsonEncode())
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        NotificationCompat.Builder(context, channelId)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
            .also { NotificationManagerCompat.from(context).notify(payload.data["notification_id"]?.toInt() ?: 0, it) }
        }
}
```

### `androidMain/AndroidManifest.xml` (merge)
```xml
<service
    android:name=".core.push.FcmService"
    android:exported="false">
    <intent-filter>
        <action android:name="com.google.firebase.MESSAGING_EVENT" />
    </intent-filter>
</service>

<meta-data
    android:name="com.google.firebase.messaging.default_notification_icon"
    android:resource="@drawable/ic_notification" />
<meta-data
    android:name="com.google.firebase.messaging.default_notification_channel_id"
    android:value="default" />
```

---

## 6.4 iOS Implementation

### `iosMain/core/push/PushNotificationManager.ios.kt`
```kotlin
actual class PushNotificationManager @Inject constructor() {
    private val _tokenUpdates = MutableSharedFlow<String>(replay = 1)
    actual val tokenUpdates: MutableSharedFlow<String> = _tokenUpdates

    private val _notificationOpened = MutableSharedFlow<NotificationPayload>()
    actual val notificationOpened: MutableSharedFlow<NotificationPayload> = _notificationOpened

    private val _notificationReceived = MutableSharedFlow<NotificationPayload>()
    actual val notificationReceived: MutableSharedFlow<NotificationPayload> = _notificationReceived

    actual suspend fun requestPermission(): Boolean {
        return suspendCancellableCoroutine { cont ->
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .badge, .sound]) { granted, _ in
                cont.resume(granted)
                if (granted) {
                    DispatchQueue.main.async { UIApplication.shared.registerForRemoteNotifications() }
                }
            }
        }
    }

    actual suspend fun getToken(): String? {
        return suspendCancellableCoroutine { cont ->
            // Token comes via AppDelegate callback
            PushNotificationDelegate.tokenContinuation = cont
        }
    }

    fun onTokenReceived(token: String) { _tokenUpdates.tryEmit(token) }
    fun onNotificationOpened(payload: NotificationPayload) { _notificationOpened.tryEmit(payload) }
    fun onNotificationReceived(payload: NotificationPayload) { _notificationReceived.tryEmit(payload) }
}
```

### `iosApp/iosApp/AppDelegate.swift`
```swift
import UIKit
import FirebaseCore
import FirebaseMessaging
import UserNotifications

class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate, MessagingDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
        FirebaseApp.configure()
        Messaging.messaging().delegate = self
        UNUserNotificationCenter.current().delegate = self
        
        // Handle launch from notification
        if let notification = launchOptions?[.remoteNotification] as? [AnyHashable: Any] {
            PushNotificationManagerKt.handleLaunchNotification(notification)
        }
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        Messaging.messaging().apnsToken = deviceToken
    }

    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        if let token = fcmToken {
            PushNotificationManagerKt.handleTokenRefresh(token)
        }
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler completionHandler: @escaping () -> Void) {
        let payload = parsePayload(response.notification.request.content.userInfo)
        PushNotificationManagerKt.handleNotificationOpened(payload)
        completionHandler()
    }

    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        let payload = parsePayload(notification.request.content.userInfo)
        PushNotificationManagerKt.handleNotificationReceived(payload)
        completionHandler([.banner, .sound, .badge])
    }

    private func parsePayload(_ userInfo: [AnyHashable: Any]) -> [String: String] {
        var dict: [String: String] = [:]
        userInfo.forEach { key, value in
            dict["\(key)"] = "\(value)"
        }
        return dict
    }
}
```

### `iosMain/core/push/PushNotificationBridge.kt`
```kotlin
@OptIn(ExperimentalForeignApi::class)
object PushNotificationManagerKt {
    private var manager: PushNotificationManager? = null
    
    fun setInstance(manager: PushNotificationManager) { this.manager = manager }

    @JvmStatic
    fun handleTokenRefresh(token: String) { manager?.onTokenReceived(token) }
    
    @JvmStatic
    fun handleNotificationOpened(dict: [String: String]) { 
        val payload = NotificationPayload(
            type = dict["type"] ?: "default",
            title = dict["aps.alert.title"] ?: dict["title"] ?: "",
            body = dict["aps.alert.body"] ?: dict["body"] ?: "",
            data = dict
        )
        manager?.onNotificationOpened(payload)
    }
    
    @JvmStatic
    fun handleNotificationReceived(dict: [String: String]) { /* similar */ }
    
    @JvmStatic
    fun handleLaunchNotification(dict: [AnyHashable: Any]) { /* convert and emit */ }
}
```

---

## 6.5 Deep Link Routing

### `commonMain/core/navigation/DeepLinkRouter.kt`
```kotlin
class DeepLinkRouter @Inject constructor(
    private val navigator: Navigator<Destination>,
) {
    fun routeFromPayload(payload: NotificationPayload): Destination? = when (payload.type) {
        "message" -> payload.data["chatId"]?.let { Destination.Chat(chatId = it) }
        "friend_request" -> Destination.FriendRequests
        "post_like" -> payload.data["postId"]?.let { Destination.PostDetail(postId = it) }
        "system_alert" -> Destination.Alerts
        else -> null
    }

    fun navigate(payload: NotificationPayload) {
        routeFromPayload(payload)?.let { navigator.push(it) }
    }
}
```

### ViewModel Integration
```kotlin
// presentation/core/NotificationHandler.kt
@HiltViewModel
class NotificationHandler @Inject constructor(
    private val pushManager: PushNotificationManager,
    private val deepLinkRouter: DeepLinkRouter,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    init {
        viewModelScope.launch(dispatcherProvider.io) {
            pushManager.notificationOpened.collect { payload ->
                deepLinkRouter.navigate(payload)
            }
        }
        viewModelScope.launch(dispatcherProvider.io) {
            pushManager.notificationReceived.collect { payload ->
                // Show in-app banner, update badge count, etc.
            }
        }
    }
}
```

---

## 6.6 Server-Side Payload Examples

### FCM (Android) - Data Message
```json
{
  "to": "<fcm_token>",
  "data": {
    "type": "message",
    "title": "New message",
    "body": "John: Hey there!",
    "chatId": "chat_123",
    "senderId": "user_456"
  },
  "android": {
    "priority": "high",
    "notification": { "channel_id": "messages" }
  }
}
```

### APNs (iOS)
```json
{
  "aps": {
    "alert": { "title": "New message", "body": "John: Hey there!" },
    "badge": 1,
    "sound": "default"
  },
  "type": "message",
  "chatId": "chat_123",
  "senderId": "user_456"
}
```

---

## 6.7 Testing

```kotlin
// commonTest/core/push/PushNotificationManagerTest.kt
class PushNotificationManagerTest {
    private val manager = mockk<PushNotificationManager>(relaxed = true)
    private val deepLinkRouter = mockk<DeepLinkRouter>(relaxed = true)
    private val handler = NotificationHandler(manager, deepLinkRouter, TestDispatcherProvider())

    @Test
    fun `navigates on notification open`() = runTest {
        coEvery { manager.notificationOpened } returns mutableSharedFlow()
        manager.notificationOpened.tryEmit(NotificationPayload(type = "message", data = mapOf("chatId" to "123")))
        advanceUntilIdle()
        coVerify { deepLinkRouter.navigate(any()) }
    }
}
```

---

## 6.8 Verification Checklist

- [ ] Android: Token received, foreground/background notifications work
- [ ] iOS: Token received, foreground/background/terminated states handled
- [ ] Deep links navigate to correct screen on both platforms
- [ ] Notification channels (Android) / categories (iOS) configured
- [ ] Badge count updates on iOS
- [ ] `detekt` + `ktlintCheck` pass

---

## Next Phase

→ **[Phase 7: Polish & CI/CD](./PHASE_7_POLISH_CI.md)** — Design tokens, auth-driven nav, detekt rules, GitHub Actions