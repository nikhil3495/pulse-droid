
package com.zomato.pulsemqtt

import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.data.CommandResult
import com.zomato.pulsemqtt.listeners.MqttUpdatesListener

/**
 * Manages MQTT event listeners and dispatches events to all registered listeners.
 */
internal class MqttUpdatesListenerManager(private val bridge: PulseMqttKitBridge) {
    private val listeners = mutableListOf<MqttUpdatesListener>()

    /**
     * Adds a listener to receive MQTT events.
     */
    @Synchronized
    fun addListener(listener: MqttUpdatesListener) {
        listeners.add(listener)
    }

    /**
     * Removes a previously registered listener.
     */
    @Synchronized
    fun removeListener(listener: MqttUpdatesListener) {
        listeners.remove(listener)
    }

    /**
     * Returns the number of currently registered listeners.
     */
    @Synchronized
    fun getListenersCount(): Int {
        return listeners.size
    }

    /**
     * Notifies all listeners that a command has been submitted.
     */
    fun notifyCommandSubmitted(command: MqttCommand) {
        val snapshot = listeners.toList()
        snapshot.forEach {
            it.onCommandSubmitted(command)
        }
    }

    /**
     * Notifies all listeners about command execution result.
     */
    fun notifyCommandResult(command: MqttCommand, result: CommandResult) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for command: $command and  result: $result")
        snapshot.forEach {
            when (result) {
                is CommandResult.Success -> {
                    bridge.getLogger()?.info("Sending notifying result for success and time is : ${result.totalTimeMillis}")
                    it.onCommandSuccess(command, result)
                }
                is CommandResult.Failure -> {
                    bridge.getLogger()?.info("Sending notifying result for failure and time is : ${result.totalTimeMillis}")

                    it.onCommandFailure(command, result)
                }
                is CommandResult.Ignored -> {
                    bridge.getLogger()?.info("Sending notifying result for ignored and time is : ${result.totalTimeMillis}")
                    it.onCommandIgnored(command, result)
                }
                is CommandResult.None -> {
                    it.onCommandNone(command, result)
                }
            }
        }
    }

    /**
     * Notifies all listeners that MQTT connection was lost.
     */
    fun notifyConnectionLost(cause: Throwable?) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for connection lost")
        listeners.toList().forEach { it.onMqttConnectionLost(cause) }
    }

    /**
     * Notifies all listeners about a received MQTT message.
     */
    fun notifyMessageReceived(
        topic: String?,
        message: String?,
        topicMessage: TopicMessage<*>
    ) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for message received.")
        listeners.toList()
            .forEach { it.onMqttMessageReceived(topic, message, topicMessage) }
    }

    /**
     * Notifies all listeners about internet connectivity status change.
     */
    fun notifyInternetConnectionStatusChanged(isConnected: Boolean) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for internet connection status, isConnected : $isConnected")
        listeners.toList().forEach { it.onInternetConnectionStatusChanged(isConnected = isConnected) }
    }

    /**
     * Notifies all listeners that MQTT connection is complete.
     */
    fun notifyConnectComplete(reconnect: Boolean, serverUri: String?) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for connect complete")
        listeners.toList().forEach { it.onMqttConnectComplete(reconnect, serverUri) }
    }

    /**
     * Notifies all listeners that message delivery is complete.
     */
    fun notifyDeliveryComplete(token: String) {
        val snapshot = listeners.toList()
        bridge.getLogger()?.info("Notifying ${snapshot.size} listeners for delivery complete")
        listeners.toList().forEach { it.onMqttDeliveryComplete(token) }
    }

    /**
     * Clears all registered listeners and performs cleanup.
     */
    suspend fun cleanup() {
        listeners.clear()
        bridge.getLogger()?.info("MqttListenerManager cleanup completed")
    }
}
