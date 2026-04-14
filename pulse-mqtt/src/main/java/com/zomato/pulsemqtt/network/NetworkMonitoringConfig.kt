
package com.zomato.pulsemqtt.network

import com.google.gson.annotations.Expose
import java.io.Serializable

/**
 * Configuration for network connectivity monitoring.
 *
 * When enabled, monitors network state changes and notifies listeners
 * about connectivity status via [MqttUpdatesListener.onInternetConnectionStatusChanged].
 *
 * @property enabled Whether network monitoring is active
 */
class NetworkMonitoringConfig(
    @Expose val enabled: Boolean = false
) : Serializable
