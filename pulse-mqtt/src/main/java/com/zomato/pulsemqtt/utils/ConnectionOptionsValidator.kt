package com.zomato.pulsemqtt.utils

import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.ValidationResult
import java.net.URI
import java.net.URISyntaxException

object ConnectionOptionsValidator {
    private val VALID_SCHEMES = setOf("tcp", "ssl", "ws", "wss")
    private const val MAX_CLIENT_ID_LENGTH_MQTT_3_1_1 = 65535
    private const val MAX_USERNAME_LENGTH = 65535
    private const val MAX_PASSWORD_LENGTH = 65535
    private const val MIN_TIMEOUT = 1
    private const val MAX_TIMEOUT = 3600
    private const val MIN_KEEP_ALIVE = 0
    private const val MAX_KEEP_ALIVE = 65535

    fun validate(options: ConnectionOptions): ValidationResult {
        // Validate server URI
        val uriResult = validateServerUri(options.serverUri)
        if (uriResult is ValidationResult.Invalid) return uriResult

        when {
            options.clientId.length > MAX_CLIENT_ID_LENGTH_MQTT_3_1_1 ->
                return ValidationResult.Invalid(
                    "Client ID exceeds maximum length of $MAX_CLIENT_ID_LENGTH_MQTT_3_1_1"
                )
            options.clientId.contains('\u0000') ->
                return ValidationResult.Invalid("Client ID contains null bytes")
        }

        // Validate credentials
        options.username?.let {
            if (it.length > MAX_USERNAME_LENGTH) {
                return ValidationResult.Invalid("Username exceeds maximum length")
            }
        }

        options.password?.let {
            if (it.length > MAX_PASSWORD_LENGTH) {
                return ValidationResult.Invalid("Password exceeds maximum length")
            }
        }

        // Validate timeouts
        if (options.connectionTimeoutSeconds !in MIN_TIMEOUT..MAX_TIMEOUT) {
            return ValidationResult.Invalid(
                "Connection timeout must be between $MIN_TIMEOUT and $MAX_TIMEOUT seconds"
            )
        }

        if (options.keepAliveIntervalSeconds !in MIN_KEEP_ALIVE..MAX_KEEP_ALIVE) {
            return ValidationResult.Invalid(
                "Keep-alive interval must be between $MIN_KEEP_ALIVE and $MAX_KEEP_ALIVE seconds"
            )
        }

        return ValidationResult.Valid
    }

    private fun validateServerUri(uri: String): ValidationResult {
        return try {
            val parsedUri = URI(uri)

            // Validate scheme
            val scheme = parsedUri.scheme?.lowercase()
            if (scheme !in VALID_SCHEMES) {
                return ValidationResult.Invalid(
                    "Invalid URI scheme: $scheme. Must be one of: ${VALID_SCHEMES.joinToString()}"
                )
            }

            // Validate host
            if (parsedUri.host.isNullOrBlank()) {
                return ValidationResult.Invalid("URI must specify a host")
            }

            // Validate port
            if (parsedUri.port !in -1..65535) {
                return ValidationResult.Invalid("Invalid port number: ${parsedUri.port}")
            }

            ValidationResult.Valid
        } catch (e: URISyntaxException) {
            ValidationResult.Invalid("Invalid URI format: ${e.message}")
        }
    }
}
