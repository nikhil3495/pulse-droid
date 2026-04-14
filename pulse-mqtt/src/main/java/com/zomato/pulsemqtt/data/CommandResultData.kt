package com.zomato.pulsemqtt.data

import com.google.gson.annotations.Expose
import java.io.Serializable

/**
 * Data container for passing contextual information with command results.
 *
 * This class carries additional metadata through the command execution pipeline,
 * enabling correlation between command submission and result callbacks. It's
 * particularly useful for tracking commands and passing application-specific
 * context through the async execution flow.
 *
 * ## Usage Example:
 * ```kotlin
 * // Store context when submitting command
 * data class OrderContext(val orderId: String, val userId: String)
 *
 * val context = OrderContext(orderId = "ORDER-123", userId = "USER-456")
 * val connectCommand = ConnectCommand(
 *     connectionOptions = options,
 *     userContext = context  // Will be available in result callbacks
 * )
 *
 * pulseMqttKit.submitCommand(connectCommand)
 *
 * // Retrieve context in listener
 * pulseMqttKit.addListener(object : MqttUpdatesListener {
 *     override fun onCommandSuccess(command: MqttCommand, result: CommandResult.Success) {
 *         val resultData = result.data as? CommandResultData
 *         val orderContext = resultData?.userContext as? OrderContext
 *     }
 *
 *     override fun onCommandFailure(command: MqttCommand, result: CommandResult.Failure) {
 *         val resultData = result.data as? CommandResultData
 *         val orderContext = resultData?.userContext as? OrderContext
 *     }
 * })
 * ```
 *
 * @property userContext Application-specific context object (can be any type)
 * @property commandId Unique identifier for command tracking and correlation
 *
 * @see [CommandResult]
 */
class CommandResultData(
    @Expose var userContext: Any? = null,
    @Expose var commandId: String? = null
) : Serializable
