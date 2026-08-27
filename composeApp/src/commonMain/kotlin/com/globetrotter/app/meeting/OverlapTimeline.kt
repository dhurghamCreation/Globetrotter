package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.hours

/**
 * Pure helpers behind the 24-hour "working-hours overlay" timeline. For each city it
 * decides, per UTC hour of a reference day, whether that city is inside its local
 * working window — so the UI can paint green "working" bands and a shared overlap band
 * without any platform logic. Testable independently in commonTest.
 */
object OverlapTimeline {

    data class CityRow(
        val city: City,
        val working: List<Boolean>, // index = 0..23 (24 entries), UTC hour
    )

    /**
     * @return (per-city rows, a 24-entry boolean list where true means EVERY selected
     * city is simultaneously at work during that UTC hour).
     */
    fun coverage(
        cities: List<City>,
        hoursByCity: Map<String, WorkingHours>,
        from: Instant,
    ): Pair<List<CityRow>, List<Boolean>> {
        if (cities.isEmpty()) return Pair(emptyList(), List(24) { false })

        val dayUtc = from.toLocalDateTime(TimeZone.UTC).date
        val dayStart = LocalDateTime(dayUtc.year, dayUtc.month, dayUtc.dayOfMonth, 0, 0)
            .toInstant(TimeZone.UTC)

        val rows = cities.map { city ->
            val hours = hoursByCity[city.id] ?: WorkingHours(startHour = 9, endHour = 17)
            val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
            CityRow(
                city = city,
                working = List(24) { h ->
                    val anchor = dayStart + h.toLong().hours
                    val local = anchor.toLocalDateTime(zone)
                    isHourWorking(local.hour, hours)
                },
            )
        }

        val overlap = rows.fold(List(24) { true } as List<Boolean>) { acc: List<Boolean>, row: CityRow ->
            acc.zip(row.working) { a: Boolean, b: Boolean -> a && b }
        }
        return Pair(rows, overlap)
    }

    /** True if [localHour] (0..23) falls inside [hours], including overnight windows. */
    fun isHourWorking(localHour: Int, hours: WorkingHours): Boolean {
        val h = localHour.coerceIn(0, 23)
        return if (hours.endsAfterMinutes > hours.startsAfterMinutes) {
            h * 60 >= hours.startsAfterMinutes && h * 60 < hours.endsAfterMinutes
        } else {
            // Overnight window (e.g. 22:00–02:00): late OR very early.
            h * 60 >= hours.startsAfterMinutes || h * 60 < hours.endsAfterMinutes
        }
    }
}