# Complete Application Example

This example demonstrates a production-ready Android app using Pulse MQTT with all major features integrated.

## Project Setup

### build.gradle (app)

```kotlin
dependencies {
    // Pulse MQTT
    implementation("com.zomato.pulsemqtt:pulse-mqtt:1.0.0")
    
    // Required: Eclipse Paho MQTT Client
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation("org.eclipse.paho:org.eclipse.paho.android.service:1.1.1")
    
    // Required: Gson for JSON serialization
    implementation("com.google.code.gson:gson:2.10.1")
    
    // Required: Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    
    // Optional: WorkManager for health monitoring
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
```

### AndroidManifest.xml

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- MQTT Permissions -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />
    
    <!-- For persistent connections -->
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />

    <application
        android:name=".MqttApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name">
        
        <!-- Main Activity -->
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        
        <!-- MQTT Service (Eclipse Paho) -->
        <service android:name="org.eclipse.paho.android.service.MqttService" />
        
        <!-- Health Check Workers (if using WorkManager) -->
        <provider
            android:name="androidx.startup.InitializationProvider"
            android:authorities="${applicationId}.androidx-startup"
            android:exported="false">
            <meta-data
                android:name="androidx.work.WorkManagerInitializer"
                android:value="androidx.startup" />
        </provider>
    </application>
</manifest>
```

## Application Architecture

### 1. Application Class

```kotlin
class MqttApplication : Application() {
    
    lateinit var mqttManager: MqttManager
        private set
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // Initialize MQTT
        mqttManager = MqttManager(this)
        mqttManager.initialize()
    }
    
    companion object {
        lateinit var instance: MqttApplication
            private set
    }
}
```

### 2. MQTT Manager

```kotlin
class MqttManager(private val context: Context) {
    
    private val pulseMqttKit = PulseMqttKit()
    private val prefs = context.getSharedPreferences("mqtt_prefs", Context.MODE_PRIVATE)
    
    // Configuration
    private val serverUri = "tcp://broker.example.com:1883"
    private val clientId = "android-app-${getUserId()}-${getDeviceId()}"
    
    fun initialize() {
        val bridge = MqttBridgeImpl(context)
        pulseMqttKit.initialize(context, bridge)
        pulseMqttKit.addListener(MqttEventHandler())
    }
    
    fun connect() {
        val connectionOptions = ConnectionOptions(
            serverUri = serverUri,
            clientId = clientId,
            username = getUsername(),
            password = getPassword(),
            cleanSession = false,
            automaticReconnect = true,
            keepAliveIntervalSeconds = 60,
            connectionTimeoutSeconds = 30,
            autoSubscriptionConfig = AutoSubscriptionConfig(
                enabled = true,
                subscribeCommandRetryPolicy = RetryPolicy.exponential(
                    maxRetries = 5,
                    baseDelayMillis = 1000,
                    maxDelayMillis = 30000
                )
            )
        )
        
        val connectCommand = ConnectCommand(
            connectionOptions = connectionOptions,
            retryPolicy = RetryPolicy.exponential(
                maxRetries = 5,
                baseDelayMillis = 2000,
                maxDelayMillis = 60000,
                excludedExceptionCodes = hashSetOf(
                    MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
                    MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD
                )
            )
        )
        
        pulseMqttKit.submitCommand(connectCommand)
    }
    
    fun subscribe(userId: String) {
        val topics = mapOf(
            "users/$userId/notifications" to TopicTypeConfig(
                messageType = UserNotification::class.java,
                qosLevel = QOSLevel.QOS_1
            ),
            "users/$userId/orders" to TopicTypeConfig(
                messageType = OrderUpdate::class.java,
                qosLevel = QOSLevel.QOS_1
            ),
            "app/config" to TopicTypeConfig(
                messageType = AppConfig::class.java,
                qosLevel = QOSLevel.QOS_1
            )
        )
        
        pulseMqttKit.submitCommand(
            SubscribeCommand(
                topicConfigs = topics,
                retryPolicy = RetryPolicy.exponential(
                    maxRetries = 3,
                    baseDelayMillis = 1000
                )
            )
        )
    }
    
