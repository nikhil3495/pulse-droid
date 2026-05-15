package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy
import com.zomato.pulsemqtt.utils.MqttTopicValidator

/**
 * Command to subscribe to one or more MQTT topics.
 *
 * This command subscribes to topics with type-safe message deserialization.
 * Each topic is configured with its expected message type, QoS level, and
 * optional message handler.
 *
 * ## Usage Example:
 * ```kotlin
 * // Define message types
 * data class OrderUpdate(val orderId: String, val status: String)
 * data class RiderLocation(val lat: Double, val lon: Double)
 *
 * val subscribeCommand = SubscribeCommand(
 *     topicConfigs = mapOf(
 *         "orders/updates" to TopicTypeConfig(
 *             type = OrderUpdate::class.java,
 *             qos = QOSLevel.QOS_1
 *         ),
 *         "rider/location" to TopicTypeConfig(
 *             type = RiderLocation::class.java,
 *             qos = QOSLevel.QOS_0
 *         )
 *     ),
 *     retryPolicy = RetryPolicy.exponential(
 *         maxRetries = 3,
 *         baseDelayMillis = 1000
 *     )
 * )
 *
 * pulseMqttKit.submitCommand(subscribeCommand)
 * ```
 *
 *
 * ## Type-Safe Deserialization:
 * Messages received on subscribed topics are automatically deserialized to the
 * specified type using Gson. Invalid messages that can't be deserialized are
 * logged as errors and not delivered to listeners.
 *
 * ## Auto-Subscription:
 * If auto-subscription is enabled in [ConnectionOptions], subscriptions are
 * automatically re-established after reconnection, eliminating the need to
 * manually resubscribe after network disruptions.
 *
 * ## Thread Safety:
 * This command is thread-safe and can be called from any thread. Message callbacks
 * are invoked on the custom coroutine scope provided by [PulseMqttKitBridge].
 *
 * @param retryPolicy Policy for retrying failed subscription attempts (default: no retries)
 * @param topicConfigs Map of topic filters to their type configurations
 * @param commandTimeoutMillis Maximum time to wait for subscription (default: 60 seconds)
 * @param dependencies Commands that must complete before this one
 * @param userContext Optional context object passed back in callbacks
 *
 * @see [TopicTypeConfig]
 * @see [UnsubscribeCommand]
 * @see [QOSLevel]
 * @see [RetryPolicy]
 */
class SubscribeCommand(
    retryPolicy: RetryPolicy = RetryPolicy.none(),
    val topicConfigs: Map<String, TopicTypeConfig<*>>,
    commandTimeoutMillis: Long = 60_000L,
    dependencies: MutableList<MqttCommand> = mutableListOf(),
    private val userContext: Any? = null
) : MqttCommand(
    type = CommandType.SUBSCRIBE,
    retryPolicy = retryPolicy,
    commandTimeoutMillis = commandTimeoutMillis,
    dependencies = dependencies
) {

    /**
     * Validates the subscription command.
     *
     * Ensures at least one topic configuration is provided.
     *
     * @return `true` if topic configurations are not empty, `false` otherwise
     */
    override fun validate(): ValidationResult {
        val validation = MqttTopicValidator.validateSubscribeTopics(topicConfigs.keys.toList())
        return validation
    }

    /**
     * Executes the subscription.
     *
     * Subscribes to all configured topics in a single operation. If successful,
     * the topics are added to the active subscriptions map for auto-resubscription.
     *
     * @param mqttClient The MQTT client to use for subscription
     * @param activeSubscriptions Map to track currently subscribed topics (updated on success)
     * @return [CommandResult] indicating success or failure
     */
    override suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult {
        return try {
            // Subscribe to all topics in the configuration
            val result = mqttClient?.subscribeToMultipleTopics(
                topicConfigs = topicConfigs,
                userContext = userContext, commandId = id
            ) ?: CommandResult.None(
                totalTimeMillis = 0L
            )
            result
        } catch (e: Throwable) {
            CommandResult.Failure(
                error = e,
                data = CommandResultData(
                    userContext = userContext,
                    commandId = id
                ),
                totalTimeMillis = 0L
            )
        }
    }
}
