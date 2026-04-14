package com.zomato.pulsemqttapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.zomato.pulsemqtt.PulseMqttKit
import com.zomato.pulsemqtt.TopicMessage
import com.zomato.pulsemqtt.commands.ConnectCommand
import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.commands.PublishCommand
import com.zomato.pulsemqtt.commands.SubscribeCommand
import com.zomato.pulsemqtt.data.AutoSubscriptionConfig
import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.MqttExceptionCode
import com.zomato.pulsemqtt.data.QOSLevel
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ZMqttMessage
import com.zomato.pulsemqtt.listeners.MqttUpdatesListener
import com.zomato.pulsemqtt.policies.RetryPolicy
import com.zomato.pulsemqttapp.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : AppCompatActivity(), MqttUpdatesListener {

    private var binding: ActivityMainBinding? = null
    private var subscribedTopic: String? = null
    private var pulseMqttKit = PulseMqttKit()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding?.root)
        pulseMqttKit.initialize(this, PulseMqttKitBridgeImpl())
        pulseMqttKit.addListener(this)

        binding?.publishBtn?.setOnClickListener {
            val commandId = UUID.randomUUID().toString()
            if (subscribedTopic.isNullOrEmpty()) return@setOnClickListener
            pulseMqttKit.submitCommand(
                PublishCommand(
                    message = ZMqttMessage(
                        topic = subscribedTopic!!,
                        payload = binding?.message?.text?.toString() ?: ""
                    ),
                    userContext = commandId,
                    qos = QOSLevel.QOS_0
                )
            )
        }

        binding?.subscribeBtn?.setOnClickListener {
            subscribedTopic = binding?.subscribeTopic?.text?.toString()
            if (subscribedTopic.isNullOrEmpty()) return@setOnClickListener
            pulseMqttKit.submitCommand(
                SubscribeCommand(
                    topicConfigs = hashMapOf<String, TopicTypeConfig<*>>().apply {
                        put(
                            subscribedTopic!!,
                            TopicTypeConfig(
                                qosLevel = QOSLevel.QOS_0,
                                messageType = String::class.java
                            )
                        )
                    }
                )
            )
        }

        binding?.connectBtn?.setOnClickListener {
            pulseMqttKit.submitCommand(
                ConnectCommand(
                    connectionOptions = ConnectionOptions(
                        username = binding?.username?.text?.toString(),
                        password = binding?.password?.text?.toString(),
                        clientId = binding?.id?.text?.toString() ?: "",
                        connectionTimeoutSeconds = 120,
                        keepAliveIntervalSeconds = 60,
                        serverUri = binding?.serverUri?.text?.toString() ?: "",
                        autoSubscriptionConfig = AutoSubscriptionConfig(
                            enabled = false
                        )
                    ),
                    retryPolicy = RetryPolicy.exponential(
                        maxRetries = 3, baseDelayMillis = 2000,
                        excludedExceptionCodes = hashSetOf(
                            MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED,
                            MqttExceptionCode.CONNECT_ALREADY_IN_PROGRESS
                        )
                    )
                )
            )
        }
    }

    override fun onCommandSuccess(command: MqttCommand, result: CommandResult.Success) {
        super.onCommandSuccess(command, result)
        lifecycleScope.launch(Dispatchers.Main) {
            binding?.status?.text = "Status: Success of command type: ${command?.type}"
        }
    }

    override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
        super.onCommandFailure(command, result)
        lifecycleScope.launch(Dispatchers.Main) {
            binding?.status?.text =
                "Status: Failure of command type: ${command?.type} and reason is: ${result.error} "
        }
    }

    override fun onCommandIgnored(command: MqttCommand, result: CommandResult.Ignored) {
        super.onCommandIgnored(command, result)
        lifecycleScope.launch(Dispatchers.Main) {
            binding?.status?.text =
                "Status: Ignored of command type: ${command?.type} and reason is: ${result.reason}"
        }
    }

    override fun onMqttConnectionLost(cause: Throwable?) {
        super.onMqttConnectionLost(cause)
        lifecycleScope.launch(Dispatchers.Main) {
            binding?.status?.text = "Status: Connection Lost due to: ${cause?.cause}"
        }
    }

    override fun onMqttMessageReceived(
        topic: String?,
        payload: String?,
        topicMessage: TopicMessage<*>?
    ) {
        super.onMqttMessageReceived(topic, payload, topicMessage)
        lifecycleScope.launch(Dispatchers.Main) {
            binding?.msgReceivedTv?.text = "Message: $payload on topic: $topic"
        }
    }

    override fun onMqttDeliveryComplete(token: String) {
        super.onMqttDeliveryComplete(token)
    }

    override fun onMqttConnectComplete(reconnect: Boolean, serverUri: String?) {
        super.onMqttConnectComplete(reconnect, serverUri)
    }

    override fun onDestroy() {
        super.onDestroy()
        pulseMqttKit.shutDown()
        pulseMqttKit.removeListener(this)
    }
}
