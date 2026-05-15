
package com.zomato.pulsemqtt.health

/**
 * Facade for managing MQTT connection health monitoring.
 *
 * Delegates to the configured [HealthMonitoringStrategy] to start and stop
 * periodic health checks using the appropriate scheduling mechanism.
 *
 * @property strategy The monitoring strategy (AlarmManager or WorkManager) to use
 *
 * @see HealthMonitoringStrategy
 * @see AlarmManagerMonitoringProvider
 * @see WorkManagerMonitoringProvider
 */
class MqttHealthMonitor(
    private val strategy: HealthMonitoringStrategy
) {
    /**
     * Starts periodic health monitoring using the configured strategy.
     *
     * Delegates to [HealthMonitoringStrategy.start] to begin scheduling health checks.
     */
    fun startMonitoring() = strategy.start()

    /**
     * Stops health monitoring and cancels all scheduled health checks.
     *
     * Delegates to [HealthMonitoringStrategy.stop] to stop scheduling and clean up resources.
     */
    fun stopMonitoring() = strategy.stop()
}