    fun publish(topic: String, payload: String, qos: QOSLevel = QOSLevel.QOS_1) {
        val message = ZMqttMessage(topic = topic, payload = payload)
        pulseMqttKit.submitCommand(
            PublishCommand(
                message = message,
                qos = qos,
                retryPolicy = RetryPolicy.exponential(
                    maxRetries = 3,
                    baseDelayMillis = 500
                )
            )
        )
    }
    
    fun startMonitoring() {
        pulseMqttKit.startHealthMonitoring()
    }
    
    fun stopMonitoring() {
        pulseMqttKit.stopHealthMonitoring()
    }
    
    fun disconnect() {
        pulseMqttKit.stopHealthMonitoring()
        pulseMqttKit.submitCommand(
            DisconnectCommand(quiesceTimeout = 5000L)
        )
    }
    
    fun shutdown() {
        pulseMqttKit.shutDown {
            Log.i(TAG, "MQTT shutdown complete")
        }
    }
    
    private fun getUserId(): String = prefs.getString("user_id", "anonymous") ?: "anonymous"
    private fun getDeviceId(): String = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    private fun getUsername(): String = prefs.getString("mqtt_username", "") ?: ""
    private fun getPassword(): String = prefs.getString("mqtt_password", "") ?: ""
    
    companion object {
        private const val TAG = "MqttManager"
    }
}
```

### 3. Bridge Implementation

```kotlin
class MqttBridgeImpl(private val context: Context) : PulseMqttKitBridge {
    
    private val mainScope = MainScope()
    
    override fun getLogger(): Logger {
        return object : Logger {
            override fun debug(message: String) {
                Log.d("PulseMQTT", message)
            }
            
            override fun info(message: String) {
                Log.i("PulseMQTT", message)
            }
            
            override fun error(message: String, throwable: Throwable?) {
                Log.e("PulseMQTT", message, throwable)
                // Optionally send to crash reporting
                FirebaseCrashlytics.getInstance().recordException(throwable ?: Exception(message))
            }
            
            override fun warning(message: String) {
                Log.w("PulseMQTT", message)
            }
        }
    }
    
    override fun getAppGson(): Gson {
        return GsonBuilder()
            .setDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
            .setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES)
            .create()
    }
    
    override fun getCustomCoroutineScope(): CoroutineScope {
        return mainScope
    }
    
    override fun getHealthMonitoringConfig(): HealthMonitoringConfig {
        return HealthMonitoringConfig(
            monitoringFreqSeconds = 30,
            type = HealthMonitoringType.WORK_MANAGER
        )
    }
    
    override fun getNetworkConfig(): NetworkMonitoringConfig {
        return NetworkMonitoringConfig(enabled = true)
    }
}
```

### 4. Event Handler

```kotlin
class MqttEventHandler : MqttUpdatesListener {
    
    override fun onCommandSubmitted(command: MqttCommand) {
        Log.d(TAG, "Command submitted: ${command.type}")
    }
    
    override fun onCommandSuccess(command: MqttCommand, result: CommandResult.Success) {
        Log.i(TAG, "Command succeeded: ${command.type} in ${result.totalTimeMillis}ms")
        
        when (command) {
            is ConnectCommand -> handleConnectSuccess()
            is SubscribeCommand -> handleSubscribeSuccess(command)
            is PublishCommand -> handlePublishSuccess()
        }
    }
    
    override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
        Log.e(TAG, "Command failed: ${command.type}", result.error)
        
