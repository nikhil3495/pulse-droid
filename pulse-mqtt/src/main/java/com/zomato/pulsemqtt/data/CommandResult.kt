package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose
/**
 * Sealed class representing the outcome of an MQTT command execution.
 *
 * This class provides a type-safe way to handle different command outcomes,
 * enabling exhaustive when-expression handling and clear result processing.
 *
 * ## Usage Example:
 * ```kotlin
 * pulseMqttKit.addListener(object : MqttUpdatesListener {
 *     override fun onCommandSuccess(result: CommandResult.Success) {
 *         when (result.data) {
 *             is CommandResultData -> {
 *                 logger.info("Command completed in ${result.totalTimeMillis}ms")
 *                 logger.info("Attempt: ${result.attempt}")
 *             }
 *         }
 *     }
 *
 *     override fun onCommandFailure(result: CommandResult.Failure) {
 *         logger.error("Command failed: ${result.error.message}")
 *         logger.error("After ${result.attempt} attempts")
 *     }
 *
 *     override fun onCommandIgnored(result: CommandResult.Ignored) {
 *         logger.warning("Command ignored: ${result.reason}")
 *     }
 * })
 * ```
 *
 * ## Result Types:
 *
 * ### Success
 * Command executed successfully. Contains optional result data, execution time,
 * metadata, and attempt number.
 *
 * ### Failure
 * Command execution failed. Contains error information, execution time, attempt
 * number, and optional metadata for debugging.
 *
 * ### Ignored
 * Command was not executed due to current state (e.g., already connected,
 * already disconnected). Contains reason for ignoring and execution metadata.
 *
 * ### None
 * Placeholder result when no meaningful result is available (e.g., null client).
 *
 * @see [MqttUpdatesListener]
 * @see [CommandResultData]
 * @see [MqttCommand]
 */
sealed class CommandResult {
    /**
     * Command executed successfully.
     *
     * @property data Optional result data, typically [CommandResultData]
     * @property totalTimeMillis Total execution time from submission to completion
     * @property metadata Additional contextual information about the execution
     * @property attempt Attempt number (1 for first try, increments with retries)
     */
    data class Success(
        @Expose val data: Any? = null,
        @Expose val totalTimeMillis: Long,
        @Expose val metadata: Map<String, Any> = emptyMap(),
        @Expose val attempt: Int = 1
    ) : CommandResult()

    /**
     * Command execution failed.
     *
     * @property data Optional context data, typically [CommandResultData]
     * @property error The throwable that caused the failure
     * @property totalTimeMillis Total time from submission to failure
     * @property attempt Attempt number when failure occurred
     * @property metadata Additional debugging information
     */
    data class Failure(
        @Expose val data: Any? = null,
        @Expose val error: Throwable,
        @Expose val totalTimeMillis: Long,
        @Expose val attempt: Int = 1,
        @Expose val metadata: Map<String, Any> = emptyMap()
    ) : CommandResult()

    /**
     * Command was ignored due to current state.
     *
     * Examples:
     * - Attempting to connect when already connected
     * - Attempting to disconnect when already disconnected
     * - Attempting operations on null/invalid client
     *
     * @property data Optional context data, typically [CommandResultData]
     * @property reason Human-readable explanation for why command was ignored
     * @property totalTimeMillis Time taken to determine command should be ignored
     * @property metadata Additional contextual information
     * @property attempt Attempt number when command was ignored
     */
    data class Ignored(
        @Expose val data: Any? = null,
        @Expose val reason: String,
        @Expose val totalTimeMillis: Long,
        @Expose val metadata: Map<String, Any> = emptyMap(),
        @Expose val attempt: Int = 1
    ) : CommandResult()

    /**
     * Placeholder result when no meaningful result is available.
     *
     * Typically returned when MQTT client is null or command cannot be executed.
     *
     * @property totalTimeMillis Time taken before returning None result
     */
    data class None(
        @Expose val totalTimeMillis: Long
    ) : CommandResult()
}
