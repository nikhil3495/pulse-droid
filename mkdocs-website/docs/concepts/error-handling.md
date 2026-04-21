# Error Handling

Learn how Pulse MQTT handles errors and exceptions with comprehensive error codes, recovery strategies, and troubleshooting patterns.

## Overview

Pulse MQTT provides a robust error handling system that helps you:

- Identify and categorize errors with specific exception codes
- Implement appropriate recovery strategies
- Handle connection failures gracefully
- Debug and troubleshoot issues effectively
- Monitor error patterns and trends

## Error Categories

### 1. Connection Errors

Errors related to establishing or maintaining MQTT connections.

```kotlin
// Connection timeout
MqttExceptionCode.REASON_CODE_CONNECTION_TIMEOUT

// Server unavailable
MqttExceptionCode.REASON_CODE_SERVER_CONNECT_ERROR

// Network issues
MqttExceptionCode.REASON_CODE_CLIENT_NOT_CONNECTED
```

### 2. Authentication Errors

Errors related to client authentication and authorization.

```kotlin
// Bad credentials
MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD

// Not authorized
MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED

// Client ID rejected
MqttExceptionCode.REASON_CODE_CLIENT_ID_REJECTED
```

### 3. Protocol Errors

Errors related to MQTT protocol violations or misuse.

```kotlin
// Invalid QoS
MqttExceptionCode.REASON_CODE_INVALID_QOS

// Topic name invalid
MqttExceptionCode.REASON_CODE_INVALID_TOPIC_NAME

// Payload too large
MqttExceptionCode.REASON_CODE_MESSAGE_TOO_LARGE
```

### 4. Subscription Errors

Errors occurring during topic subscription operations.

```kotlin
// Subscription failed
MqttExceptionCode.REASON_CODE_SUBSCRIBE_FAILED

// No subscriptions
MqttExceptionCode.REASON_CODE_NO_SUBSCRIPTIONS_AVAILABLE

// Max subscriptions reached
MqttExceptionCode.REASON_CODE_MAX_SUBSCRIPTIONS
```

## Exception Code Reference

### Complete List

| Code | Description | Category | Retryable |
|------|-------------|----------|-----------|
| `CONNECTION_TIMEOUT` | Connection attempt timed out | Connection | ✓ |
| `SERVER_CONNECT_ERROR` | Failed to connect to server | Connection | ✓ |
| `CLIENT_NOT_CONNECTED` | Client is not connected | Connection | ✓ |
| `BAD_USERNAME_OR_PASSWORD` | Invalid credentials | Auth | ✗ |
| `NOT_AUTHORIZED` | Client not authorized | Auth | ✗ |
| `CLIENT_ID_REJECTED` | Client ID not accepted | Auth | ✗ |
| `INVALID_QOS` | Invalid Quality of Service | Protocol | ✗ |
| `INVALID_TOPIC_NAME` | Topic name is invalid | Protocol | ✗ |
| `MESSAGE_TOO_LARGE` | Payload exceeds limit | Protocol | ✗ |
| `SUBSCRIBE_FAILED` | Subscription failed | Subscription | ✓ |

## Error Handling Patterns

### 1. Basic Error Handling

```kotlin
pulseMqttKit.addListener(object : MqttUpdatesListener {
    override fun onCommandFailure(
        command: MqttCommand,
        result: CommandResult.Failure
    ) {
        val error = result.error
        val errorCode = result.commandResultData?.exceptionCode
        
        when (errorCode) {
            MqttExceptionCode.REASON_CODE_CONNECTION_TIMEOUT -> {
                // Connection timeout - retry with exponential backoff
                retryConnection()
            }
            MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD -> {
                // Authentication failed - prompt user for credentials
                promptForCredentials()
            }
            MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED -> {
                // Authorization failed - check permissions
                handleAuthorizationError()
            }
            else -> {
                // Generic error handling
                logError(error)
                notifyUser("Operation failed: ${error.message}")
            }
        }
    }
})
```

### 2. Retry Strategy with Error Filtering

