
package com.zomato.pulsemqtt

import android.content.Context
import com.zomato.pulsemqtt.commands.ConnectCommand
import com.zomato.pulsemqtt.commands.MqttCommand
import com.zomato.pulsemqtt.data.ConnectionOptions
import com.zomato.pulsemqtt.health.AlarmManagerMonitoringProvider
import com.zomato.pulsemqtt.health.HealthMonitoringType
import com.zomato.pulsemqtt.health.MqttHealthMonitor
import com.zomato.pulsemqtt.health.WorkManagerMonitoringProvider
import com.zomato.pulsemqtt.listeners.MqttUpdatesListener
import com.zomato.pulsemqtt.policies.RetryPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Internal implementation of PulseMqttKit managing MQTT operations, listeners, and health monitoring.
 *
 * Coordinates between command handler, listener manager, and health monitor to provide
 * complete MQTT functionality.
 */
internal class PulseMqttKitInternal {
    private var bridge: PulseMqttKitBridge? = null
    private var listenerManager: MqttUpdatesListenerManager? = null
    private var commandHandler: MqttCommandHandler? = null
    private var healthMonitor: MqttHealthMonitor? = null
    private var context: Context? = null

    /**
     * Initializes the MQTT client with context and bridge.
     *
     * Sets up listener manager and command handler for MQTT operations.
     */
    fun initialize(context: Context, bridge: PulseMqttKitBridge) {
        this.bridge = bridge
        this.context = context
        bridge.getLogger()?.info("Initializing MqttKitInternal")
        listenerManager = MqttUpdatesListenerManager(bridge)
        commandHandler = MqttCommandHandler(context, listenerManager, bridge)
        commandHandler?.initialize()
        bridge.getLogger()?.info("MqttKitInternal initialization completed")
    }

    /**
     * Stops periodic health monitoring of MQTT connection.
     */
    fun stopHealthMonitoring() {
        healthMonitor?.stopMonitoring()
        bridge?.getLogger()?.info("Health monitoring stopped")
    }

    /**
     * Starts periodic health monitoring to check connection status and auto-reconnect.
     *
     * Uses WorkManager or AlarmManager based on configuration to periodically verify
     * connection health and trigger reconnection if needed.
     */
    fun startHealthMonitoring() {
        val config = bridge?.getHealthMonitoringConfig() ?: return
        bridge?.getLogger()?.info("Initializing health monitoring")
        val mqttConnectionHealthCheck: () -> Unit = {
            if (commandHandler?.isConnected() != true) {
                bridge?.getLogger()
                    ?.warning("Health check: Mqtt not connected, triggering reconnect via health monitor")
                bridge?.getCustomCoroutineScope()?.launch(Dispatchers.IO) {
                    commandHandler?.getConnectionOptions()?.let { connect(connectionOptions = it) }
                }
            } else {
                bridge?.getLogger()?.debug("Health check: Mqtt connection is healthy")
            }
        }

        val healthCheck = this.bridge?.getHealthMonitoringConfig()?.healthCheck
        val strategy = when (config.type) {
            HealthMonitoringType.ALARM_MANAGER -> AlarmManagerMonitoringProvider(
                context, config,
                healthCheck ?: mqttConnectionHealthCheck
            )

            HealthMonitoringType.WORK_MANAGER -> WorkManagerMonitoringProvider(
                context, config,
                healthCheck ?: mqttConnectionHealthCheck
            )
        }

        healthMonitor = MqttHealthMonitor(strategy)
        healthMonitor?.startMonitoring()
        bridge?.getLogger()?.info("MQTT health monitoring setup completed")
    }

    /**
     * Submits an MQTT command for asynchronous execution.
     */
    fun submitCommand(command: MqttCommand) {
        bridge?.getLogger()?.debug("Submitting command: ${command.type} ")
        bridge?.getCustomCoroutineScope()?.launch(Dispatchers.IO) {
            commandHandler?.submitCommand(command)
        }
    }

    /**
     * Registers a listener to receive MQTT events.
     */
    fun addListener(listener: MqttUpdatesListener) {
        bridge?.getLogger()?.debug("Adding listener: ${listener.javaClass.simpleName}")
        listenerManager?.addListener(listener)
    }

    /**
     * Unregisters a previously registered listener.
     */
    fun removeListener(listener: MqttUpdatesListener) {
        bridge?.getLogger()?.debug("Removing listener: ${listener.javaClass.simpleName}")
        listenerManager?.removeListener(listener)
    }

    /**
     * Returns the count of currently registered listeners.
     */
    fun getListenersCount(): Int = listenerManager?.getListenersCount() ?: 0

    /**
     * Establishes connection to MQTT broker with the specified options.
     */
    suspend fun connect(connectionOptions: ConnectionOptions) {
        bridge?.getLogger()?.info("Initiating connection to ${connectionOptions.serverUri}")
        commandHandler?.submitCommand(
            ConnectCommand(
                connectionOptions = connectionOptions,
                retryPolicy = RetryPolicy.none()
            )
        )
    }

    /**
     * Checks if currently connected to MQTT broker.
     *
     * @return `true` if connected, `false` if not, or `null` if not initialized
     */
    fun isConnected(): Boolean? = commandHandler?.isConnected()

    /**
     * Checks if connection attempt is in progress.
     *
     * @return `true` if connecting, `false` if not, or `null` if not initialized
     */
    fun isConnecting(): Boolean? = commandHandler?.isConnecting()

    /**
     * Gracefully shuts down the MQTT client and releases all resources.
     *
     * Stops health monitoring, unsubscribes from all topics, disconnects from broker,
     * clears listeners, and invokes optional post-shutdown callback.
     *
     * @param postShutDownExecution Optional callback to execute after shutdown completes
     */
    fun shutDown(postShutDownExecution: (() -> Unit)? = null) {
        bridge?.getLogger()?.info("Initiating shutdown of mqtt sdk....")
        bridge?.getCustomCoroutineScope()?.launch(Dispatchers.IO) {
            healthMonitor?.stopMonitoring()
            commandHandler?.shutdown()
            listenerManager?.cleanup()
            bridge?.getLogger()?.info("Mqtt sdk shutdown completed !!!")
            postShutDownExecution?.invoke()
        }
    }
}
