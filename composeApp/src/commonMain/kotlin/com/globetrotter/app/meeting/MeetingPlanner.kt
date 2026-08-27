package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** A person's local working window (clock times in their own city). */
data class WorkingHours(
    val startHour: Int,
    val startMinute: Int = 0,
    val endHour: Int,
    val endMinute: Int = 0,
) {
    /** 9:00 → 540, 17:00 → 1020 (minutes since local midnight). */
    val startsAfterMinutes: Int get() = startHour * 60 + startMinute
    val endsAfterMinutes: Int get() = endHour * 60 + endMinute
}

/** A time span (in UTC) when at least [requiredCount] cities are simultaneously at work. */
data class OverlapWindow(
    val cities: List<City>,
    val start: Instant,
    val end: Instant,
) {
    val duration: Duration get() = end - start
}

/**
 * Pure, side-effect-free "when is everyone free?" math. For each city it expands the
 * local working window over the next [forecastDays] calendar days into UTC intervals,
 * then sweeps over time to find maximal spans where at least [requiredCount] cities
 * are simultaneously within their working hours. No UI, no platform APIs → runs
 * identically on every target and is trivially unit-testable.
 */
object MeetingPlanner {

    fun computeOverlaps(
        cities: List<City>,
        hoursByCity: Map<String, WorkingHours>,
        forecastDays: Int = 7,
        requiredCount: Int = cities.size,
        from: Instant = Clock.System.now(),
    ): List<OverlapWindow> {
        if (cities.isEmpty() || requiredCount > cities.size) return emptyList()

        val intervals = cities.flatMap { city ->
            val hours = hoursByCity[city.id]
                ?: WorkingHours(startHour = 9, endHour = 17) // sensible default
            buildDailyIntervals(city, hours, forecastDays, from)
        }

        // Sweep a sorted set of boundary instants and union any segment covered by
        // >= requiredCount intervals into maximal "everyone available" windows.
        val points = intervals.flatMap { listOf(it.first, it.second) }.distinct().sorted()
        if (points.size < 2) return emptyList()

        val windows = mutableListOf<OverlapWindow>()
        var runStart: Instant? = null
        var runCities: Set<String> = emptySet()

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (a == b) continue

            val mid = a + (b - a) / 2
            val activeIds = intervals
                .filter { it.first <= mid && it.second > mid }
                .map { it.third }
                .toSet()

            if (activeIds.size >= requiredCount) {
                if (runStart == null) {
                    runStart = a
                    runCities = activeIds
                }
            } else if (runStart != null) {
                windows += OverlapWindow(
                    cities = cities.filter { it.id in runCities },
                    start = runStart,
                    end = a,
                )
                runStart = null
            }
        }

        runStart?.let { start ->
            windows += OverlapWindow(
                cities = cities.filter { it.id in runCities },
                start = start,
                end = points.last(),
            )
        }

        return windows.sortedBy { it.start }
    }

    /** Triples of (utc start, utc end, city id) for one city across [forecastDays] days. */
    private fun buildDailyIntervals(
        city: City,
        hours: WorkingHours,
        forecastDays: Int,
        from: Instant,
    ): List<Triple<Instant, Instant, String>> {
        val zone = runCatching { city.timeZone }.getOrNull() ?: return emptyList()
        val today = from.toLocalDateTime(zone).date

        return (0 until forecastDays).mapNotNull { dayOffset ->
            val date = today.plus(dayOffset, DateTimeUnit.DAY)

            val startLocal = LocalDateTime(date.year, date.month, date.dayOfMonth, hours.startHour, hours.startMinute)
            val startUtc = runCatching { startLocal.toInstant(zone) }.getOrNull() ?: return@mapNotNull null

            // End lands on the next date when the window crosses midnight (e.g. 22:00–02:00).
            var endLocal = LocalDateTime(date.year, date.month, date.dayOfMonth, hours.endHour, hours.endMinute)
            if (hours.endsAfterMinutes <= hours.startsAfterMinutes) {
                val next = date.plus(1, DateTimeUnit.DAY)
                endLocal = LocalDateTime(next.year, next.month, next.dayOfMonth, hours.endHour, hours.endMinute)
            }
            val endUtc = runCatching { endLocal.toInstant(zone) }.getOrNull() ?: return@mapNotNull null
            if (endUtc <= startUtc) return@mapNotNull null // degenerate window; skip

            Triple(startUtc, endUtc, city.id)
        }
    }
}