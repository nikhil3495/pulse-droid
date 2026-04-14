package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy
import com.zomato.pulsemqtt.utils.ConnectionOptionsValidator

/**
 * Command to establish a connection to an MQTT broker.
 *
 * This command initiates a connection to the specified MQTT broker using the
 * provided connection options. It handles various connection scenarios including
 * duplicate connection attempts and connection-in-progress states.
 *
 * ## Usage Example:
 * ```kotlin
 * val connectCommand = ConnectCommand(
 *     connectionOptions = ConnectionOptions(
 *         serverUri = "tcp://broker.example.com:1883",
 *         clientId = "my-client-id",
 *         username = "user",
 *         password = "pass",
 *         cleanSession = false,
 *         automaticReconnect = true
 *     ),
 *     retryPolicy = RetryPolicy.exponential(
 *         maxRetries = 3,
 *         baseDelayMillis = 2000,
 *         excludedExceptionCodes = hashSetOf(
 *             MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED
 *         )
 *     )
 * )
 *
 * pulseMqttKit.submitCommand(connectCommand)
 * ```
 *
 * ## Connection Behavior:
 * - If already connected: Command is ignored with reason
 * - If connection in progress: Command is ignored with reason
 * - Otherwise: Initiates new connection attempt
 *
 * ## Auto-Subscription:
 * If `autoSubscriptionConfig.enabled` is true in [ConnectionOptions], the
 * library will automatically resubscribe to configured topics after connection.
 *
 * @param connectionOptions Configuration for the MQTT connection
 * @param retryPolicy Policy for retrying failed connection attempts (default: no retries)
 * @param commandTimeoutMillis Maximum time to wait for connection (default: 120 seconds)
 * @param dependencies Commands that must complete before this one
 * @param userContext Optional context object passed back in callbacks
 *
 * @see [ConnectionOptions]
 * @see [RetryPolicy]
 * @see [DisconnectCommand]
 */
class ConnectCommand(
    val connectionOptions: ConnectionOptions,
    retryPolicy: RetryPolicy = RetryPolicy.none(),
    commandTimeoutMillis: Long = 120_000L,
    dependencies: List<MqttCommand> = emptyList(),
    private val userContext: Any? = null
) : MqttCommand(
    type = CommandType.CONNECT,
    retryPolicy = retryPolicy,
    commandTimeoutMillis = commandTimeoutMillis,
    dependencies = dependencies
) {

    /**
     * Validates the connection options.
     *
     * Ensures that required fields (serverUri and clientId) are not blank.
     *
     * @return `true` if server URI and client ID are valid, `false` otherwise
     */
    override fun validate(): ValidationResult {
        val validation = ConnectionOptionsValidator.validate(connectionOptions)
        return validation
    }

    /**
     * Executes the connection attempt.
     *
     * Checks current connection state and either:
     * - Returns ignored result if already connected or connecting
     * - Attempts to establish new connection
     *
     * @param mqttClient The MQTT client to use for connection
     * @param activeSubscriptions Current subscription state (not used by this command)
     * @return [CommandResult] indicating success, failure, or ignored status
     */
    override suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult {
        // Check if already connected
        if (mqttClient?.isConnected == true) {
            return CommandResult.Ignored(
                reason = "Already connected to ${connectionOptions.serverUri}",
                totalTimeMillis = 0L,
                data = CommandResultData(userContext = userContext, commandId = id)
            )
        }
        // Check if connection attempt already in progress
        else if (mqttClient?.isConnecting == true) {
            return CommandResult.Ignored(
                reason = "Connection in progress to ${connectionOptions.serverUri}",
                totalTimeMillis = 0L,
                data = CommandResultData(userContext = userContext, commandId = id)
            )
        }
        // Attempt new connection
        else {
            return try {
                val result = mqttClient?.connect(
                    connectionOptions,
                    userContext = userContext,
                    commandId = id
                ) ?: CommandResult.None(
                    totalTimeMillis = 0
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

    /**
     * Returns a descriptive string for this command.
     *
     * @return Description including server URI and client ID
     */
    override fun getDescription(): String {
        return "Connect to ${connectionOptions.serverUri} with client ID ${connectionOptions.clientId}"
    }
}
