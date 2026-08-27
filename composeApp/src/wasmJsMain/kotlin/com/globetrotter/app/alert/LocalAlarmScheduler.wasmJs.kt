package com.globetrotter.app.alert

/**
 * The web build has no OS notification scheduler, so reminders are stored and listed in-app
 * but not delivered to the system. A no-op keeps the expect/actual contract compiling.
 */
actual class LocalAlarmScheduler {
    actual fun schedule(request: AlarmRequest) = Unit
    actual fun cancel(alertId: String) = Unit
    actual fun cancelAll() = Unit
}