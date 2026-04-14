package com.zomato.pulsemqtt.commands

/**
 * Represents the type of MQTT command being executed by the client.
 *
 * This enum is used internally for:
 * - Tracking command lifecycle and metrics
 * - Logging and debugging MQTT operations
 * - Identifying command-specific behavior and retries
 */
enum class CommandType {
    CONNECT, DISCONNECT, PUBLISH, SUBSCRIBE, UNSUBSCRIBE
}
