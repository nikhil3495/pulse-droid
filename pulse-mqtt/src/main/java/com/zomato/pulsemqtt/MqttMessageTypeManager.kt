
package com.zomato.pulsemqtt

import com.zomato.pulsemqtt.data.TopicTypeConfig

/**
 * Sealed class representing the result of message deserialization.
 *
 * @param T The type of the deserialized message data
 */
sealed class TopicMessage<T> {
    /**
     * Successfully deserialized message with typed data.
     */
    data class Deserialized<T>(val data: T) : TopicMessage<T>()

    /**
     * Plain string message when no type mapping exists for the topic.
     */
    data class Plain(val message: String) : TopicMessage<Nothing>()

    /**
     * Deserialization failed with error.
     */
    data class Error(val message: String, val error: Throwable) : TopicMessage<Nothing>()
}

/**
 * Manages type mappings for MQTT topics and handles message deserialization.
 *
 * Maintains a registry of topic-to-type configurations and deserializes incoming
 * messages using Gson based on registered types.
 */
internal class MqttMessageTypeManager(bridge: PulseMqttKitBridge) {

    private val topicTypeMap = mutableMapOf<String, TopicTypeConfig<*>>()
    private val maxPayloadSize = 256 * 1024 // 256 KB

    private val gson = bridge.getAppGson()

    /**
     * Registers a type configuration for a topic.
     */
    @Synchronized
    fun registerType(topic: String, config: TopicTypeConfig<*>) {
        if (topicTypeMap.containsKey(topic).not()) {
            topicTypeMap[topic] = config
        }
    }

    /**
     * Unregisters the type configuration for a topic.
     */
    @Synchronized
    fun unregisterType(topic: String) {
        topicTypeMap.remove(topic)
    }

    /**
     * Retrieves the message type class for a given topic.
     *
     * @return The message type class or null if no mapping exists
     */
    @Synchronized
    fun getMessageTypeForTopic(topic: String): Class<*>? {
        return topicTypeMap[topic]?.messageType
    }

    /**
     * Clears all registered topic type mappings.
     */
    @Synchronized
    fun clear() {
        topicTypeMap.clear()
    }

    /**
     * Deserializes a message payload based on the topic's registered type.
     *
     * @param topic The MQTT topic the message was received on
     * @param payload The message payload as string
     * @return [TopicMessage.Deserialized] if successful, [TopicMessage.Plain] if no type mapping,
     *         or [TopicMessage.Error] if deserialization fails
     */
    fun deserializeMessage(topic: String, payload: String): TopicMessage<*> {
        return try {
            if (payload.length > maxPayloadSize) {
                return TopicMessage.Error(
                    payload.take(1000),
                    IllegalArgumentException("Payload exceeds maximum size")
                )
            }
            val messageType = getMessageTypeForTopic(topic)
            if (messageType != null) {
                try {
                    val data = gson?.fromJson(payload, messageType)
                    TopicMessage.Deserialized(data)
                } catch (throwable: Throwable) {
                    TopicMessage.Error(payload, throwable)
                }
            } else {
                TopicMessage.Plain(payload)
            }
        } catch (throwable: Throwable) {
            TopicMessage.Error(payload, throwable)
        }
    }
}