```kotlin
val connectCommand = ConnectCommand(
    connectionOptions = options,
    retryPolicy = RetryPolicy.exponential(
        maxRetries = 5,
        baseDelayMillis = 1000,
        maxDelayMillis = 60000,
        // Don't retry authentication errors
        excludedExceptionCodes = hashSetOf(
            MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
            MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD,
            MqttExceptionCode.REASON_CODE_CLIENT_ID_REJECTED
        )
    )
)
```

### 3. Categorized Error Handling

```kotlin
private fun handleError(error: Throwable, code: MqttExceptionCode?) {
    when {
        isAuthenticationError(code) -> {
            // Stop retrying, require user action
            showAuthenticationError()
            clearStoredCredentials()
        }
        isNetworkError(code) -> {
            // Wait for network recovery
            waitForNetwork()
        }
        isProtocolError(code) -> {
            // Log and notify developer
            reportProtocolError(error)
        }
        else -> {
            // Generic retry logic
            scheduleRetry()
        }
    }
}

private fun isAuthenticationError(code: MqttExceptionCode?): Boolean {
    return code in setOf(
        MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD,
        MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
        MqttExceptionCode.REASON_CODE_CLIENT_ID_REJECTED
    )
}

private fun isNetworkError(code: MqttExceptionCode?): Boolean {
    return code in setOf(
        MqttExceptionCode.REASON_CODE_CONNECTION_TIMEOUT,
        MqttExceptionCode.REASON_CODE_SERVER_CONNECT_ERROR,
        MqttExceptionCode.REASON_CODE_CLIENT_NOT_CONNECTED
    )
}

private fun isProtocolError(code: MqttExceptionCode?): Boolean {
    return code in setOf(
        MqttExceptionCode.REASON_CODE_INVALID_QOS,
        MqttExceptionCode.REASON_CODE_INVALID_TOPIC_NAME,
        MqttExceptionCode.REASON_CODE_MESSAGE_TOO_LARGE
    )
}
```

### 4. Graceful Degradation

```kotlin
class RobustMqttClient(private val pulseMqttKit: PulseMqttKit) {
    
    private var connectionAttempts = 0
    private val maxAttempts = 3
    
    fun connectWithFallback() {
        connectToPrimaryBroker()
    }
    
    private fun connectToPrimaryBroker() {
        val options = ConnectionOptions(
            serverUri = "tcp://primary.broker.com:1883",
            clientId = clientId
        )
        
        pulseMqttKit.submitCommand(
            ConnectCommand(
                connectionOptions = options,
                retryPolicy = RetryPolicy.exponential(maxRetries = 2)
            )
        )
    }
    
    private fun connectToSecondaryBroker() {
        val options = ConnectionOptions(
            serverUri = "tcp://secondary.broker.com:1883",
            clientId = clientId
        )
        
        pulseMqttKit.submitCommand(
            ConnectCommand(
                connectionOptions = options,
                retryPolicy = RetryPolicy.exponential(maxRetries = 2)
            )
        )
    }
    
    private fun handleConnectionFailure(error: Throwable) {
        connectionAttempts++
        
        when {
            connectionAttempts < maxAttempts -> {
                // Try secondary broker
                connectToSecondaryBroker()
            }
            else -> {
                // All attempts failed, enter offline mode
                enterOfflineMode()
            }
        }
    }
}
```

## Recovery Strategies

### 1. Automatic Reconnection

```kotlin
val options = ConnectionOptions(
    serverUri = "tcp://broker.example.com:1883",
    clientId = "client-id",
    automaticReconnect = true, // Enable automatic reconnection
    maxReconnectDelayMillis = 128000L,
    keepAliveIntervalSeconds = 60
)
```

### 2. Connection Health Monitoring

```kotlin
// Monitor connection health
pulseMqttKit.startHealthMonitoring()

pulseMqttKit.addListener(object : MqttUpdatesListener {
    override fun onMqttConnectionLost(cause: Throwable?) {
        // Connection lost - health monitor will attempt recovery
        showConnectionLostNotification()
    }
    
    override fun onMqttConnectComplete(reconnect: Boolean, serverUri: String?) {
        if (reconnect) {
            // Successfully recovered from connection loss
            hideConnectionLostNotification()
            resubscribeToTopics()
        }
    }
})
```

