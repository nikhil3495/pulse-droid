
package com.zomato.pulsemqtt.mqttClient

import com.zomato.pulsemqtt.MqttMessageTypeManager
import com.zomato.pulsemqtt.MqttUpdatesListenerManager
import com.zomato.pulsemqtt.PulseMqttKitBridge
import com.zomato.pulsemqtt.TopicMessage
import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.QOSLevel
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ZMqttMessage
import kotlinx.coroutines.suspendCancellableCoroutine
import org.eclipse.paho.client.mqttv3.IMqttActionListener
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken
import org.eclipse.paho.client.mqttv3.IMqttToken
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended
import org.eclipse.paho.client.mqttv3.MqttConnectOptions
import org.eclipse.paho.client.mqttv3.MqttMessage
import kotlin.coroutines.resume

/**
 * Internal MQTT client wrapper that handles Paho MQTT client operations.
 *
 * Manages connection lifecycle, topic subscriptions, message publishing, and type-safe
 * message deserialization. All operations are exposed as suspend functions that return
 * [CommandResult].
 */
internal class AndroidMqttClientInternal(
    private val listenerManager: MqttUpdatesListenerManager?,
    bridge: PulseMqttKitBridge
) {

    private var pahoClient: ZPahoMqttClient? = null
    var connectionOptions: ConnectionOptions? = null
    val isConnected get() = pahoClient?.isConnected
    val isConnecting get() = pahoClient?.isConnecting

    private val mqttMessageTypeManager = MqttMessageTypeManager(bridge)

    /**
     * Registers a topic configuration for type-safe message deserialization.
     */
    fun registerTopicConfig(topic: String, config: TopicTypeConfig<*>) {
        mqttMessageTypeManager.registerType(topic, config)
    }

    /**
     * Unregisters a topic configuration, stopping type-safe deserialization for that topic.
     */
    fun unregisterTopicConfig(topic: String) {
        mqttMessageTypeManager.unregisterType(topic)
    }

    /**
     * Disconnects from the MQTT broker with the specified quiesce timeout.
     *
     * @param quiesceTimeout Time in milliseconds to wait for pending operations
     * @param userContext Optional user context passed back in result
     * @param commandId Unique command identifier for tracking
     * @return [CommandResult] indicating success or failure
     */
    suspend fun disconnect(
        quiesceTimeout: Long,
        userContext: Any?,
        commandId: String?
    ): CommandResult {
        return suspendCancellableCoroutine { cont ->
            try {
                pahoClient?.disconnect(quiesceTimeout, userContext, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        if (cont.isActive) {
                            cont.resume(
                                CommandResult.Success(
                                    totalTimeMillis = 0L,
                                    data = CommandResultData(
                                        userContext = asyncActionToken?.userContext ?: userContext,
                                        commandId = commandId
                                    )
                                )
                            )
                        }
                    }

                    override fun onFailure(asyncActionToken: IMqttToken?, exception: Throwable?) {
                        if (cont.isActive) {
                            cont.resume(
                                CommandResult.Failure(
                                    data = CommandResultData(
                                        userContext = asyncActionToken?.userContext ?: userContext,
                                        commandId = commandId
                                    ),
                                    error = asyncActionToken?.exception ?: exception
                                        ?: Throwable("Disconnect failed with exception"),
                                    totalTimeMillis = 0L
                                )
                            )
                        }
                    }
                })
            } catch (t: Throwable) {
                if (cont.isActive) {
                    cont.resume(
                        CommandResult.Failure(
                            error = t,
                            data = CommandResultData(
                                userContext = userContext,
                                commandId = commandId
                            ),
                            totalTimeMillis = 0L
                        )
                    )
                }
            }
        }
    }

    /**
     * Unsubscribes from the specified MQTT topics.
     *
     * @param topics List of topic filters to unsubscribe from
     * @param userContext Optional user context passed back in result
     * @param commandId Unique command identifier for tracking
     * @return [CommandResult] indicating success or failure
     */
    suspend fun unsubscribe(
        topics: List<String>,
        userContext: Any?,
        commandId: String?
    ): CommandResult {
        return suspendCancellableCoroutine { cont ->
            try {
                pahoClient?.unsubscribe(
                    topics.toTypedArray(),
                    userContext,
                    object : IMqttActionListener {
                        override fun onSuccess(asyncActionToken: IMqttToken?) {
                            if (cont.isActive) {
                                topics.forEach {
                                    unregisterTopicConfig(it)
                                }

                                cont.resume(
                                    CommandResult.Success(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        metadata = mapOf("topics" to arrayListOf(topics)),
                                        totalTimeMillis = 0L
                                    )
                                )
                            }
                        }

                        override fun onFailure(
                            asyncActionToken: IMqttToken?,
                            exception: Throwable?
                        ) {
                            if (cont.isActive) {
                                cont.resume(
                                    CommandResult.Failure(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        metadata = mapOf("topics" to arrayListOf(topics)),
                                        error = asyncActionToken?.exception ?: exception
                                            ?: Throwable(),
                                        totalTimeMillis = 0L
                                    )
                                )
                            }
                        }
                    })
            } catch (t: Throwable) {
                if (cont.isActive) {
                    cont.resume(
                        CommandResult.Failure(
                            error = t,
                            data = CommandResultData(
                                userContext = userContext,
                                commandId = commandId
                            ),
                            metadata = mapOf("topics" to arrayListOf(topics)),
                            totalTimeMillis = 0L
                        )
                    )
                }
            }
        }
    }

    /**
     * Subscribes to multiple MQTT topics with their respective configurations.
     *
     * @param topicConfigs Map of topic filters to their type configurations
     * @param userContext Optional user context passed back in result
     * @param commandId Unique command identifier for tracking
     * @return [CommandResult] indicating success or failure
     */
    suspend fun subscribeToMultipleTopics(
        topicConfigs: Map<String, TopicTypeConfig<*>>,
        userContext: Any?,
        commandId: String?
    ): CommandResult {
        return suspendCancellableCoroutine { cont ->
            try {
                pahoClient?.subscribe(
                    topicConfigs.keys.toTypedArray(),
                    topicConfigs.values.map { it.qosLevel.value }.toIntArray(),
                    userContext,
                    object : IMqttActionListener {
                        override fun onSuccess(asyncActionToken: IMqttToken?) {
                            if (cont.isActive) {
                                topicConfigs.forEach { (topic, config) ->
                                    registerTopicConfig(topic, config)
                                }
                                cont.resume(
                                    CommandResult.Success(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        totalTimeMillis = 0L,
                                        metadata = mapOf(
                                            "topics" to topicConfigs.keys,
                                            "qos" to topicConfigs.values.map { it.qosLevel.value }
                                        )
                                    )
                                )
                            }
                        }

                        override fun onFailure(
                            asyncActionToken: IMqttToken?,
                            exception: Throwable?
                        ) {
                            if (cont.isActive) {
                                cont.resume(
                                    CommandResult.Failure(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        metadata = mapOf(
                                            "topics" to topicConfigs.keys,
                                            "qos" to topicConfigs.values.map { it.qosLevel.value }
                                        ),
                                        error = asyncActionToken?.exception ?: exception
                                            ?: Exception("Subscribe failed"),
                                        totalTimeMillis = 0L,
                                        attempt = 1
                                    )
                                )
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                if (cont.isActive) {
                    cont.resume(
                        CommandResult.Failure(
                            error = t,
                            data = CommandResultData(
                                userContext = userContext,
                                commandId = commandId
                            ),
                            metadata = mapOf(
                                "topics" to topicConfigs.keys,
                                "qos" to topicConfigs.values.map { it.qosLevel.value }
                            ),
                            totalTimeMillis = 0L,
                            attempt = 1
                        )
                    )
                }
            }
        }
    }

    /**
     * Publishes a message to the specified MQTT topic.
     *
     * @param message The message to publish containing topic and payload
     * @param qos Quality of Service level for message delivery
     * @param userContext Optional user context passed back in result
     * @param commandId Unique command identifier for tracking
     * @return [CommandResult] indicating success or failure
     */
    suspend fun publish(
        message: ZMqttMessage,
        qos: QOSLevel,
        userContext: Any?,
        commandId: String?
    ): CommandResult {
        return suspendCancellableCoroutine { cont ->
            try {
                pahoClient?.publish(
                    message.topic,
                    message.payload.toByteArray(),
                    qos.value,
                    false,
                    userContext,
                    object : IMqttActionListener {
                        override fun onSuccess(asyncActionToken: IMqttToken?) {
                            if (cont.isActive) {
                                cont.resume(
                                    CommandResult.Success(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        metadata = mapOf("topic" to message.topic, "qos" to qos),
                                        totalTimeMillis = 0L
                                    )
                                )
                            }
                        }

                        override fun onFailure(
                            asyncActionToken: IMqttToken?,
                            exception: Throwable?
                        ) {
                            if (cont.isActive) {
                                cont.resume(
                                    CommandResult.Failure(
                                        data = CommandResultData(
                                            userContext = asyncActionToken?.userContext
                                                ?: userContext,
                                            commandId = commandId
                                        ),
                                        metadata = mapOf("topic" to message.topic, "qos" to qos),
                                        error = asyncActionToken?.exception ?: exception
                                            ?: Exception("Publish failed"),
                                        totalTimeMillis = 0L,
                                        attempt = 1
                                    )
                                )
                            }
                        }
                    }
                )
            } catch (t: Throwable) {
                if (cont.isActive) {
                    cont.resume(
                        CommandResult.Failure(
                            data = CommandResultData(
                                userContext = userContext,
                                commandId = commandId
                            ),
                            error = t,
                            metadata = mapOf("topic" to message.topic, "qos" to qos),
                            totalTimeMillis = 0L,
                            attempt = 1
                        )
                    )
                }
            }
        }
    }

    /**
     * Establishes a connection to the MQTT broker with the specified options.
     *
     * Initializes the Paho MQTT client if needed and sets up callbacks for connection
     * events, message arrival, and delivery confirmation.
     *
     * @param options Connection configuration including broker URI, credentials, and settings
     * @param userContext Optional user context passed back in result
     * @param commandId Unique command identifier for tracking
     * @return [CommandResult] indicating success or failure
     */
    suspend fun connect(
        options: ConnectionOptions,
        userContext: Any?,
        commandId: String?
    ): CommandResult {
        this.connectionOptions = options
        val connectOptions = MqttConnectOptions().apply {
            isCleanSession = options.cleanSession
            isAutomaticReconnect = options.automaticReconnect
            connectionTimeout = options.connectionTimeoutSeconds
            keepAliveInterval = options.keepAliveIntervalSeconds
            options.username?.let { userName = it }
            options.password?.let { password = it.toCharArray() }
            if (options.willTopic != null && options.willMessage != null) {
                setWill(
                    options.willTopic,
                    options.willMessage.toByteArray(),
                    options.willQos,
                    options.willRetain
                )
            }
        }

        if (pahoClient == null) {
            pahoClient = ZPahoMqttClient(
                options.serverUri, options.clientId
            ).also { client ->
                client.setCallback(object : MqttCallbackExtended {
                    override fun connectionLost(cause: Throwable?) {
                        listenerManager?.notifyConnectionLost(cause)
                    }

                    override fun messageArrived(topic: String?, message: MqttMessage?) {
                        message ?: return
                        val payloadString = String(message.payload, charset("UTF-8"))

                        val deserializedMessage = topic?.let {
                            mqttMessageTypeManager.deserializeMessage(it, payloadString)
                        } ?: TopicMessage.Plain(payloadString)

                        listenerManager?.notifyMessageReceived(
                            topic,
                            payloadString,
                            deserializedMessage
                        )
                    }

                    override fun deliveryComplete(token: IMqttDeliveryToken?) {
                        listenerManager?.notifyDeliveryComplete(token.toString())
                    }

                    override fun connectComplete(
                        reconnect: Boolean,
                        serverURI: String?
                    ) {
                        listenerManager?.notifyConnectComplete(reconnect, serverURI)
                    }
                })
            }
        }

        return suspendCancellableCoroutine { cont ->
            try {
                pahoClient?.connect(connectOptions, userContext, object : IMqttActionListener {
                    override fun onSuccess(asyncActionToken: IMqttToken?) {
                        if (cont.isActive) {
                            cont.resume(
                                CommandResult.Success(
                                    totalTimeMillis = 0,
                                    data = CommandResultData(
                                        userContext = asyncActionToken?.userContext ?: userContext,
                                        commandId = commandId
                                    )
                                )
                            )
                        }
                    }

                    override fun onFailure(
                        asyncActionToken: IMqttToken?,
                        exception: Throwable?
                    ) {
                        if (cont.isActive) {
                            cont.resume(
                                CommandResult.Failure(
                                    error = asyncActionToken?.exception ?: exception ?: Throwable(),
                                    totalTimeMillis = 0,
                                    data = CommandResultData(
                                        userContext = asyncActionToken?.userContext ?: userContext,
                                        commandId = commandId
                                    )
                                )
                            )
                        }
                    }
                })
            } catch (e: Throwable) {
                if (cont.isActive) {
                    cont.resume(
                        CommandResult.Failure(
                            error = e,
                            totalTimeMillis = 0,
                            data = CommandResultData(
                                userContext = userContext,
                                commandId = commandId
                            )
                        )
                    )
                }
            }
        }
    }
}