        when (command) {
            is ConnectCommand -> handleConnectFailure(result.error)
            is SubscribeCommand -> handleSubscribeFailure(result.error)
        }
    }
    
    override fun onMqttConnectComplete(reconnect: Boolean, serverUri: String?) {
        if (reconnect) {
            Log.i(TAG, "Reconnected to $serverUri")
            showToast("Reconnected to server")
        } else {
            Log.i(TAG, "Connected to $serverUri")
            showToast("Connected successfully")
        }
        
        EventBus.post(ConnectionStateChanged(connected = true))
    }
    
    override fun onMqttConnectionLost(cause: Throwable?) {
        Log.w(TAG, "Connection lost: ${cause?.message}")
        showToast("Connection lost, reconnecting...")
        EventBus.post(ConnectionStateChanged(connected = false))
    }
    
    override fun onMqttMessageReceived(
        topic: String?,
        payload: String?,
        topicMessage: TopicMessage<*>?
    ) {
        when (topicMessage) {
            is TopicMessage.Deserialized<*> -> {
                handleTypedMessage(topic, topicMessage.data)
            }
            is TopicMessage.Plain -> {
                Log.d(TAG, "Plain message on $topic: $payload")
            }
            is TopicMessage.Error -> {
                Log.e(TAG, "Deserialization error on $topic", topicMessage.error)
            }
        }
    }
    
    override fun onInternetConnectionStatusChanged(isConnected: Boolean) {
        if (isConnected) {
            Log.i(TAG, "Network connected")
            showToast("Network restored")
        } else {
            Log.w(TAG, "Network disconnected")
            showToast("No internet connection")
        }
        
        EventBus.post(NetworkStateChanged(isConnected))
    }
    
    private fun handleTypedMessage(topic: String?, data: Any?) {
        when (data) {
            is UserNotification -> handleNotification(data)
            is OrderUpdate -> handleOrderUpdate(data)
            is AppConfig -> handleAppConfig(data)
        }
    }
    
    private fun handleNotification(notification: UserNotification) {
        Log.i(TAG, "Notification: ${notification.title}")
        NotificationHelper.show(notification)
    }
    
    private fun handleOrderUpdate(order: OrderUpdate) {
        Log.i(TAG, "Order update: ${order.orderId} -> ${order.status}")
        EventBus.post(OrderStatusChanged(order))
    }
    
    private fun handleAppConfig(config: AppConfig) {
        Log.i(TAG, "App config updated")
        ConfigManager.update(config)
    }
    
    private fun handleConnectSuccess() {
        // Subscribe to user topics after connection
        val userId = PreferencesManager.getUserId()
        MqttApplication.instance.mqttManager.subscribe(userId)
    }
    
    private fun handleConnectFailure(error: Throwable) {
        showToast("Connection failed: ${error.message}")
    }
    
    private fun handleSubscribeSuccess(command: SubscribeCommand) {
        Log.i(TAG, "Subscribed to ${command.topicConfigs.size} topics")
    }
    
    private fun handleSubscribeFailure(error: Throwable) {
        showToast("Subscription failed: ${error.message}")
    }
    
    private fun handlePublishSuccess() {
        // Optionally notify user of successful publish
    }
    
    private fun showToast(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(MqttApplication.instance, message, Toast.LENGTH_SHORT).show()
        }
    }
    
    companion object {
        private const val TAG = "MqttEventHandler"
    }
}
```

### 5. Message Models

```kotlin
// User Notification
data class UserNotification(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("title")
    val title: String,
    
    @SerializedName("body")
    val body: String,
    
    @SerializedName("type")
    val type: NotificationType,
    
    @SerializedName("timestamp")
    val timestamp: Long,
    
    @SerializedName("action_url")
    val actionUrl: String? = null
)

enum class NotificationType {
    @SerializedName("info") INFO,
    @SerializedName("warning") WARNING,
    @SerializedName("error") ERROR,
    @SerializedName("success") SUCCESS
}