### 3. Network-Aware Recovery

```kotlin
override fun onInternetConnectionStatusChanged(isConnected: Boolean) {
    if (isConnected) {
        // Network restored, attempt reconnection
        if (!isMqttConnected()) {
            attemptReconnection()
        }
    } else {
        // Network lost, pause operations
        pauseMqttOperations()
    }
}
```

### 4. Subscription Recovery

```kotlin
val autoSubscriptionConfig = AutoSubscriptionConfig(
    enabled = true,
    subscribeCommandRetryPolicy = RetryPolicy.exponential(
        maxRetries = 5,
        baseDelayMillis = 1000
    ),
    subscribeCommandTimeoutMillis = 30000L,
    subscriptionStore = customSubscriptionStore
)
```

## Error Monitoring

### 1. Error Metrics

```kotlin
class ErrorMetrics {
    private val errorCounts = mutableMapOf<MqttExceptionCode, Int>()
    private val errorTimes = mutableListOf<Long>()
    
    fun recordError(code: MqttExceptionCode?) {
        code?.let {
            errorCounts[it] = (errorCounts[it] ?: 0) + 1
            errorTimes.add(System.currentTimeMillis())
        }
    }
    
    fun getErrorRate(windowMillis: Long): Double {
        val cutoff = System.currentTimeMillis() - windowMillis
        val recentErrors = errorTimes.count { it >= cutoff }
        return recentErrors.toDouble() / (windowMillis / 1000.0)
    }
    
    fun getMostCommonError(): MqttExceptionCode? {
        return errorCounts.maxByOrNull { it.value }?.key
    }
}
```

### 2. Error Logging

```kotlin
override fun onCommandFailure(
    command: MqttCommand,
    result: CommandResult.Failure
) {
    val error = result.error
    val code = result.commandResultData?.exceptionCode
    
    // Structured logging
    logger.error(
        """
        MQTT Command Failed:
        - Command: ${command.type}
        - Error Code: $code
        - Message: ${error.message}
        - Retry Attempt: ${result.commandResultData?.retryAttemptCount}
        - Time: ${result.totalTimeMillis}ms
        """.trimIndent(),
        error
    )
    
    // Send to analytics
    analytics.logError(
        eventName = "mqtt_command_failure",
        params = mapOf(
            "command_type" to command.type.name,
            "error_code" to (code?.toString() ?: "unknown"),
            "retry_attempt" to result.commandResultData?.retryAttemptCount
        )
    )
}
```

### 3. Crash Reporting

```kotlin
class MqttErrorReporter(
    private val crashlytics: FirebaseCrashlytics
) : MqttUpdatesListener {
    
    override fun onCommandFailure(
        command: MqttCommand,
        result: CommandResult.Failure
    ) {
        // Log non-fatal exception
        crashlytics.recordException(result.error)
        
        // Add custom keys for context
        crashlytics.setCustomKey("mqtt_command", command.type.name)
        crashlytics.setCustomKey(
            "error_code",
            result.commandResultData?.exceptionCode?.toString() ?: "unknown"
        )
        crashlytics.setCustomKey(
            "retry_attempt",
            result.commandResultData?.retryAttemptCount ?: 0
        )
    }
}
```

## Troubleshooting Guide

### Connection Issues

**Problem**: Connection timeout errors

**Solutions**:
```kotlin
// Increase timeout
ConnectionOptions(
    connectionTimeoutSeconds = 60, // Increase from default 30
    keepAliveIntervalSeconds = 120 // Increase keep-alive interval
)

// Add retry policy
ConnectCommand(
    connectionOptions = options,
    retryPolicy = RetryPolicy.exponential(
        maxRetries = 5,
        baseDelayMillis = 2000
    )
)
```

### Authentication Issues

**Problem**: Bad username or password errors

