package com.globetrotter.app.timezone

import com.globetrotter.app.model.City
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * A snapshot of one city's time, computed from a single shared [Instant] so every
 * city on the grid is guaranteed consistent with the others (no drift between rows).
 */
data class CityTimeSnapshot(
    val city: City,
    val localDateTime: LocalDateTime,
    val utcOffsetHours: Double,
    val isYesterday: Boolean,
    val isTomorrow: Boolean,
)

object TimeMath {

    /**
     * Builds a snapshot for every city relative to [referenceCity] (usually "Home"),
     * all computed from the exact same instant so comparisons are apples-to-apples.
     *
     * Every wall-clock/offset value is derived from [kotlinx.datetime.TimeZone] at the
     * given [now] — never from a static offset — so DST transitions and government
     * tzdb changes (daylight saving abolished, zones renamed, etc.) are handled
     * automatically by the platform's up-to-date timezone database. Any city whose
     * zone ID can no longer be resolved (removed/renamed zone) is skipped instead of
     * crashing the grid, and the healthy cities continue to render.
     */
    fun buildGrid(
        cities: List<City>,
        referenceCity: City,
        now: Instant = Clock.System.now(),
    ): List<CityTimeSnapshot> {
        // Resolve the reference date defensively: if "Home" has an unresolvable zone
        // the grid should still work — we just lose Yesterday/Tomorrow labelling.
        val referenceDate = runCatching { now.toLocalDateTime(referenceCity.timeZone).date }.getOrNull()

        return cities.mapNotNull { city ->
            val zone = runCatching { city.timeZone }.getOrNull() ?: return@mapNotNull null
            val local = now.toLocalDateTime(zone)
            val offsetSeconds = zone.offsetAt(now).totalSeconds
            CityTimeSnapshot(
                city = city,
                localDateTime = local,
                utcOffsetHours = offsetSeconds / 3600.0,
                isYesterday = referenceDate != null && local.date < referenceDate,
                isTomorrow = referenceDate != null && local.date > referenceDate,
            )
        }
    }

    /** Hours between two cities at this exact instant (positive = [to] is ahead of [from]). */
    fun hourDifference(from: City, to: City, now: Instant = Clock.System.now()): Double {
        val fromZone = runCatching { from.timeZone }.getOrNull() ?: TimeZone.UTC
        val toZone = runCatching { to.timeZone }.getOrNull() ?: TimeZone.UTC
        val fromOffset = fromZone.offsetAt(now).totalSeconds
        val toOffset = toZone.offsetAt(now).totalSeconds
        return (toOffset - fromOffset) / 3600.0
    }

    /**
     * Given a desired local meeting time in [anchorCity], returns the equivalent local
     * time in every other city — the classic "find a meeting slot across timezones" problem.
     */
    fun meetingTimeAcrossCities(
        anchorCity: City,
        anchorLocalTime: LocalDateTime,
        otherCities: List<City>,
    ): Map<City, LocalDateTime> {
        // kotlinx-datetime provides LocalDateTime.toInstant(TimeZone) out of the box.
        val anchorZone = runCatching { anchorCity.timeZone }.getOrElse { TimeZone.UTC }
        val instant = anchorLocalTime.toInstant(anchorZone)
        return otherCities.associateWith { city ->
            val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
            instant.toLocalDateTime(zone)
        }
    }
}
