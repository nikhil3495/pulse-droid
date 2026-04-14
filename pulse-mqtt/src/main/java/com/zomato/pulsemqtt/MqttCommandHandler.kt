
package com.zomato.pulsemqtt

import android.content.Context
import com.zomato.pulsemqtt.commands.ConnectCommand
import com.zomato.pulsemqtt.commands.DisconnectCommand
import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.commands.SubscribeCommand
import com.zomato.pulsemqtt.commands.UnsubscribeCommand
import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.data.CommandResultData
import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.TopicTypeConfig
import com.zomato.pulsemqtt.data.ValidationResult
import com.zomato.pulsemqtt.mqttClient.AndroidMqttClientInternal
import com.zomato.pulsemqtt.network.ZNetworkObserver
import com.zomato.pulsemqtt.policies.RetryPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.lang.ref.WeakReference

/**
 * Central orchestrator for MQTT command execution, retry logic, and network-aware connection management.
 *
 * This class serves as the core command processing engine for the PulseMQTT library, providing:
 * - **Command Queue Management**: Validates, queues, and executes MQTT commands sequentially
 * - **Dependency Resolution**: Ensures prerequisite commands complete before dependent commands execute
 * - **Retry Orchestration**: Applies configurable retry policies with exponential backoff and jitter
 * - **Subscription Tracking**: Maintains active subscription state for automatic restoration
 * - **Network Awareness**: Monitors connectivity changes and triggers automatic reconnection
 * - **Auto-Subscription**: Automatically restores subscriptions after reconnection events
 * - **Graceful Shutdown**: Cleanly disconnects and releases all resources
 *
 * ## Architecture
 *
 * The command handler follows a pipeline pattern:
 * ```
 * Command Submission → Validation → Dependency Execution → Command Execution → Retry Logic → Result Notification
 * ```
 *
 * ## Command Lifecycle
 *
 * 1. **Submission**: Command is marked as submitted and added to the processing pipeline
 * 2. **Validation**: Command parameters are validated before execution
 * 3. **Dependency Resolution**: Any dependent commands are executed first (e.g., connect before subscribe)
 * 4. **Execution**: Command is executed with timeout protection
 * 5. **Retry Logic**: On failure, retry policy determines if command should be retried
 * 6. **Notification**: Listeners are notified of command result
 *
 *
 * ## Error Handling
 *
 * - **Validation Failures**: Returned immediately without execution
 * - **Dependency Failures**: Dependent command is not executed if dependency fails
 * - **Execution Failures**: Subject to retry policy
 * - **Timeout Failures**: Command times out based on `commandTimeoutMillis`
 *
 * @property context Android application context for network monitoring
 * @property listenerManager Manager for dispatching events to registered listeners (nullable for testing)
 * @property mqttBridge Bridge providing configuration and coroutine scope
 *
 * @see MqttCommand Base interface for all MQTT commands
 * @see RetryPolicy Interface for retry strategy implementations
 * @see CommandResult Sealed class representing command execution outcomes
 * @see AndroidMqttClientInternal The underlying MQTT client wrapper
 * @see ZNetworkObserver Network connectivity monitor
 */