**Solutions**:
```kotlin
// Verify credentials
ConnectionOptions(
    serverUri = "tcp://broker.example.com:1883",
    username = verifyUsername(),
    password = verifyPassword()
)

// Don't retry authentication errors
ConnectCommand(
    connectionOptions = options,
    retryPolicy = RetryPolicy.exponential(
        excludedExceptionCodes = hashSetOf(
            MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD
        )
    )
)
```

### Subscription Issues

**Problem**: Subscription failures after reconnection

**Solutions**:
```kotlin
// Enable auto-subscription
val autoSubConfig = AutoSubscriptionConfig(
    enabled = true,
    subscribeCommandRetryPolicy = RetryPolicy.exponential(maxRetries = 5)
)

ConnectionOptions(
    serverUri = uri,
    autoSubscriptionConfig = autoSubConfig
)
```

### Message Deserialization Issues

**Problem**: JSON deserialization errors

**Solutions**:
```kotlin
override fun onMqttMessageReceived(
    topic: String?,
    payload: String?,
    topicMessage: TopicMessage<*>?
) {
    when (topicMessage) {
        is TopicMessage.Error -> {
            // Handle deserialization error
            logger.error("Failed to deserialize message on $topic", topicMessage.error)
            
            // Fall back to plain payload
            payload?.let { handleRawMessage(topic, it) }
        }
        is TopicMessage.Deserialized<*> -> {
            // Successfully deserialized
            handleTypedMessage(topicMessage.data)
        }
        is TopicMessage.Plain -> {
            // No type mapping, use plain payload
            handlePlainMessage(payload)
        }
    }
}
```

## Best Practices

### 1. Always Handle Errors

```kotlin
// ✓ Good - Comprehensive error handling
pulseMqttKit.addListener(object : MqttUpdatesListener {
    override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
        handleError(command, result)
    }
    
    override fun onMqttConnectionLost(cause: Throwable?) {
        handleConnectionLoss(cause)
    }
})

// ✗ Bad - No error handling
pulseMqttKit.submitCommand(command)
// What if it fails?
```

### 2. Use Appropriate Retry Policies

```kotlin
// ✓ Good - Retry network errors, not auth errors
ConnectCommand(
    connectionOptions = options,
    retryPolicy = RetryPolicy.exponential(
        maxRetries = 5,
        excludedExceptionCodes = hashSetOf(
            MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
            MqttExceptionCode.REASON_CODE_BAD_USERNAME_OR_PASSWORD
        )
    )
)

// ✗ Bad - Retrying authentication errors wastes resources
ConnectCommand(
    connectionOptions = options,
    retryPolicy = RetryPolicy.exponential(maxRetries = 10)
)
```

### 3. Monitor Error Patterns

```kotlin
// Track error trends
class ErrorTrendAnalyzer {
    private val recentErrors = CircularBuffer<ErrorEvent>(size = 100)
    
    fun analyze(): ErrorTrend {
        val errorRate = calculateErrorRate()
        val commonErrors = findCommonErrors()
        
        return when {
            errorRate > CRITICAL_THRESHOLD -> ErrorTrend.CRITICAL
            errorRate > WARNING_THRESHOLD -> ErrorTrend.WARNING
            else -> ErrorTrend.NORMAL
        }
    }
}
```

### 4. Provide User Feedback

```kotlin
// Inform users about errors appropriately
override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
    when (result.commandResultData?.exceptionCode) {
        MqttExceptionCode.REASON_CODE_CONNECTION_TIMEOUT -> {
            showToast("Connection timeout. Retrying...")
        }
        MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED -> {
            showDialog("Authentication failed. Please check your credentials.")
        }
        else -> {
            logger.error("Command failed", result.error)
            // Don't show technical errors to users
        }
    }
}
```

## Performance Considerations

- **Error Logging**: Avoid excessive logging in production
- **Retry Delays**: Use exponential backoff to reduce server load
- **Error Aggregation**: Batch error reports instead of sending individually
- **Memory Management**: Limit error history size to prevent memory leaks

## Next Steps

- Learn about [Connection Management](connection-management.md)
- Implement [Retry Policies](retry-policies.md)
- Configure [Health Monitoring](../features/health-monitoring.md)
- Set up [Network Monitoring](../features/network-monitoring.md)
