package com.globetrotter.app.alert

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Fires when an [AlarmManager] alarm hits its trigger: posts a system notification for the
 * city-hour reminder. Also creates the notification channel on first use.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alertId = intent.getStringExtra(EXTRA_ALERT_ID) ?: return
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Globetrotter"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "It's time!"

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val notification: Notification =
            if (Build.VERSION.SDK_INT >= 26) {
                Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setAutoCancel(true)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setAutoCancel(true)
                    .build()
            }

        manager.notify(alertId.hashCode(), notification)
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "City-time alerts",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Reminders when a city's local clock reaches a chosen hour"
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val EXTRA_ALERT_ID = "alertId"
        const val EXTRA_TITLE = "title"
        const val EXTRA_MESSAGE = "message"
        const val CHANNEL_ID = "globetrotter_city_alerts"
    }
}