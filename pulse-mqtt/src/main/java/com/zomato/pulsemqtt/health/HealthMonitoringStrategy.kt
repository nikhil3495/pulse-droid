
package com.zomato.pulsemqtt.health

import android.content.Context

/**
 * Abstract base class for health monitoring strategies.
 *
 * Defines the contract for implementing different health monitoring approaches
 * (e.g., AlarmManager, WorkManager). Subclasses implement specific scheduling mechanisms.
 *
 * @property context The application context used for scheduling health checks
 * @property config Configuration specifying monitoring frequency and type
 * @property healthCheck Callback to invoke for performing health verification
 *
 * @see AlarmManagerMonitoringProvider
 * @see WorkManagerMonitoringProvider
 */
abstract class HealthMonitoringStrategy(
    protected val context: Context?,
    protected val config: HealthMonitoringConfig,
    protected val healthCheck: () -> Unit
) {
    /**
     * Starts periodic health monitoring using the strategy-specific scheduling mechanism.
     *
     * Implementations should schedule recurring health checks at the interval
     * specified in [config.monitoringFreqSeconds].
     */
    abstract fun start()

    /**
     * Stops health monitoring and cancels all scheduled health checks.
     *
     * Implementations should clean up any resources and cancel pending work.
     */
    abstract fun stop()
}
