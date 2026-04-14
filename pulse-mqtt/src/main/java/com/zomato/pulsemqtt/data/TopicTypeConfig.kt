package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose
import java.io.Serializable

/**
 * Configuration for type-safe MQTT topic subscription.
 *
 * This class associates an MQTT topic with its expected message type, enabling
 * automatic deserialization of received messages into strongly-typed objects.
 * It also specifies the QoS level for subscription and optional message expiry.
 *
 * ## Usage Example:
 * ```kotlin
 * // Define message types
 * data class OrderUpdate(
 *     val orderId: String,
 *     val status: String,
 *     val timestamp: Long
 * )
 *
 * data class RiderLocation(
 *     val riderId: String,
 *     val latitude: Double,
 *     val longitude: Double
 * )
 *
 * // Create topic configurations
 * val orderConfig = TopicTypeConfig(
 *     messageType = OrderUpdate::class.java,
 *     qosLevel = QOSLevel.QOS_1,
 *     expiryTimeStamp = System.currentTimeMillis() + 3600000 // 1 hour expiry
 * )
 *
 * val locationConfig = TopicTypeConfig(
 *     messageType = RiderLocation::class.java,
 *     qosLevel = QOSLevel.QOS_0
 * )
 *
 * // Use in subscription
 * val subscribeCommand = SubscribeCommand(
 *     topicConfigs = mapOf(
 *         "orders/+/updates" to orderConfig,
 *         "rider/+/location" to locationConfig
 *     )
 * )
 * ```
 *
 * ## Type Safety Benefits:
 * - Compile-time type checking for message handlers
 * - Automatic JSON deserialization using Gson
 * - Eliminates manual parsing and type casting
 * - Reduces runtime errors from malformed messages
 *
 * ## Message Deserialization:
 * Messages are automatically deserialized using the Gson instance from
 * [PulseMqttKitBridge.getAppGson()]. Ensure your message types:
 * - Are properly annotated with @SerializedName if needed
 * - Have default values for optional fields
 * - Match the expected JSON structure
 *
 * ## Message Expiry:
 * The optional [expiryTimeStamp] allows subscriptions to expire automatically:
 * - Useful for temporary subscriptions (e.g., one-time notifications)
 * - Prevents stale subscriptions from accumulating
 * - Automatically unsubscribed when expiry time is reached
 *
 * @param T The type of messages expected on this topic
 * @property messageType The Java class of the expected message type
 * @property qosLevel The Quality of Service level for subscription
 * @property expiryTimeStamp Optional Unix timestamp when subscription should expire
 *
 * @see [QOSLevel]
 * @see [SubscribeCommand]
 * @see [PulseMqttKitBridge.getAppGson]
 */
class TopicTypeConfig<T>(
    @Expose val messageType: Class<T>?,
    @Expose val qosLevel: QOSLevel,
    @Expose val expiryTimeStamp: Long? = null
) : Serializable {

    /**
     * Compares this topic configuration with another for equality.
     *
     * Two configurations are equal if they have the same message type and QoS level.
     * Expiry timestamp is not considered in equality comparison.
     *
     * @param other The object to compare with
     * @return `true` if configurations are equal, `false` otherwise
     */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TopicTypeConfig<*>) return false
        return messageType == other.messageType && qosLevel == other.qosLevel
    }

    override fun hashCode(): Int {
        var result = expiryTimeStamp?.hashCode() ?: 0
        result = 31 * result + (messageType?.hashCode() ?: 0)
        result = 31 * result + qosLevel.hashCode()
        return result
    }
}
