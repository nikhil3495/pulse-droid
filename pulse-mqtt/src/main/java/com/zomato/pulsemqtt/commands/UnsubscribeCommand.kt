package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy
import com.zomato.pulsemqtt.utils.MqttTopicValidator

/**
 * Command to unsubscribe from MQTT topics.
 *
 * This command removes subscriptions from specified topics or all currently
 * active subscriptions if no topics are specified. After unsubscription,
 * messages on those topics will no longer be received.
 *
 * ## Usage Examples:
 *
 * ### Unsubscribe from all topics:
 * ```kotlin
 * val unsubscribeCommand = UnsubscribeCommand(
 *     retryPolicy = RetryPolicy.sequential(
 *         maxRetries = 2,
 *         delayMillis = 1000
 *     )
 * )
 *
 * pulseMqttKit.submitCommand(unsubscribeCommand)
 * ```
 *
 * ### Unsubscribe from specific topics:
 * ```kotlin
 * val unsubscribeCommand = UnsubscribeCommand(
 *     topics = mutableListOf(
 *         "orders/+/updates",
 *         "rider/+/location"
 *     ),
 *     retryPolicy = RetryPolicy.none()
 * )
 *
 * pulseMqttKit.submitCommand(unsubscribeCommand)
 * ```
 *
 * ## Behavior:
 * - If [topics] list is empty: Unsubscribes from ALL currently active subscriptions
 * - If [topics] list contains topics: Unsubscribes from specified topics only + currently active subscriptions
 * - Topics not currently subscribed are ignored without error
 *
 * ## Thread Safety:
 * This command is thread-safe and can be called from any thread.
 *
 * @param topics List of topic filters to unsubscribe from. Empty list means unsubscribe from all.
 * @param retryPolicy Policy for retrying failed unsubscription attempts (default: no retries)
 * @param commandTimeoutMillis Maximum time to wait for unsubscription (default: 60 seconds)
 * @param dependencies Commands that must complete before this one
 * @param userContext Optional context object passed back in callbacks
 *
 * @see [SubscribeCommand]
 * @see [RetryPolicy]
 */
class UnsubscribeCommand(
    val topics: MutableList<String> = mutableListOf(),
    retryPolicy: RetryPolicy = RetryPolicy.none(),
    commandTimeoutMillis: Long = 60_000L,
    dependencies: List<MqttCommand> = emptyList(),
    private val userContext: Any? = null
) : MqttCommand(
    type = CommandType.UNSUBSCRIBE,
    retryPolicy = retryPolicy,
    commandTimeoutMillis = commandTimeoutMillis,
    dependencies = dependencies
) {

    override fun validate(): ValidationResult {
        val validation = MqttTopicValidator.validateSubscribeTopics(topics)
        return validation
    }

    /**
     * Executes the unsubscription.
     *
     * If no topics are specified in the command, it automatically includes all
     * currently active subscriptions. Removes subscribed topics from the active
     * subscriptions map upon successful unsubscription.
     *
     * @param mqttClient The MQTT client to use for unsubscription
     * @param activeSubscriptions Map of currently subscribed topics (cleared or updated on success)
     * @return [CommandResult] indicating success or failure
     */
    override suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult {
        return try {
            // If no topics specified, unsubscribe from all active subscriptions
            topics.addAll(activeSubscriptions.keys.toList())

            val result = mqttClient?.unsubscribe(topics, userContext = userContext, commandId = id)
                ?: CommandResult.None(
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
