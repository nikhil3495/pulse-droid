
package com.zomato.pulsemqtt.health

import com.google.gson.annotations.Expose

/**
 * Configuration for MQTT connection health monitoring.
 *
 * Defines how often health checks should run, which monitoring strategy to use,
 * and the callback to invoke for performing health verification.
 *
 * @property monitoringFreqSeconds Interval between health checks in seconds. Default is 30 seconds.
 * @property type The monitoring strategy to use. Default is [HealthMonitoringType.WORK_MANAGER].
 * @property healthCheck Callback invoked to perform health checks. Should verify connection and trigger recovery if needed.
 *
 * @see HealthMonitoringType
 * @see HealthCheckWorker
 * @see HealthCheckBroadcastReceiver
 */
data class HealthMonitoringConfig(
    @Expose val monitoringFreqSeconds: Long = 30,
    @Expose val type: HealthMonitoringType = HealthMonitoringType.WORK_MANAGER,
    @Expose var healthCheck: (() -> Unit)? = null
)
