package com.zomato.pulsemqtt

import android.content.Context
import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.listeners.MqttUpdatesListener

/**
 * Main entry point for the Pulse MQTT library.
 *
 * This class provides a simple, high-level API for managing MQTT connections,
 * subscriptions, and message publishing. It uses a command-based architecture
 * where all operations are submitted as commands that can be retried and monitored.
 *
 * ## Usage Example:
 * ```kotlin
 * val pulseMqttKit = PulseMqttKit()
 * pulseMqttKit.initialize(context, bridge)
 *
 * // Connect to broker
 * pulseMqttKit.submitCommand(ConnectCommand(connectionOptions))
 *
 * // Subscribe to topic
 * pulseMqttKit.submitCommand(SubscribeCommand(topicConfigs))
 *
 * // Listen to events
 * pulseMqttKit.addListener(myListener)
 * ```
 *
 * @see [PulseMqttKitBridge]
 * @see [MqttCommand]
 * @see [MqttUpdatesListener]
 */
class PulseMqttKit {

    private val pulseMqttKitInternal = PulseMqttKitInternal()

    /**
     * Initializes the MQTT client with the provided context and bridge.
     *
     * This must be called before any other operations. The bridge provides
     * dependencies like logger, Gson instance, and coroutine scope.
     *
     * @param context Android application or activity context
     * @param bridge Implementation of [PulseMqttKitBridge] providing dependencies
     *
     * @see [PulseMqttKitBridge]
     */
    fun initialize(context: Context, bridge: PulseMqttKitBridge) {
        pulseMqttKitInternal.initialize(context, bridge)
    }

    /**
     * Submits an MQTT command for execution.
     *
     * Commands are executed asynchronously on a background thread. Results
     * are delivered via registered [MqttUpdatesListener] instances.
     *
     * Supported commands:
     * - [ConnectCommand]: Connect to MQTT broker
     * - [DisconnectCommand]: Disconnect from broker
     * - [SubscribeCommand]: Subscribe to topics
     * - [UnsubscribeCommand]: Unsubscribe from topics
     * - [PublishCommand]: Publish message to topic
     *
     * @param command The MQTT command to execute
     *
     * @see [MqttCommand]
     * @see [MqttUpdatesListener]
     */
    fun submitCommand(command: MqttCommand) {
        pulseMqttKitInternal.submitCommand(command)
    }

    /**
     * Registers a listener to receive MQTT event callbacks.
     *
     * Listeners receive notifications about:
     * - Command submission and results
     * - Connection state changes
     * - Incoming messages
     * - Network connectivity changes
     *
     * Multiple listeners can be registered. All will receive events.
     *
     * @param listener The listener to register
     *
     * @see [MqttUpdatesListener]
     * @see [removeListener]
     */
    fun addListener(listener: MqttUpdatesListener) {
        pulseMqttKitInternal.addListener(listener)
    }

    /**
     * Unregisters a previously registered listener.
     *
     * The listener will no longer receive event callbacks after this call.
     * It's recommended to remove listeners when they're no longer needed
     * to avoid memory leaks.
     *
     * @param listener The listener to remove
     *
     * @see [addListener]
     */
    fun removeListener(listener: MqttUpdatesListener) {
        pulseMqttKitInternal.removeListener(listener)
    }

    /**
     * Returns the current number of registered listeners.
     *
     * @return The count of active listeners
     */
    fun getListenersCount() = pulseMqttKitInternal.getListenersCount()

    /**
     * Checks if the MQTT client is currently connected to the broker.
     *
     * @return `true` if connected, `false` otherwise, or `null` if not initialized
     */
    fun isConnected() = pulseMqttKitInternal.isConnected()

    /**
     * Checks if a connection attempt is currently in progress.
     *
     * @return `true` if connecting, `false` otherwise, or `null` if not initialized
     */
    fun isConnecting() = pulseMqttKitInternal.isConnecting()

    /**
     * Gracefully shuts down the MQTT client and releases all resources.
     *
     * This method:
     * 1. Unsubscribes from all topics
     * 2. Disconnects from the broker
     * 3. Stops health monitoring
     * 4. Stops network monitoring
     * 5. Releases all resources
     *
     * Always call this method when done using the MQTT client to prevent
     * resource leaks.
     *
     * @param postShutDownExecution Optional callback invoked after shutdown completes
     */
    fun shutDown(postShutDownExecution: (() -> Unit)? = null) {
        pulseMqttKitInternal.shutDown(postShutDownExecution)
    }

    /**
     * Starts periodic health monitoring of the MQTT connection.
     *
     * Health monitoring periodically checks if the connection is alive and
     * attempts to reconnect if needed. The monitoring frequency and type
     * (WorkManager or AlarmManager) are configured via [HealthMonitoringConfig].
     *
     * @see [HealthMonitoringConfig]
     * @see [stopHealthMonitoring]
     */
    fun startHealthMonitoring() {
        pulseMqttKitInternal.startHealthMonitoring()
    }

    /**
     * Stops the health monitoring process.
     *
     * Call this when you want to temporarily disable automatic reconnection
     * attempts or before shutting down the client.
     *
     * @see [startHealthMonitoring]
     */
    fun stopHealthMonitoring() {
        pulseMqttKitInternal.stopHealthMonitoring()
    }
}
