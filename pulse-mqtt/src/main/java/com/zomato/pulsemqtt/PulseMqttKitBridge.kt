package com.zomato.pulsemqtt

import com.google.gson.Gson
import com.zomato.pulsemqtt.health.HealthMonitoringConfig
import com.zomato.pulsemqtt.network.NetworkMonitoringConfig
import kotlinx.coroutines.CoroutineScope

/**
 * Bridge interface for providing dependencies and configuration to the MQTT library.
 *
 * Implement this interface to provide the library with necessary components like
 * logger, Gson instance, coroutine scope, and monitoring configurations. This
 * abstraction allows the library to remain independent of specific implementations.
 *
 * ## Usage Example:
 * ```kotlin
 * val bridge = object : PulseMqttKitBridge {
 *     override fun getLogger(): Logger? = MyCustomLogger()
 *
 *     override fun getAppGson(): Gson? = Gson()
 *
 *     override fun getCustomCoroutineScope(): CoroutineScope = MainScope()
 *
 *     override fun getHealthMonitoringConfig(): HealthMonitoringConfig? =
 *         HealthMonitoringConfig(
 *             monitoringFreqSeconds = 30,
 *             type = HealthMonitoringType.WORK_MANAGER
 *         )
 *
 *     override fun getNetworkConfig(): NetworkMonitoringConfig =
 *         NetworkMonitoringConfig(enabled = true)
 * }
 *
 * pulseMqttKit.initialize(context, bridge)
 * ```
 *
 * @see [PulseMqttKit.initialize]
 * @see [Logger]
 */
interface PulseMqttKitBridge {

    /**
     * Provides a logger instance for internal library logging.
     *
     * Return `null` to disable logging. The logger will be used for:
     * - Debug information
     * - Info messages about connection state
     * - Error reporting
     * - Warning messages
     *
     * @return Logger implementation or null to disable logging
     * @see [Logger]
     */
    fun getLogger(): Logger?

    /**
     * Provides a Gson instance for JSON serialization/deserialization.
     *
     * Used for deserializing incoming MQTT messages to Kotlin data classes.
     * Return `null` if message deserialization is not needed (messages will
     * be delivered as plain strings).
     *
     * @return Gson instance or null if not needed
     */
    fun getAppGson(): Gson?

    /**
     * Provides a coroutine scope for executing MQTT operations.
     *
     * All commands and async operations will be executed within this scope.
     * Choose an appropriate scope based on your application's lifecycle:
     * - `MainScope()` for UI-bound operations
     * - `GlobalScope` for application-wide operations (use with caution)
     * - Custom scope tied to your architecture (ViewModel, Service, etc.)
     *
     * @return CoroutineScope for command execution
     */
    fun getCustomCoroutineScope(): CoroutineScope

    /**
     * Provides configuration for health monitoring.
     *
     * Health monitoring periodically checks the connection status and
     * attempts reconnection if needed. Return `null` to disable health monitoring.
     *
     * @return Health monitoring configuration or null to disable
     * @see [HealthMonitoringConfig]
     * @see [PulseMqttKit.startHealthMonitoring]
     */
    fun getHealthMonitoringConfig(): HealthMonitoringConfig?

    /**
     * Provides configuration for network connectivity monitoring.
     *
     * When enabled, the library monitors network state changes and automatically
     * attempts to reconnect when connectivity is restored. Default implementation
     * returns disabled configuration.
     *
     * @return Network monitoring configuration
     * @see [NetworkMonitoringConfig]
     */
    fun getNetworkConfig(): NetworkMonitoringConfig = NetworkMonitoringConfig()
}

/**
 * Interface for logging library activities and errors.
 *
 * Implement this interface to integrate with your application's logging framework
 * (e.g., Timber, Logcat, custom logging solution).
 *
 * ## Usage Example:
 * ```kotlin
 * class MyLogger : Logger {
 *     override fun debug(message: String) {
 *         Log.d("PulseMQTT", message)
 *     }
 *
 *     override fun info(message: String) {
 *         Log.i("PulseMQTT", message)
 *     }
 *
 *     override fun error(message: String, throwable: Throwable?) {
 *         Log.e("PulseMQTT", message, throwable)
 *         // Optionally send to crash reporting service
 *         Crashlytics.log(message)
 *         throwable?.let { Crashlytics.recordException(it) }
 *     }
 *
 *     override fun warning(message: String) {
 *         Log.w("PulseMQTT", message)
 *     }
 * }
 * ```
 *
 * @see [PulseMqttKitBridge.getLogger]
 */
interface Logger {
    /**
     * Logs a debug message.
     *
     * Use for detailed diagnostic information useful during development.
     *
     * @param message The debug message to log
     */
    fun debug(message: String)

    /**
     * Logs an informational message.
     *
     * Use for general informational messages about application flow.
     *
     * @param message The info message to log
     */
    fun info(message: String)

    /**
     * Logs an error message with optional exception.
     *
     * Use for error conditions that require attention. Include the throwable
     * for stack trace information.
     *
     * @param message The error message to log
     * @param throwable Optional exception/error that occurred
     */
    fun error(message: String, throwable: Throwable? = null)

    /**
     * Logs a warning message.
     *
     * Use for potentially harmful situations that don't prevent operation.
     *
     * @param message The warning message to log
     */
    fun warning(message: String)
}
