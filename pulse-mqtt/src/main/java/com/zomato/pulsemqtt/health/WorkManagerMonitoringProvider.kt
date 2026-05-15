
package com.zomato.pulsemqtt.health

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Health monitoring strategy using WorkManager for battery-efficient periodic health checks.
 *
 * Schedules [HealthCheckWorker] to run at intervals specified in [config] with network connectivity
 * constraint. WorkManager handles scheduling with respect to battery optimization and Doze mode.
 *
 * @param context The application context for WorkManager operations
 * @param config Configuration specifying monitoring frequency
 * @param healthCheck Callback to invoke for health verification
 *
 * @see HealthCheckWorker
 * @see AlarmManagerMonitoringProvider
 */
internal class WorkManagerMonitoringProvider(
    context: Context?,
    config: HealthMonitoringConfig,
    healthCheck: () -> Unit
) : HealthMonitoringStrategy(context, config, healthCheck) {

    /**
     * UUID of the scheduled work request. Tracked for reference but cancellation uses work name.
     */
    private var workId: UUID? = null

    /**
     * Starts periodic health monitoring by scheduling [HealthCheckWorker] with WorkManager.
     *
     * Creates a periodic work request with network connectivity constraint and enqueues it
     * with REPLACE policy. Sets the [HealthCheckWorker.healthCheck] callback for execution.
     */
    override fun start() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<HealthCheckWorker>(
            config.monitoringFreqSeconds, TimeUnit.SECONDS
        )
            .setConstraints(constraints)
            .build()

        workId = workRequest.id
        HealthCheckWorker.healthCheck = healthCheck

        context ?: return
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(
                "mqtt_health_check",
                ExistingPeriodicWorkPolicy.REPLACE,
                workRequest
            )
    }

    /**
     * Stops health monitoring by canceling the scheduled work.
     *
     * Cancels the periodic work request and clears the work ID.
     */
    override fun stop() {
        context ?: return
        WorkManager.getInstance(context).cancelUniqueWork("mqtt_health_check")
        workId = null
    }
}
