package com.zomato.pulsemqtt.utils

import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.data.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionOptionsValidatorTest {

    private fun validOptions() = ConnectionOptions(
        serverUri = "tcp://broker.example.com:1883",
        clientId = "test-client-id",
        connectionTimeoutSeconds = 60,
        keepAliveIntervalSeconds = 30
    )

    // ──────────────────────────────────────────────
    // Valid cases
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Valid for minimal valid options with tcp scheme`() {
        val result = ConnectionOptionsValidator.validate(validOptions())
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for ssl scheme`() {
        val options = validOptions().copy(serverUri = "ssl://broker.example.com:8883")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for ws scheme`() {
        val options = validOptions().copy(serverUri = "ws://broker.example.com:8080")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for wss scheme`() {
        val options = validOptions().copy(serverUri = "wss://broker.example.com:8443")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid with username and password`() {
        val options = validOptions().copy(username = "user", password = "pass")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid with null username and password`() {
        val options = validOptions().copy(username = null, password = null)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for minimum connection timeout of 1 second`() {
        val options = validOptions().copy(connectionTimeoutSeconds = 1)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for maximum connection timeout of 3600 seconds`() {
        val options = validOptions().copy(connectionTimeoutSeconds = 3600)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for minimum keep alive of 0 seconds`() {
        val options = validOptions().copy(keepAliveIntervalSeconds = 0)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for maximum keep alive of 65535 seconds`() {
        val options = validOptions().copy(keepAliveIntervalSeconds = 65535)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Valid for URI without explicit port`() {
        val options = validOptions().copy(serverUri = "tcp://broker.example.com")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    // ──────────────────────────────────────────────
    // Server URI validation - Invalid scheme
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid for http scheme`() {
        val options = validOptions().copy(serverUri = "http://broker.example.com:1883")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Invalid URI scheme"))
    }

    @Test
    fun `validate returns Invalid for https scheme`() {
        val options = validOptions().copy(serverUri = "https://broker.example.com:1883")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Invalid URI scheme"))
    }

    @Test
    fun `validate returns Invalid for empty scheme`() {
        val options = validOptions().copy(serverUri = "://broker.example.com:1883")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
    }

    // ──────────────────────────────────────────────
    // Server URI validation - Invalid host
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid for URI with missing host`() {
        val options = validOptions().copy(serverUri = "tcp://:1883")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("host"))
    }

    // ──────────────────────────────────────────────
    // Server URI validation - Malformed URI
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid for completely malformed URI`() {
        val options = validOptions().copy(serverUri = "not a valid uri ::: @@")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Invalid URI format"))
    }

    // ──────────────────────────────────────────────
    // Client ID validation
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid when client ID exceeds max length`() {
        val longClientId = "a".repeat(65536)
        val options = validOptions().copy(clientId = longClientId)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Client ID exceeds maximum length"))
    }

    @Test
    fun `validate returns Valid when client ID is exactly at max length`() {
        val maxClientId = "a".repeat(65535)
        val options = validOptions().copy(clientId = maxClientId)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    @Test
    fun `validate returns Invalid when client ID contains null bytes`() {
        val options = validOptions().copy(clientId = "test\u0000client")
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertEquals("Client ID contains null bytes", reason)
    }

    // ──────────────────────────────────────────────
    // Username validation
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid when username exceeds max length`() {
        val longUsername = "u".repeat(65536)
        val options = validOptions().copy(username = longUsername)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Username exceeds maximum length"))
    }

    @Test
    fun `validate returns Valid when username is exactly at max length`() {
        val maxUsername = "u".repeat(65535)
        val options = validOptions().copy(username = maxUsername)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    // ──────────────────────────────────────────────
    // Password validation
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid when password exceeds max length`() {
        val longPassword = "p".repeat(65536)
        val options = validOptions().copy(password = longPassword)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Password exceeds maximum length"))
    }

    @Test
    fun `validate returns Valid when password is exactly at max length`() {
        val maxPassword = "p".repeat(65535)
        val options = validOptions().copy(password = maxPassword)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Valid)
    }

    // ──────────────────────────────────────────────
    // Connection timeout validation
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid for connection timeout of 0 seconds`() {
        val options = validOptions().copy(connectionTimeoutSeconds = 0)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Connection timeout must be between"))
    }

    @Test
    fun `validate returns Invalid for negative connection timeout`() {
        val options = validOptions().copy(connectionTimeoutSeconds = -1)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Connection timeout must be between"))
    }

    @Test
    fun `validate returns Invalid for connection timeout exceeding 3600 seconds`() {
        val options = validOptions().copy(connectionTimeoutSeconds = 3601)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Connection timeout must be between"))
    }

    // ──────────────────────────────────────────────
    // Keep-alive interval validation
    // ──────────────────────────────────────────────

    @Test
    fun `validate returns Invalid for negative keep alive interval`() {
        val options = validOptions().copy(keepAliveIntervalSeconds = -1)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Keep-alive interval must be between"))
    }

    @Test
    fun `validate returns Invalid for keep alive interval exceeding 65535 seconds`() {
        val options = validOptions().copy(keepAliveIntervalSeconds = 65536)
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Keep-alive interval must be between"))
    }

    // ──────────────────────────────────────────────
    // Validation priority checks (URI validated first)
    // ──────────────────────────────────────────────

    @Test
    fun `validate reports URI error before client ID error`() {
        val options = ConnectionOptions(
            serverUri = "ftp://invalid",
            clientId = "test\u0000null",
            connectionTimeoutSeconds = 60,
            keepAliveIntervalSeconds = 30
        )
        val result = ConnectionOptionsValidator.validate(options)
        assertTrue(result is ValidationResult.Invalid)
        val reason = (result as ValidationResult.Invalid).reason
        assertTrue(reason.contains("Invalid URI scheme"))
    }
}
