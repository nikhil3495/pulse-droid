package com.zomato.pulsemqtt.commands

import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.policies.RetryPolicy
import java.util.UUID

/**
 * Abstract base class for all MQTT commands.
 *
 * Commands represent discrete MQTT operations (connect, disconnect, publish,
 * subscribe, unsubscribe) that can be queued, retried, and monitored. Each
 * command has a unique ID, retry policy, timeout, and optional dependencies.
 *
 * ## Command Lifecycle:
 * 1. Command is created with configuration
 * 2. Command is submitted via [PulseMqttKit.submitCommand]
 * 3. Command is validated via [validate]
 * 4. Command is marked as submitted via [markSubmitted]
 * 5. Command is executed via [execute] (potentially multiple times if retries are configured)
 * 6. Result is reported via [MqttUpdatesListener]
 *
 * ## Retry Behavior:
 * Commands can be configured with different retry policies:
 * - [NoRetryPolicy]: No retries, execute once
 * - [SequentialRetryPolicy]: Fixed delay between retries
 * - [ExponentialRetryPolicy]: Exponentially increasing delay
 * - [JitterRetryPolicy]: Adds randomness to avoid thundering herd
 *
 * @param id Unique identifier for this command instance
 * @param type The type of MQTT operation (CONNECT, DISCONNECT, etc.)
 * @param retryPolicy Policy controlling retry behavior on failure
 * @param commandTimeoutMillis Maximum time allowed for command execution
 * @param dependencies List of commands that must complete before this one
 * @param metadata Additional custom data associated with this command
 *
 * @see [ConnectCommand]
 * @see [DisconnectCommand]
 * @see [PublishCommand]
 * @see [SubscribeCommand]
 * @see [UnsubscribeCommand]
 * @see [RetryPolicy]
 */
abstract class MqttCommand(
    val id: String = UUID.randomUUID().toString(),
    val type: CommandType,
    val retryPolicy: RetryPolicy,
    val commandTimeoutMillis: Long,
    val dependencies: List<MqttCommand> = emptyList(),
    val metadata: Map<String, Any> = emptyMap()
) {

    /** Timestamp when command was submitted for execution */
    private var submittedAt: Long = 0

    /**
     * Marks the command as submitted and records the submission timestamp.
     *
     * Called internally when the command enters the execution queue.
     * Used for calculating total execution time.
     */
    fun markSubmitted() {
        submittedAt = System.currentTimeMillis()
    }

    /**
     * Returns the elapsed time since command submission.
     *
     * @return Time in milliseconds since [markSubmitted] was called,
     *         or 0 if not yet submitted
     */
    fun getTimeSinceSubmissionMillis(): Long {
        return if (submittedAt > 0) {
            System.currentTimeMillis() - submittedAt
        } else {
            0L
        }
    }

    /**
     * Executes the MQTT command.
     *
     * This method is called internally by the command handler. Implementations
     * should perform the actual MQTT operation and return an appropriate result.
     *
     * @param mqttClient The MQTT client to use for execution
     * @param activeSubscriptions Map of currently active topic subscriptions
     * @return [CommandResult] indicating success, failure, or ignored status
     */
    internal abstract suspend fun execute(
        mqttClient: AndroidMqttClientInternal?,
        activeSubscriptions: MutableMap<String, TopicTypeConfig<*>>
    ): CommandResult

    /**
     * Validates the command before execution.
     *
     * Override this to add custom validation logic. Invalid commands
     * will not be executed.
     *
     * @return `true` if the command is valid and can be executed, `false` otherwise
     */
    internal open fun validate(): ValidationResult = ValidationResult.Valid

    /**
     * Returns a human-readable description of this command.
     *
     * Used for logging and debugging. Override to provide more detailed information.
     *
     * @return Description string for this command
     */
    open fun getDescription(): String = "${type.name} command"
}
