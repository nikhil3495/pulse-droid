
package com.zomato.pulsemqtt.health

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * WorkManager worker that performs periodic MQTT connection health checks.
 *
 * This worker is scheduled by [WorkManagerMonitoringProvider] to run periodic health checks
 * in a battery-efficient manner. When executed by WorkManager, it invokes the registered
 * [healthCheck] callback to verify connection health.
 *
 * @param context The application context
 * @param params Parameters for configuring the worker
 *
 * @see WorkManagerMonitoringProvider
 * @see HealthCheckBroadcastReceiver
 */
internal class HealthCheckWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        /**
         * Callback invoked when the worker executes a health check.
         *
         * Set by [WorkManagerMonitoringProvider] when monitoring starts and cleared when monitoring stops.
         * The callback should perform connection health verification and trigger recovery actions if needed.
         */
        var healthCheck: (() -> Unit)? = null
    }

    /**
     * Executes the health check on a background thread.
     *
     * Invokes the registered [healthCheck] callback to perform health monitoring.
     * If no callback is registered, does nothing.
     *
     * @return [Result.success] indicating the work completed successfully
     */
    override suspend fun doWork(): Result {
        healthCheck?.invoke()
        return Result.success()
    }
}
