package com.zomato.pulsemqtt.listeners

import com.zomato.pulsemqtt.TopicMessage
import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.data.CommandResult

/**
 * Listener interface for receiving MQTT client events and command results.
 *
 * Implement this interface to receive callbacks for various MQTT events including
 * command lifecycle, connection state changes, message reception, and network status.
 * All methods have default empty implementations, allowing selective override.
 *
 * ## Usage Example:
 * ```kotlin
 * class MyMqttListener : MqttUpdatesListener {
 *     override fun onCommandSuccess(command: MqttCommand, result: CommandResult.Success) {
 *         logger.info("Command succeeded: ${command.type}")
 *         when (command) {
 *             is ConnectCommand -> handleConnectSuccess()
 *             is SubscribeCommand -> handleSubscribeSuccess()
 *         }
 *     }
 *
 *     override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
 *         logger.error("Command failed: ${command.type}", result.error)
 *         // Handle failure, possibly retry manually
 *     }
 *
 *     override fun onMqttMessageReceived(
 *         topic: String?,
 *         payload: String?,
 *         topicMessage: TopicMessage<*>?
 *     ) {
 *         topicMessage?.let { msg ->
 *             when (msg.data) {
 *                 is OrderUpdate -> handleOrderUpdate(msg.data)
 *                 is RiderLocation -> handleLocationUpdate(msg.data)
 *             }
 *         }
 *     }
 *
 *     override fun onMqttConnectionLost(cause: Throwable?) {
 *         logger.warning("Connection lost: ${cause?.message}")
 *         // Update UI, pause operations, etc.
 *     }
 *
 *     override fun onMqttConnectComplete(reconnect: Boolean, serverUri: String?) {
 *         if (reconnect) {
 *             logger.info("Reconnected to $serverUri")
 *         } else {
 *             logger.info("Connected to $serverUri")
 *         }
 *     }
 * }
 *
 * // Register listener
 * pulseMqttKit.addListener(MyMqttListener())
 * ```
 *
 * ## Thread Safety:
 * Callbacks are invoked on the coroutine scope provided by [PulseMqttKitBridge].
 * Ensure any UI updates or long-running operations are handled appropriately.
 *
 * @see [PulseMqttKit.addListener]
 * @see [PulseMqttKit.removeListener]
 * @see [CommandResult]
 * @see [TopicMessage]
 */
interface MqttUpdatesListener {
    /**
     * Called when a command is submitted for execution.
     *
     * @param command The command that was submitted
     */
    fun onCommandSubmitted(command: MqttCommand) {}

    /**
     * Called when a command completes successfully.
     *
     * @param command The command that succeeded
     * @param result Success result containing execution metadata
     */
    fun onCommandSuccess(command: MqttCommand, result: CommandResult.Success) {}

    /**
     * Called when a command fails after exhausting retries.
     *
     * @param command The command that failed
     * @param result Failure result containing error information
     */
    fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {}

    /**
     * Called when a command is ignored due to current state.
     *
     * Examples: Attempting to connect when already connected,
     * attempting to disconnect when already disconnected.
     *
     * @param command The command that was ignored
     * @param result Ignored result containing reason
     */
    fun onCommandIgnored(command: MqttCommand, result: CommandResult.Ignored) {}

    /**
     * Called when a command returns a None result.
     *
     * Typically occurs when MQTT client is null or unavailable.
     *
     * @param command The command that returned None
     * @param result None result
     */
    fun onCommandNone(command: MqttCommand, result: CommandResult.None) {}

    /**
     * Called when connection to the MQTT broker is lost unexpectedly.
     *
     * If automatic reconnection is enabled in [ConnectionOptions],
     * the library will attempt to reconnect automatically.
     *
     * @param cause The throwable that caused connection loss, or null if unknown
     */
    fun onMqttConnectionLost(cause: Throwable?) {}

    /**
     * Called when a message is received on a subscribed topic.
     *
     * If the topic has a registered [TopicTypeConfig], the message will be
     * deserialized and available in [topicMessage]. Otherwise, only raw
     * topic and payload are provided.
     *
     * @param topic The topic on which message was received
     * @param payload The raw message payload as string
     * @param topicMessage Deserialized message with type information, or null if deserialization failed
     */
    fun onMqttMessageReceived(
        topic: String?,
        payload: String?,
        topicMessage: TopicMessage<*>? = null
    ) {}

    /**
     * Called when message delivery to the broker is confirmed.
     *
     * Only relevant for QoS 1 and QoS 2 messages.
     *
     * @param token Unique token identifying the delivered message
     */
    fun onMqttDeliveryComplete(token: String) {}

    /**
     * Called when connection to the broker is established or re-established.
     *
     * If auto-subscription is enabled, subscriptions will be restored automatically
     * after this callback.
     *
     * @param reconnect `true` if this is a reconnection, `false` for initial connection
     * @param serverUri The server URI connected to
     */
    fun onMqttConnectComplete(reconnect: Boolean, serverUri: String?) {}

    /**
     * Called when internet connectivity status changes.
     *
     * Only called if network monitoring is enabled in configuration.
     *
     * @param isConnected `true` if internet is available, `false` otherwise
     */
    fun onInternetConnectionStatusChanged(isConnected: Boolean) {}
}
