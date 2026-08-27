package com.globetrotter.app.alert

import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * A saved reminder that fires when a pinned city's local clock reaches [targetHour]
 * (hour 0..23, on the hour). [CityName] is denormalised onto the row so the DB doesn't
 * need to join back to [com.globetrotter.app.model.City] (a city may also be renamed).
 */
data class Alert(
    val id: String,
    val cityId: String,
    val cityName: String,
    val zoneId: String,
    val targetHour: Int,
    val repeatDaily: Boolean,
    val createdAtEpochMillis: Long,
)

/**
 * The absolute scheduling request handed to the platform notifier. [triggerEpochMillis]
 * is the firewall wall-clock instant (epoch millis) when the alert should fire; the
 * platform resolves that to a real system event.
 */
data class AlarmRequest(
    val alertId: String,
    val title: String,
    val message: String,
    val triggerEpochMillis: Long,
    val repeatDaily: Boolean,
)

/**
 * Pure, shared trigger maths — no platform APIs, so it's trivially unit-testable.
 * The alert fires when the city's wall clock hits [targetHour]:00. The "next" instant is
 * derived from the resident [TimeZone] (DST-aware) so a city on daylight saving fires at
 * the correct gap-in-time.
 */
object AlertMath {

    /**
     * The earliest instant >= [from] (default now) whose local time in [zone] has hour
     * [targetHour] and minute 0. If that time today has already passed, rolls to tomorrow.
     */
    fun nextTrigger(
        zone: TimeZone,
        targetHour: Int,
        from: Instant = Clock.System.now(),
    ): Instant {
        val hour = targetHour.coerceIn(0, 23)
        var date = from.toLocalDateTime(zone).date
        var candidate = atHour(date, hour, zone)
        if (candidate <= from) {
            date = date.plus(1, DateTimeUnit.DAY)
            candidate = atHour(date, hour, zone)
        }
        return candidate
    }

    private fun atHour(date: LocalDate, hour: Int, zone: TimeZone): Instant =
        LocalDateTime(date.year, date.month, date.dayOfMonth, hour, 0).toInstant(zone)
}