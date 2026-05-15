
package com.zomato.pulsemqtt.health

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver that receives periodic health check broadcasts from AlarmManager.
 *
 * This receiver is registered by [AlarmManagerMonitoringProvider] to receive periodic
 * broadcasts for MQTT connection health monitoring. When a broadcast is received, it
 * invokes the registered [healthCheck] callback to verify connection health.
 *
 * @see AlarmManagerMonitoringProvider
 * @see HealthCheckWorker
 */
internal class HealthCheckBroadcastReceiver : BroadcastReceiver() {

    companion object {
        /**
         * Callback invoked when health check broadcast is received.
         *
         * Set by [AlarmManagerMonitoringProvider] when monitoring starts and cleared when monitoring stops.
         * The callback should perform connection health verification and trigger recovery actions if needed.
         */
        var healthCheck: (() -> Unit)? = null
    }

    /**
     * Called when the BroadcastReceiver receives an alarm broadcast.
     *
     * Invokes the registered [healthCheck] callback to perform health monitoring.
     * If no callback is registered, does nothing.
     *
     * @param context The Context in which the receiver is running
     * @param intent The Intent being received
     */
    override fun onReceive(context: Context?, intent: Intent?) {
        healthCheck?.invoke()
    }
}