internal class MqttCommandHandler(
    private val context: Context,
    private val listenerManager: MqttUpdatesListenerManager?,
    private val mqttBridge: PulseMqttKitBridge
) {
    /**
     * Tracks all currently active MQTT topic subscriptions.
     *
     * This map maintains the state of subscribed topics and their type configurations,
     * **Key**: Topic name (e.g., "sensor/temperature")
     * **Value**: Type configuration for message deserialization
     *
     */
    private val activeSubscriptions = mutableMapOf<String, TopicTypeConfig<*>>()

    /**
     * Internal MQTT client wrapper managing Eclipse Paho client operations.
     *
     * Initialized during [initialize] and released during [shutdown].
     * Null before initialization or after shutdown.
     */
    private var mqttClient: AndroidMqttClientInternal? = null

    /**
     * Network connectivity observer for automatic reconnection.
     *
     * Monitors network state changes and triggers reconnection attempts when:
     * - Network becomes available after being offline
     * - Client is not connected
     * - Automatic reconnection is enabled in connection options
     *
     * Null if network monitoring is disabled or after shutdown.
     */
    private var zNetworkObserver: ZNetworkObserver? = null

    /**
     * Initializes the MQTT client and starts network connectivity monitoring.
     *
     * @see startNetworkMonitoring
     * @see AndroidMqttClientInternal
     */
    fun initialize() {
        mqttBridge.getLogger()?.info("Initializing AndroidMqttClientInternal")
        mqttClient = AndroidMqttClientInternal(listenerManager, mqttBridge)
        startNetworkMonitoring()
        mqttBridge.getLogger()?.info("Initialization done for AndroidMqttClientInternal")
    }

    /**
     * Starts monitoring network connectivity changes for automatic reconnection.
     *
     * When network monitoring is enabled (via [NetworkMonitoringConfig]), this method:
     * 1. Creates a [ZNetworkObserver] instance
     * 2. Registers callback for network availability events
     * 3. Triggers automatic reconnection when conditions are met
     *
     * **Note**: If network monitoring is disabled, this method returns immediately without effect.
     *
     * @see ZNetworkObserver
     * @see shouldReconnectAutomaticallyOnInternetConnection
     * @see NetworkMonitoringConfig
     */
    fun startNetworkMonitoring() {
        if (!mqttBridge.getNetworkConfig().enabled) return
        zNetworkObserver = ZNetworkObserver(WeakReference(context), onNetworkAvailable = { state ->
            // Notify all listeners about network state change
            listenerManager?.notifyInternetConnectionStatusChanged(isConnected = state)
            if (state && shouldReconnectAutomaticallyOnInternetConnection()) {
                mqttBridge.getLogger()
                    ?.info("Network available, attempting to reconnect, submitting command.....")
                mqttBridge.getCustomCoroutineScope().launch(Dispatchers.IO) {
                    // Ensure we still have connection options
                    getConnectionOptions() ?: return@launch
                    // Submit connect command without retry policy (single attempt)
                    submitCommand(
                        ConnectCommand(
                            connectionOptions = getConnectionOptions()!!,
                            retryPolicy = RetryPolicy.none()
                        )
                    )
                }
            }
        })
        zNetworkObserver?.startObserving()
    }

    /**
     * Determines whether automatic reconnection should be triggered based on current state.
     *
     * This method checks multiple conditions to prevent unnecessary reconnection attempts
     * and ensure reconnection only happens when appropriate.

     *
     * @return `true` if automatic reconnection should be triggered, `false` otherwise
     *
     * @see startNetworkMonitoring
     * @see ConnectionOptions.automaticReconnect
     */
    private fun shouldReconnectAutomaticallyOnInternetConnection(): Boolean {
        return mqttClient?.isConnected?.not() == true &&
            mqttClient?.isConnecting?.not() == true &&
            zNetworkObserver?.isNetworkConnected() == true &&
            getConnectionOptions()?.automaticReconnect == true
    }

    /**
     * Submits a command for execution with full lifecycle management.
     *
     * This is the primary entry point for executing MQTT operations. The method handles
     * the complete command lifecycle from submission to result notification.
     *
     * ## Execution Pipeline
     *
     * ```
     * 1. Mark command as submitted (records timestamp)
     *    ↓
     * 2. Notify listeners of submission
     *    ↓
     * 3. Execute command through handleCommand()
     *    ├→ Validate command
     *    ├→ Execute dependencies (if any)
     *    ├→ Execute command with retry logic
     *    └→ Notify listeners of result
     *    ↓
     * 4. Return final result
     * ```
     *
     * ## Command Flow Example
     *
     * ```kotlin
     * // Simple command (no dependencies)
     * val disconnectCmd = DisconnectCommand(quiesceTimeout = 5000L)
     * val result = handler.submitCommand(disconnectCmd)
     * // Flow: Submit → Validate → Execute → Return Result
     *
     * // Command with dependencies
     * val subscribeCmd = SubscribeCommand(topics).apply {
     *     addDependency(ConnectCommand(options))
     * }
     * val result = handler.submitCommand(subscribeCmd)
     * // Flow: Submit → Validate → Execute Connect → Execute Subscribe → Return Result
     * ```
     *
     * @param command The MQTT command to execute
     * @return [CommandResult] indicating the outcome of command execution
     *
     * @see handleCommand For the internal execution logic
     * @see MqttCommand Base interface for all commands
     * @see CommandResult Result types and their meanings
     */
    suspend fun submitCommand(command: MqttCommand): CommandResult {
        // Mark submission timestamp for timing metrics
        command.markSubmitted()
        mqttBridge.getLogger()
            ?.info("Command submitted in handler: $command")
        // Notify all registered listeners
        listenerManager?.notifyCommandSubmitted(command)
        return handleCommand(command)
    }

    /**
     * Executes a single command with comprehensive validation and dependency handling.
     *
     * This internal method orchestrates the command execution pipeline:
     * 1. **Validation**: Ensures command parameters are valid
     * 2. **Dependency Resolution**: Executes dependent commands first
     * 3. **Execution**: Runs the actual command with retry logic
     * 4. **Notification**: Informs listeners of the result
     *
     * ## Execution Flow
     *
     * ```
     * handleCommand(subscribeCommand)
     *   ↓
     * Validate subscribeCommand ✓
     *   ↓
     * Check dependencies → [connectCommand]
     *   ↓
     * handleCommand(connectCommand) (recursive)
     *   ↓
     * Execute connectCommand with retry
     *   ↓
     * Success? → Continue to subscribeCommand
     * Failure? → Return failure, skip subscribeCommand
     *   ↓
     * Execute subscribeCommand with retry
     *   ↓
     * Return result
     * ```
     *
     * ## Validation
     *
     * Commands implement their own validation logic:
     * ```kotlin
     * // Example: ConnectCommand validation
     * override fun validate(): Boolean {
     *     return connectionOptions.serverUri.isNotBlank() &&
     *            connectionOptions.clientId.isNotBlank()
     * }
     * ```
     *
     * If validation fails:
     * - Returns [CommandResult.Failure] immediately
     * - Does not execute the command
     * - Notifies listeners of validation failure
     *
     * ## Dependency Handling
     *
     * Dependencies are executed in order before the main command:
     * ```kotlin
     * val subscribeCommand = SubscribeCommand(topics).apply {
     *     addDependency(connectCommand) // Must connect first
     * }
     *
     * // When executed:
     * // 1. connectCommand executes
     * // 2. If successful, subscribeCommand executes
     * // 3. If failed, subscribeCommand is skipped
     * ```
     *
     * ## Error Scenarios
     *
     * ### Validation Failure
     * ```kotlin
     * // Invalid command
     * val cmd = ConnectCommand(ConnectionOptions(serverUri = "")) // Empty URI
     *
     * val result = handleCommand(cmd)
     * // Returns: CommandResult.Failure(
     * //   error = IllegalArgumentException("Command validation failed: Connect")
     * // )
     * ```
     *
     * ### Dependency Failure
     * ```kotlin
     * // Connect fails
     * val connectCmd = ConnectCommand(options)
     * val subscribeCmd = SubscribeCommand(topics).apply {
     *     addDependency(connectCmd)
     * }
     *
     * val result = handleCommand(subscribeCmd)
     * // Returns: CommandResult.Failure(
     * //   error = Exception("Dependency failed: Connect"),
     * //   data = CommandResultData(commandId = connectCmd.id)
     * // )
     * // Note: subscribeCmd is never executed
     * ```
     *
     * ### Execution Exception
     * ```kotlin
     * // Command throws exception during execution
     * val result = handleCommand(command)
     * // Returns: CommandResult.Failure(
     * //   error = <thrown exception>,
     * //   totalTimeMillis = <elapsed time>
     * // )
     * ```
     *
     * @param command The command to execute
     * @return [CommandResult] representing the outcome
     *
     * @see executeCommandWithRetry For retry logic
     * @see MqttCommand.validate For validation requirements
     * @see MqttCommand.dependencies For dependency management
     */
    private suspend fun handleCommand(command: MqttCommand): CommandResult {
        mqttBridge.getLogger()?.info("Command execution started: ${command.type}")
        return try {
            // Step 1: Validate command parameters
            val validationResult = command.validate()
            if (validationResult is ValidationResult.Invalid) {
                val totalTime = command.getTimeSinceSubmissionMillis()
                val result = CommandResult.Failure(
                    error = IllegalArgumentException("Command validation failed: ${validationResult.reason}"),
                    totalTimeMillis = totalTime,
                    attempt = 1,
                    data = CommandResultData(commandId = command.id)
                )
                listenerManager?.notifyCommandResult(command, result)
                mqttBridge.getLogger()?.info(
                    "Command validation failed: ${command.type}, Reason: ${validationResult.reason}"
                )
                return result
            }

            // Step 2: Execute dependencies first
            var dependentCommandResult: CommandResult = CommandResult.None(
                totalTimeMillis = 0L
            )

            for (dependency in command.dependencies) {
                mqttBridge.getLogger()
                    ?.info("Executing dependency: ${dependency.type} for command: ${command.type}")
                val dependencyResult = handleCommand(dependency)
                dependentCommandResult = dependencyResult
                if (dependencyResult is CommandResult.Failure) {
                    val totalTime = command.getTimeSinceSubmissionMillis()

                    val result = CommandResult.Failure(
                        error = Exception("Dependency failed: ${dependency.getDescription()}"),
                        totalTimeMillis = totalTime,
                        attempt = 1,
                        data = CommandResultData(commandId = dependency.id)
                    )

                    listenerManager?.notifyCommandResult(command, result)
                    mqttBridge.getLogger()
                        ?.info("Dependency failed: ${dependency.type} for command: ${command.type}, not executing:  ${command.type}")
                    break
                }
            }

            // Step 3: Execute main command if dependencies succeeded
            if (dependentCommandResult !is CommandResult.Failure) {
                val result = executeCommandWithRetry(command, 1)
                listenerManager?.notifyCommandResult(command, result)
                mqttBridge.getLogger()
                    ?.info("Command execution completed: ${command.type} and result is: $result")
                result
            } else {
                dependentCommandResult
            }
        } catch (e: Throwable) {
            // Catch any unexpected exceptions during execution
            val totalTime = command.getTimeSinceSubmissionMillis()
            val result = CommandResult.Failure(
                error = e,
                totalTimeMillis = totalTime,
                attempt = 1,
                data = CommandResultData(commandId = command.id)
            )
            listenerManager?.notifyCommandResult(command, result)
            result
        }
    }

    /**
     * Updates a command result with the total elapsed time since submission.
     *
     * This helper method ensures accurate timing metrics across all result types by
     * calculating the total time from command submission to result generation.
     *
     *
     * ## Timing Calculation
     *
     * ```kotlin
     * // Example timing flow
     * val command = ConnectCommand(options)
     * command.markSubmitted() // Records System.currentTimeMillis()
     *
     * // ... command execution (takes 1500ms) ...
     *
     * val elapsed = command.getTimeSinceSubmissionMillis()
     * // Returns: 1500L
     *
     * val result = updateCommandResultWithTimeTaken(command, baseResult, attempt)
     * // Result now includes: totalTimeMillis = 1500L
     * ```
     *
     * @param command The command being executed (for timing calculation)
     * @param base The original result without timing information
     * @param attempt The current attempt number (1-based)
     * @return Updated [CommandResult] with accurate timing and attempt number
     *
     * @see MqttCommand.getTimeSinceSubmissionMillis
     * @see CommandResult
     */
    private fun updateCommandResultWithTimeTaken(
        command: MqttCommand,
        base: CommandResult,
        attempt: Int
    ): CommandResult {
        val total = command.getTimeSinceSubmissionMillis()
        return when (base) {
            is CommandResult.Success -> base.copy(
                totalTimeMillis = total,
                attempt = attempt
            )

            is CommandResult.Ignored -> base.copy(
                totalTimeMillis = total,
                attempt = attempt
            )

            is CommandResult.Failure -> base.copy(
                totalTimeMillis = total,
                attempt = attempt
            )

            is CommandResult.None -> base.copy(
                totalTimeMillis = total
            )
        }
    }

    /**
     * Executes a command with configurable retry logic and timeout protection.
     *
     * This method is the core execution engine that handles:
     * - **Timeout Protection**: Prevents commands from hanging indefinitely
     * - **Retry Logic**: Automatically retries failed commands based on policy
     * - **State Updates**: Updates subscriptions and triggers auto-subscription
     * - **Error Recovery**: Implements exponential backoff and jitter
     *
     * ## Execution Flow
     *
     * ```
     * executeCommandWithRetry(command, attempt = 1)
     *   ↓
     * Apply timeout wrapper (commandTimeoutMillis)
     *   ↓
     * Execute command.execute()
     *   ↓
     * Result?
     *   ├─ Success → handleSuccess() → Update subscriptions
     *   ├─ Ignored → Return immediately
     *   └─ Failure → Check retry policy
     *        ├─ Should retry? → delay() → executeCommandWithRetry(attempt + 1)
     *        └─ No retry → Return failure
     * ```
     *
     * ## Timeout Behavior
     *
     * Each command has a configurable timeout:
     * ```kotlin
     * val command = ConnectCommand(
     *     options = ConnectionOptions(...),
     *     commandTimeoutMillis = 30000L // 30 seconds
     * )
     *
     * // If execution exceeds 30 seconds:
     * // Returns: CommandResult.Failure(
     * //   error = TimeoutCancellationException("Timed out waiting for 30000 ms")
     * // )
     * ```
     *
     * @param command The command to execute
     * @param attempt Current attempt number (1-based, increments with each retry)
     * @return [CommandResult] representing the final outcome after all retry attempts
     *
     * @see RetryPolicy For retry strategy implementations
     * @see handleSuccess For post-success processing
     * @see handleFailure For retry logic
     */
    private suspend fun executeCommandWithRetry(
        command: MqttCommand,
        attempt: Int = 1
    ): CommandResult {
        return try {
            // Apply timeout protection to prevent hanging
            val base = withTimeout(command.commandTimeoutMillis) {
                command.execute(
                    mqttClient,
                    activeSubscriptions
                )
            }
            // Handle result based on type
            val updatedResult = when (base) {
                is CommandResult.Success -> handleSuccess(command, base, attempt)
                is CommandResult.Ignored -> updateCommandResultWithTimeTaken(command, base, attempt)
                is CommandResult.Failure -> handleFailure(command, base, attempt)
                else -> base
            }
            updatedResult
        } catch (e: Throwable) {
            // Catch timeout exceptions and other errors
            updateCommandResultWithTimeTaken(
                command, CommandResult.Failure(
                    error = e,
                    data = CommandResultData(
                        commandId = command.id
                    ),
                    totalTimeMillis = 0L, attempt = attempt
                ),
                attempt
            )
        }
    }

    /**
     * Handles post-processing after successful command execution.
     *
     * This method performs state updates and triggers automatic behaviors based on
     * the type of command that succeeded. It manages subscription tracking and
     * auto-subscription restoration after reconnection.
     *
     * @param command The command that succeeded
     * @param base The success result from command execution
     * @param attempt The attempt number that succeeded
     * @return Updated [CommandResult.Success] with timing information
     *
     * @see handleConnectCommand For auto-subscription details
     * @see SubscribeCommand
     * @see UnsubscribeCommand
     * @see ConnectCommand
     * @see AutoSubscriptionConfig
     */
    private suspend fun handleSuccess(
        command: MqttCommand,
        base: CommandResult.Success,
        attempt: Int
    ): CommandResult {
        when (command) {
            is SubscribeCommand -> {
                // Add all subscribed topics to active subscriptions
                command.topicConfigs.forEach { (topic, topicTypeConfig) ->
                    activeSubscriptions[topic] = topicTypeConfig
                }
            }

            is UnsubscribeCommand -> {
                // Remove unsubscribed topics from active subscriptions
                command.topics.forEach { topic ->
                    activeSubscriptions.remove(topic)
                }
            }
            is ConnectCommand -> handleConnectCommand(command)
        }

        return updateCommandResultWithTimeTaken(command, base, attempt)
    }

    /**
     * Handles auto-subscription logic after successful connection.
     *
     * This method implements the automatic subscription restoration feature, ensuring
     * that when a client reconnects (e.g., after network recovery), all previously
     * active subscriptions are automatically restored without user intervention.
     *

     *
     * ## Subscription Sources
     * Auto-subscription merges subscriptions from two sources:
     *
     * ### 1. Active Subscriptions (Runtime)
     * Subscriptions created during application lifetime:
     * ```kotlin
     * // User explicitly subscribes during runtime
     * handler.submitCommand(
     *     SubscribeCommand(
     *         topicConfigs = mapOf(
     *             "live/updates" to TopicTypeConfig(LiveUpdate::class.java)
     *         )
     *     )
     * )
     * // Added to activeSubscriptions immediately
     * ```
     *
     * ### 2. Subscription Store (Configuration)
     * Predefined subscriptions from configuration:
     * ```kotlin
     * val options = ConnectionOptions(
     *     serverUri = "tcp://broker.example.com:1883",
     *     autoSubscriptionConfig = AutoSubscriptionConfig(
     *         enabled = true,
     *         subscriptionStore = mapOf(
     *             "sensor/temp" to TopicTypeConfig(Temperature::class.java),
     *             "alerts/critical" to TopicTypeConfig(Alert::class.java)
     *         )
     *     )
     * )
     * // Always resubscribed on every connection
     * ```
     *
     * ## Merge Behavior
     *
     * The method merges both sources, with subscription store taking precedence:
     * ```kotlin
     * // Example scenario
     * activeSubscriptions = {
     *     "live/updates" -> TopicTypeConfig(LiveUpdate),
     *     "user/messages" -> TopicTypeConfig(Message)
     * }
     *
     * subscriptionStore = {
     *     "sensor/temp" to TopicTypeConfig(Temperature),
     *     "alerts/urgent" to TopicTypeConfig(Alert),
     *     "live/updates" to TopicTypeConfig(LiveUpdate) // Duplicate
     * }
     *
     * // Result after merge:
     * finalSubscriptions = {
     *     "live/updates" -> TopicTypeConfig(LiveUpdate),    // From both
     *     "user/messages" -> TopicTypeConfig(Message),      // From active
     *     "sensor/temp" -> TopicTypeConfig(Temperature),    // From store
     *     "alerts/urgent" -> TopicTypeConfig(Alert)         // From store
     * }
     * ```
     *
     * ## Auto-Subscribe Command
     *
     * The method creates and submits a [SubscribeCommand] with:
     * - **Topics**: Merged subscriptions from both sources
     * - **Timeout**: From `autoSubscriptionConfig.subscribeCommandTimeout`
     * - **Retry Policy**: From `autoSubscriptionConfig.subscribeCommandRetryPolicy`
     *
     * ```kotlin
     * val autoSubscribeCommand = SubscribeCommand(
     *     topicConfigs = mergedSubscriptions,
     *     commandTimeoutMillis = 30000L, // Configurable
     *     retryPolicy = ExponentialRetryPolicy(maxAttempts = 3) // Configurable
     * )
     * submitCommand(autoSubscribeCommand)
     * ```
     *
     * @param command The [ConnectCommand] that succeeded
     *
     * @see AutoSubscriptionConfig
     * @see SubscribeCommand
     * @see submitCommand
     */
    private suspend fun handleConnectCommand(command: ConnectCommand) {
        val autoConfig = command.connectionOptions.autoSubscriptionConfig

        // Check if auto-subscription is enabled
        if (!autoConfig.enabled) return

        // Check if we have any subscriptions to restore
        val hasSubscriptions = activeSubscriptions.isNotEmpty() ||
            autoConfig.subscriptionStore?.keys?.isNotEmpty() == true

        if (!hasSubscriptions) return

        // Merge runtime subscriptions with stored subscriptions
        val result = activeSubscriptions.toMutableMap()

        autoConfig.subscriptionStore?.let { store ->
            result.putAll(store)
        }

        // Create and submit auto-subscribe command
        val subscribeCommand = SubscribeCommand(
            topicConfigs = result,
            commandTimeoutMillis = autoConfig.subscribeCommandTimeout,
            retryPolicy = autoConfig.subscribeCommandRetryPolicy
        )
        submitCommand(subscribeCommand)
    }

    /**
     * Handles command failure with intelligent retry logic.
     *
     * This method implements the retry orchestration, determining whether a failed
     * command should be retried based on the configured [RetryPolicy] and applying
     * appropriate delays between retry attempts.
     *
     * ## Retry Decision Flow
     *
     * ```
     * Command fails at attempt N
     *   ↓
     * Check: retryPolicy.shouldRetry(attempt, error)
     *   ↓
     * Should retry?
     *   ├─ YES → Calculate delay
     *   │        ↓
     *   │      delay(delayMillis)
     *   │        ↓
     *   │      executeCommandWithRetry(attempt + 1)
     *   │        ↓
     *   │      [Recursive retry]
     *   │
     *   └─ NO → Return failure result
     *              ↓
     *            [Retry exhausted]
     * ```
     *
     * ## Retry Policy Integration
     *
     * Different retry policies provide different behaviors. See [RetryPolicy] implementations
     * for detailed examples of exponential, sequential, and jitter-based retry strategies.
     *
     * @param command The command that failed
     * @param base The failure result from command execution
     * @param attempt The current attempt number (1-based)
     * @return [CommandResult] - either retried result or final failure
     *
     * @see RetryPolicy
     * @see executeCommandWithRetry
     * @see ExponentialRetryPolicy
     * @see SequentialRetryPolicy
     * @see JitterRetryPolicy
     */
    private suspend fun handleFailure(
        command: MqttCommand,
        base: CommandResult.Failure,
        attempt: Int
    ): CommandResult {
        mqttBridge.getLogger()?.info("Command failed at attempt $attempt")

        // Check if we should retry based on policy
        return if (command.retryPolicy.shouldRetry(attempt, base.error)) {
            // Calculate delay before next attempt
            val delayMillis = command.retryPolicy.getDelayMillis(attempt)
            delay(delayMillis)
            mqttBridge.getLogger()?.info("Retrying command (attempt ${attempt + 1})")
            // Recursively retry
            executeCommandWithRetry(command, attempt + 1)
        } else {
            // No more retries, return final failure
            updateCommandResultWithTimeTaken(command, base, attempt)
        }
    }

    /**
     * Returns whether the client is currently connected to the MQTT broker.
     *
     * This property reflects the real-time connection state of the underlying
     * [AndroidMqttClientInternal]. Use this to check connection status before
     * submitting commands that require an active connection.
     *
     * @return `true` if connected, `false` if disconnected, `null` if not initialized
     *
     * @see isConnecting
     * @see getConnectionOptions
     */
    fun isConnected(): Boolean? {
        return mqttClient?.isConnected
    }

    /**
     * Returns the current connection configuration options.
     *
     * Provides access to the [ConnectionOptions] used for the current or last
     * connection attempt. This includes server URI, client ID, timeouts, credentials,
     * and all other connection parameters.
     *
     * @return Current [ConnectionOptions] or `null` if not initialized
     *
     * @see ConnectionOptions
     * @see ConnectCommand
     */
    fun getConnectionOptions(): ConnectionOptions? {
        return mqttClient?.connectionOptions
    }

    /**
     * Returns whether a connection attempt is currently in progress.
     *
     * This property indicates if a [ConnectCommand] is actively executing but has
     * not yet completed (successfully or with failure).
     *
     *
     * @return `true` if connecting, `false` otherwise, `null` if not initialized
     *
     * @see isConnected
     */
    fun isConnecting(): Boolean? {
        return mqttClient?.isConnecting
    }

    /**
     * Stops network connectivity monitoring.
     *
     * Disables the network observer that monitors connectivity changes and triggers
     * automatic reconnection. Call this when you want to temporarily or permanently
     * disable automatic reconnection behavior.
     *
     * **Note**: If network monitoring is disabled in configuration, this method
     * returns immediately without effect.
     *
     * @see startNetworkMonitoring
     * @see ZNetworkObserver
     */
    fun stopNetworkMonitoring() {
        if (!mqttBridge.getNetworkConfig().enabled) return
        zNetworkObserver?.stopObserving()
        zNetworkObserver = null
    }

    /**
     * Performs graceful shutdown of the command handler.
     *
     * This method executes a complete cleanup sequence to ensure all resources are
     * properly released and the client disconnects cleanly from the MQTT broker.
     *
     * ## Shutdown Sequence
     *
     * ```
     * 1. Unsubscribe from all active topics
     *    ↓
     * 2. Disconnect from MQTT broker (with 5s quiesce)
     *    ↓
     * 3. Clear active subscriptions map
     *    ↓
     * 4. Stop network connectivity monitoring
     *    ↓
     * 5. Release MQTT client reference
     * ```
     *
     * ## What Gets Cleaned Up
     *
     * - **Active Subscriptions**: All topics unsubscribed and [activeSubscriptions] cleared
     * - **MQTT Connection**: Client disconnects with 5-second quiesce period
     * - **Network Observer**: Stops monitoring and releases resources
     * - **Client Reference**: [mqttClient] set to `null`
     *
     * ## Post-Shutdown State
     *
     * After shutdown:
     * - `isConnected()` returns `null`
     * - `isConnecting()` returns `null`
     * - `getConnectionOptions()` returns `null`
     * - Network monitoring is stopped
     * - All subscriptions are cleared
     *
     * To use the handler again, you must call [initialize] to reinitialize.
     *
     * @see initialize For re-initialization after shutdown
     * @see stopNetworkMonitoring
     * @see UnsubscribeCommand
     * @see DisconnectCommand
     */
    suspend fun shutdown() {
        try {
            // Step 1: Unsubscribe from all active topics
            submitCommand(
                UnsubscribeCommand(
                    topics = activeSubscriptions.keys.toMutableList()
                )
            )
            // Step 2: Disconnect from broker with 5-second quiesce
            submitCommand(DisconnectCommand(quiesceTimeout = 5000L))
            // Step 3: Clear active subscriptions
            activeSubscriptions.clear()
        } catch (e: Exception) {
            mqttBridge.getLogger()?.error("Error during handler shutdown", e)
        } finally {
            stopNetworkMonitoring()
            mqttClient = null
        }
    }
}
