package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy

/**
 * Command to disconnect from the MQTT broker.
 *
 * This command gracefully disconnects from the MQTT broker, allowing pending
 * operations to complete within the specified quiesce timeout before closing
 * the connection.
 *
 * ## Usage Example:
 * ```kotlin
 * val disconnectCommand = DisconnectCommand(
 *     quiesceTimeout = 5000L, // Allow 5 seconds for pending operations
 *     retryPolicy = RetryPolicy.sequential(
 *         maxRetries = 2,
 *         delayMillis = 1000
 *     )
 * )
 *
 * pulseMqttKit.submitCommand(disconnectCommand)
 * ```
 *
 * ## Disconnection Behavior:
 * - If not connected: Command is ignored with reason
 * - If connected or connecting: Attempts graceful disconnection
 * - Waits up to [quiesceTimeout] milliseconds for pending operations
 *
 * ## Quiesce Timeout:
 * The quiesce timeout allows time for:
 * - In-flight messages to be sent
 * - Acknowledgements to be received
 * - Clean disconnection handshake
 *
 * If timeout is 0, disconnection happens immediately without waiting.
 *
 * ## Post-Disconnect Actions:
 * After disconnection:
 * - All active subscriptions are maintained in memory
 * - If auto-subscription is enabled, topics will be resubscribed on reconnect
 * - Pending messages in flight may be lost if quiesce timeout is too short
 * - Network monitoring continues if enabled
 *
 * ## Thread Safety:
 * This command is thread-safe and can be called from any thread.
 *
 * @param retryPolicy Policy for retrying failed disconnect attempts (default: no retries)
 * @param commandTimeoutMillis Maximum time to wait for disconnection (default: 60 seconds)
 * @param quiesceTimeout Time in milliseconds to wait for pending operations before disconnecting (default: 0 for immediate)
 * @param userContext Optional context object passed back in callbacks
 * @param dependencies Commands that must complete before this one
 *
 * @see [ConnectCommand]
 * @see [RetryPolicy]
 */
class DisconnectCommand(
    retryPolicy: RetryPolicy = RetryPolicy.none(),
    commandTimeoutMillis: Long = 60_000L,
    private val quiesceTimeout: Long = 0,
    private val userContext: Any? = null,
    dependencies: MutableList<MqttCommand> = mutableListOf()
) : MqttCommand(
    type = CommandType.DISCONNECT,
    retryPolicy = retryPolicy,
    commandTimeoutMillis = commandTimeoutMillis,
    dependencies = dependencies
) {

    /**
     * Executes the disconnection.
     *
     * Checks if the client is currently connected and either:
     * - Returns ignored result if not connected
     * - Performs graceful disconnection with quiesce timeout if connected
     *
     * @param mqttClient The MQTT client to disconnect
     * @param activeSubscriptions Current subscription state (not modified by this command)
     * @return [CommandResult] indicating success, failure, or ignored status
     */
    override suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult {
        return if (mqttClient?.isConnected == false) {
            // Client is not connected, ignore the command
            CommandResult.Ignored(
                reason = "Client is not connected",
                totalTimeMillis = 0L,
                data = CommandResultData(userContext = userContext, commandId = id)
            )
        } else {
            // Client is connected or connecting, attempt disconnection
            return try {
                mqttClient?.disconnect(quiesceTimeout, userContext = userContext, commandId = id)
                    ?: CommandResult.None(totalTimeMillis = 0L)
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
}
