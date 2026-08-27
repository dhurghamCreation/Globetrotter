package com.globetrotter.app.alert

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.globetrotter.app.platform.appContext

/**
 * Schedules city-hour reminders through Android's [AlarmManager]. The alarm fires an
 * [AlarmReceiver] broadcast that posts a system notification. Daily alerts use an
 * inexact repeating alarm (no exact-alarm permission needed); one-shot alerts fire once.
 */
actual class LocalAlarmScheduler {

    private val context: Context get() = appContext()
    private val alarmManager get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    actual fun schedule(request: AlarmRequest) {
        pendingIds.add(request.alertId)
        val pi = pendingIntent(request.alertId)
        val triggerAt = request.triggerEpochMillis.coerceAtLeast(System.currentTimeMillis())
        if (request.repeatDaily) {
            // Inexact daily repeat — good enough for "when it's 17:00" and free of the
            // SCHEDULE_EXACT_ALARM runtime permission gate on Android 12+.
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                AlarmManager.INTERVAL_DAY,
                pi,
            )
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    actual fun cancel(alertId: String) {
        pendingIds.remove(alertId)
        try {
            alarmManager.cancel(pendingIntent(alertId))
        } catch (t: Throwable) {
            // ignore — cancelling a never-scheduled id is a no-op.
        }
    }

    actual fun cancelAll() {
        pendingIds.toList().forEach { cancel(it) }
    }

    private fun pendingIntent(alertId: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = "com.globetrotter.app.alert.ALERT"
            flags = Intent.FLAG_INCLUDE_STOPPED_PACKAGES
            putExtra(AlarmReceiver.EXTRA_ALERT_ID, alertId)
            putExtra(AlarmReceiver.EXTRA_TITLE, "Globetrotter alert")
            putExtra(AlarmReceiver.EXTRA_MESSAGE, "It's time!")
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(context, alertId.hashCode(), intent, flags)
    }

    private companion object {
        val pendingIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    }
}