// Order Update
data class OrderUpdate(
    @SerializedName("order_id")
    val orderId: String,
    
    @SerializedName("status")
    val status: OrderStatus,
    
    @SerializedName("estimated_time")
    val estimatedTime: Long? = null,
    
    @SerializedName("rider_info")
    val riderInfo: RiderInfo? = null,
    
    @SerializedName("timestamp")
    val timestamp: Long
)

enum class OrderStatus {
    @SerializedName("pending") PENDING,
    @SerializedName("confirmed") CONFIRMED,
    @SerializedName("preparing") PREPARING,
    @SerializedName("ready") READY,
    @SerializedName("picked_up") PICKED_UP,
    @SerializedName("delivered") DELIVERED,
    @SerializedName("cancelled") CANCELLED
}

data class RiderInfo(
    @SerializedName("rider_id")
    val riderId: String,
    
    @SerializedName("name")
    val name: String,
    
    @SerializedName("phone")
    val phone: String,
    
    @SerializedName("location")
    val location: Location? = null
)

data class Location(
    @SerializedName("latitude")
    val latitude: Double,
    
    @SerializedName("longitude")
    val longitude: Double
)

// App Configuration
data class AppConfig(
    @SerializedName("version")
    val version: String,
    
    @SerializedName("features")
    val features: Map<String, Boolean>,
    
    @SerializedName("settings")
    val settings: Map<String, String>
)
```

### 6. MainActivity

```kotlin
class MainActivity : AppCompatActivity() {
    
    private lateinit var mqttManager: MqttManager
    private val binding by lazy { ActivityMainBinding.inflate(layoutInflater) }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        
        mqttManager = (application as MqttApplication).mqttManager
        
        setupUI()
        setupMqtt()
    }
    
    private fun setupUI() {
        binding.btnConnect.setOnClickListener {
            mqttManager.connect()
        }
        
        binding.btnDisconnect.setOnClickListener {
            mqttManager.disconnect()
        }
        
        binding.btnPublish.setOnClickListener {
            val topic = binding.etTopic.text.toString()
            val message = binding.etMessage.text.toString()
            if (topic.isNotEmpty() && message.isNotEmpty()) {
                mqttManager.publish(topic, message)
            }
        }
    }
    
    private fun setupMqtt() {
        // Connect on app start
        mqttManager.connect()
    }
    
    override fun onStart() {
        super.onStart()
        mqttManager.startMonitoring()
    }
    
    override fun onStop() {
        super.onStop()
        mqttManager.stopMonitoring()
    }
    
    override fun onDestroy() {
        // Don't disconnect - keep connection for background
        super.onDestroy()
    }
}
```

## Testing the Application

### 1. Test with Public Broker

```kotlin
// Use a public test broker
private val serverUri = "tcp://test.mosquitto.org:1883"
private val clientId = "test-android-${UUID.randomUUID()}"
```

### 2. Subscribe to Test Topics

```kotlin
val testTopics = mapOf(
    "test/messages" to TopicTypeConfig(
        messageType = String::class.java,
        qosLevel = QOSLevel.QOS_0
    )
)
```

### 3. Publish Test Messages

```kotlin
mqttManager.publish(
    topic = "test/messages",
    payload = """{"message": "Hello from Android!"}""",
    qos = QOSLevel.QOS_0
)
```

## Best Practices Demonstrated

✅ Command-based architecture with proper error handling  
✅ Type-safe message deserialization  
✅ Auto-subscription for reconnection resilience  
✅ Health monitoring for connection reliability  
✅ Network monitoring for intelligent reconnection  
✅ Proper lifecycle management  
✅ Comprehensive event handling  
✅ Retry policies for all operations  
✅ Clean separation of concerns  
✅ Production-ready error handling and logging  

## Next Steps

- Add [push notifications](push-notifications.md) integration
- Implement [offline message queuing](offline-messages.md)
- Add [advanced filtering](message-filtering.md)
- Configure [SSL/TLS](ssl-tls.md) for production
