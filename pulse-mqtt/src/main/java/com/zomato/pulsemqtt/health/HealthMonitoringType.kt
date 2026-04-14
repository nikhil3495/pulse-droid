
package com.zomato.pulsemqtt.health

/**
 * Defines the available strategies for scheduling periodic MQTT health checks.
 *
 * @see AlarmManagerMonitoringProvider
 * @see WorkManagerMonitoringProvider
 * @see HealthMonitoringConfig
 */
enum class HealthMonitoringType {
    /**
     * Uses Android's AlarmManager for precise timing of health checks.
     * Suitable for time-critical monitoring with exact intervals.
     */
    ALARM_MANAGER,

    /**
     * Uses WorkManager for battery-efficient health checks.
     * Suitable for flexible timing with better battery optimization.
     */
    WORK_MANAGER
}
