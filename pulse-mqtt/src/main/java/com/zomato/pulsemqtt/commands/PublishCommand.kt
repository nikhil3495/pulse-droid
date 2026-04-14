package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.QOSLevel
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.data.ZMqttMessage
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy
import com.zomato.pulsemqtt.utils.MqttTopicValidator

/**
 * Command to publish a message to an MQTT topic.
 *
 * This command publishes a message to the specified topic with the chosen
 * Quality of Service (QoS) level. The command supports retry policies for
 * handling transient failures.
 *
 * ## Usage Example:
 * ```kotlin
 * // Create a message
 * val message = ZMqttMessage(
 *     topic = "orders/123/status",
 *     payload = """{"orderId": "123", "status": "delivered"}"""
 * )
 *
 * // Publish with QoS 1 and retry policy
 * val publishCommand = PublishCommand(
 *     message = message,
 *     qos = QOSLevel.QOS_1,
 *     retryPolicy = RetryPolicy.exponential(
 *         maxRetries = 3,
 *         baseDelayMillis = 1000
 *     )
 * )
 *
 * pulseMqttKit.submitCommand(publishCommand)
 * ```
 *
 * ## Message Payload:
 * The payload should be a valid UTF-8 encoded string. For structured data,
 * serialize to JSON before publishing:
 * ```kotlin
 * val orderUpdate = OrderUpdate(orderId = "123", status = "delivered")
 * val payload = gson.toJson(orderUpdate)
 * val message = ZMqttMessage(topic = "orders/123/status", payload = payload)
 * ```
 *
 *
 * ## Thread Safety:
 * This command is thread-safe and can be called from any thread.
 *
 * @param message The message to publish containing topic, payload, and optional retained flag
 * @param qos Quality of Service level for message delivery
 * @param userContext Optional context object passed back in callbacks
 * @param commandTimeoutMillis Maximum time to wait for publish completion (default: 60 seconds)
 * @param retryPolicy Policy for retrying failed publish attempts (default: no retries)
 * @param dependencies Commands that must complete before this one
 *
 * @see [ZMqttMessage]
 * @see [QOSLevel]
 * @see [RetryPolicy]
 */
class PublishCommand(
    private val message: ZMqttMessage,
    private val qos: QOSLevel,
    private val userContext: Any? = null,
    commandTimeoutMillis: Long = 60_000L,
    retryPolicy: RetryPolicy = RetryPolicy.none(),
    dependencies: MutableList<MqttCommand> = mutableListOf()
) : MqttCommand(
    retryPolicy = retryPolicy,
    type = CommandType.PUBLISH,
    commandTimeoutMillis = commandTimeoutMillis,
    dependencies = dependencies
) {
    /**
     * Validates the publish command.
     *
     * Ensures both topic and payload are not empty.
     *
     * @return `true` if message has valid topic and payload, `false` otherwise
     */
    override fun validate(): ValidationResult {
        if (message.payload.isEmpty()) {
            return ValidationResult.Invalid("Message payload cannot be empty")
        }

        val payloadSize = message.payload.toByteArray().size
        if (payloadSize > message.limits.maxMessageSize) {
            return ValidationResult.Invalid(
                "Message payload exceeds maximum size of ${message.limits.maxMessageSize} bytes (actual: $payloadSize bytes)"
            )
        }

        val validation = MqttTopicValidator.validatePublishTopics(listOf(message.topic))
        return validation
    }

    /**
     * Executes the message publication.
     *
     * Publishes the message to the broker with the specified QoS level.
     *
     * @param mqttClient The MQTT client to use for publishing
     * @param activeSubscriptions Current subscription state (not used by this command)
     * @return [CommandResult] indicating success or failure
     */
    override suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult {
        return try {
            // Publish the message with specified QoS
            val result = mqttClient?.publish(
                message, qos, userContext, id
            ) ?: CommandResult.None(totalTimeMillis = 0L)

            result
        } catch (t: Throwable) {
            CommandResult.Failure(
                error = t,
                data = CommandResultData(
                    userContext = userContext,
                    commandId = id
                ),
                totalTimeMillis = 0L
            )
        }
    }
}
