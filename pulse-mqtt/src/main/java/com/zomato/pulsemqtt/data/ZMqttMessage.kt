package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose
import java.io.Serializable

/**
 * Represents an MQTT message for publishing.
 *
 * This class encapsulates the topic and payload of an MQTT message to be published
 * to the broker. Messages can also be marked as retained for persistence on the broker.
 *
 * ## Usage Example:
 * ```kotlin
 * // Simple text message
 * val statusMessage = ZMqttMessage(
 *     topic = "device/123/status",
 *     payload = "online"
 * )
 *
 * // Structured JSON message
 * data class OrderUpdate(val orderId: String, val status: String)
 * val orderUpdate = OrderUpdate("ORDER-123", "delivered")
 * val orderMessage = ZMqttMessage(
 *     topic = "orders/123/updates",
 *     payload = gson.toJson(orderUpdate)
 * )
 *
 * // Publish messages
 * val publishCommand = PublishCommand(
 *     message = orderMessage,
 *     qos = QOSLevel.QOS_1
 * )
 * pulseMqttKit.submitCommand(publishCommand)
 * ```
 *
 * @property topic The MQTT topic to publish to (required, non-empty)
 * @property payload The message payload as UTF-8 string (required, non-empty)
 *
 * @see [PublishCommand]
 * @see [QOSLevel]
 */
class ZMqttMessage(
    @Expose var topic: String,
    @Expose var payload: String,
    @Expose val limits: MqttLimits = MqttLimits()
) : Serializable
