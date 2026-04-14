package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose

/**
 * Configuration options for establishing an MQTT connection.
 * This data class encapsulates all parameters needed to connect to an MQTT broker,
 * including authentication, connection behavior, Last Will and Testament (LWT), and
 * auto-subscription settings.
 *
 * ## Usage Example:
 * ```kotlin
 * val connectionOptions = ConnectionOptions(
 *     serverUri = "tcp://broker.example.com:1883",
 *     clientId = "rider-app-${userId}",
 *     username = "mqtt_user",
 *     password = "secure_password",
 *     cleanSession = false,
 *     automaticReconnect = true,
 *     keepAliveIntervalSeconds = 60,
 *     connectionTimeoutSeconds = 30,
 *     autoSubscriptionConfig = AutoSubscriptionConfig(enabled = true)
 * )
 * ```
 *
 * ## Server URI Formats:
 * - TCP: `tcp://broker.example.com:1883`
 * - WebSocket: `ws://broker.example.com:9001`
 * - WebSocket Secure: `wss://broker.example.com:9443`
 *
 * @property serverUri MQTT broker URI (required, supports tcp://, ssl://, ws://, wss://)
 * @property clientId Unique client identifier (required, max 23 characters for MQTT 3.1)
 * @property username Authentication username (optional)
 * @property password Authentication password (optional)
 * @property connectionTimeoutSeconds Maximum time to wait for connection (default: 60 seconds)
 * @property keepAliveIntervalSeconds Interval for keep-alive ping messages (default: 30 seconds)
 * @property cleanSession Whether to start with a clean session (default: false)
 * @property automaticReconnect Enable automatic reconnection on connection loss (default: false)
 * @property willTopic Topic to publish Last Will message (optional)
 * @property willMessage Message content for Last Will (optional)
 * @property willQos QoS level for Last Will message (default: 1)
 * @property willRetain Whether Last Will message should be retained (default: false)
 * @property autoSubscriptionConfig Configuration for automatic topic resubscription
 *
 * @see [AutoSubscriptionConfig]
 * @see [ConnectCommand]
 */
data class ConnectionOptions(
    @Expose val serverUri: String,
    @Expose val clientId: String,
    @Expose val username: String? = null,
    @Transient val password: String? = null,
    @Expose val connectionTimeoutSeconds: Int = 60,
    @Expose val keepAliveIntervalSeconds: Int = 30,
    @Expose val cleanSession: Boolean = false,
    @Expose val automaticReconnect: Boolean = false,
    @Expose val willTopic: String? = null,
    @Expose val willMessage: String? = null,
    @Expose val willQos: Int = 1,
    @Expose val willRetain: Boolean = false,
    @Expose val autoSubscriptionConfig: AutoSubscriptionConfig = AutoSubscriptionConfig()
) {
    override fun toString(): String {
        return "ConnectionOptions(serverUri=$serverUri, clientId=$clientId, " +
            "hasCredentials=${username != null && password != null})"
    }
}
