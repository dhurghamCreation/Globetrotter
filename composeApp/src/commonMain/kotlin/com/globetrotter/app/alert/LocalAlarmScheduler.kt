package com.globetrotter.app.alert

/**
 * Schedules (or cancels) a one-shot / repeating OS notification at the absolute instant
 * [AlarmRequest.triggerEpochMillis] (epoch millis). Each platform provides a real backend:
 *  - Android: `AlarmManager` + a [android.app.BroadcastReceiver].
 *  - Desktop: a hidden system-tray [notifier] with a background timer.
 *  - Web: no native scheduler — the no-op actual keeps the app compiling everywhere.
 */
expect class LocalAlarmScheduler() {
    fun schedule(request: AlarmRequest)
    fun cancel(alertId: String)
    fun cancelAll()
}