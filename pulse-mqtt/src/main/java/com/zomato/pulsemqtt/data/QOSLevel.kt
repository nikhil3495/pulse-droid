package com.zomato.pulsemqtt.data

/**
 * MQTT Quality of Service (QoS) levels for message delivery.
 *
 * QoS levels define the guarantee of message delivery between client and broker.
 * Higher QoS levels provide stronger delivery guarantees but incur more overhead.
 *
 *
 * @property value The numeric QoS level (0, 1, or 2)
 *
 * @see [PublishCommand]
 * @see [TopicTypeConfig]
 */
enum class QOSLevel(val value: Int) {
    /** At most once delivery - fire and forget (fastest) */
    QOS_0(0),

    /** At least once delivery - acknowledged (moderate) */
    QOS_1(1),

    /** Exactly once delivery - guaranteed (slowest) */
    QOS_2(2)
}
