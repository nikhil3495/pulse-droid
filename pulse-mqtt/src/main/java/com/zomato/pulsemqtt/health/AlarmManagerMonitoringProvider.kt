
package com.zomato.pulsemqtt.health

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Health monitoring strategy using AlarmManager for precise timing of health checks.
 *
 * Schedules exact alarms to trigger [HealthCheckBroadcastReceiver] at intervals specified
 * in [config]. Uses RTC_WAKEUP to ensure alarms fire even if device is in sleep mode.
 *
 * @param context The application context for AlarmManager and BroadcastReceiver operations
 * @param config Configuration specifying monitoring frequency
 * @param healthCheck Callback to invoke for health verification
 *
 * @see HealthCheckBroadcastReceiver
 * @see WorkManagerMonitoringProvider
 */
internal class AlarmManagerMonitoringProvider(
    context: Context?,
    config: HealthMonitoringConfig,
    healthCheck: () -> Unit
) : HealthMonitoringStrategy(context, config, healthCheck) {

    /**
     * PendingIntent used to trigger the health check broadcast. Tracked for cancellation.
     */
    private var alarmPendingIntent: PendingIntent? = null

    /**
     * Starts health monitoring by scheduling an exact alarm with AlarmManager.
     *
     * Creates a PendingIntent for [HealthCheckBroadcastReceiver], sets the [healthCheck]
     * callback, and schedules an exact alarm at the configured interval.
     */
    override fun start() {
        val alarmManager = context?.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, HealthCheckBroadcastReceiver::class.java)
        alarmPendingIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getBroadcast(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
        HealthCheckBroadcastReceiver.healthCheck = healthCheck

        alarmPendingIntent ?: return

        try {
            alarmManager.setExact(
                AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + config.monitoringFreqSeconds.times(1000),
                alarmPendingIntent!!
            )
        } catch (_: Throwable) {
        }
    }

    /**
     * Stops health monitoring by canceling the scheduled alarm.
     *
     * Cancels the alarm with AlarmManager and clears the pending intent reference.
     */
    override fun stop() {
        val alarmManager = context?.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmPendingIntent?.let { alarmManager.cancel(it) }
        alarmPendingIntent = null
    }
}
