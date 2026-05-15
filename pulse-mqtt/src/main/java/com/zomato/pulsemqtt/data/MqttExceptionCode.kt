
package com.zomato.pulsemqtt.data

import org.eclipse.paho.client.mqttv3.MqttException

/**
 * Enumeration of MQTT exception codes for error handling and retry logic.
 *
 * This enum provides a type-safe way to identify and handle specific MQTT protocol errors.
 * It maps numeric MQTT exception codes from the Eclipse Paho library to typed constants,
 * enabling selective error handling and intelligent retry policies.
 *
 * ## Common Use Cases
 *
 * ### 1. Excluding Non-Retryable Errors
 * Some errors (like authentication failures) should not be retried automatically:
 * ```kotlin
 * val retryPolicy = RetryPolicy.exponential(
 *     maxRetries = 3,
 *     baseDelayMillis = 2000,
 *     excludedExceptionCodes = hashSetOf(
 *         MqttExceptionCode.REASON_CODE_NOT_AUTHORIZED
 *     )
 * )
 *
 * val connectCommand = ConnectCommand(
 *     connectionOptions = connectionOptions,
 *     retryPolicy = retryPolicy
 * )
 * ```
 *
 *
 * ## MQTT Protocol Reference
 * These codes align with the MQTT 3.1.1 specification:
 * - Code 5 (NOT_AUTHORIZED): Server rejected connection due to bad credentials or insufficient permissions
 * - Code 32100 (CONNECT_ALREADY_IN_PROGRESS): Client-side code indicating duplicate connection attempt
 *
 * @property code The numeric MQTT protocol exception code
 *
 * @see [RetryPolicy] for configuring retry behavior with exception exclusions
 * @see [MqttException] the underlying Paho exception class
 * @see [CommandResult.Failure] which carries error information in command results
 */
enum class MqttExceptionCode(val code: Int) {

    /**
     * Authorization failed - Invalid username, password, or insufficient permissions.
     *
     * **MQTT Code:** 5 (NOT_AUTHORIZED)
     */
    REASON_CODE_NOT_AUTHORIZED(5),

    /**
     * Connection attempt is already in progress.
     */
    CONNECT_ALREADY_IN_PROGRESS(32100),

    /**
     * Unknown or unmapped exception code.
     */
    UNKNOWN(-1);

    companion object {
        fun fromPahoException(exception: Exception): MqttExceptionCode {
            // Extract reason code from MqttException, default to -1 for other exceptions
            val reasonCode = when (exception) {
                is MqttException -> exception.reasonCode
                else -> -1
            }
            // Find matching enum entry or return UNKNOWN
            return entries.find { it.code == reasonCode } ?: UNKNOWN
        }
    }
}
