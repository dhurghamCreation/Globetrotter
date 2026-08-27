package com.globetrotter.app.model

import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * A city pinned to the user's timezone grid.
 *
 * [zoneId] must be a valid IANA identifier (e.g. "Asia/Tokyo", "Europe/Dublin")
 * so that [kotlinx.datetime.TimeZone.of] can resolve it on every platform.
 */
data class City(
    val id: String,
    val displayName: String,
    val zoneId: String,
) {
    val timeZone: TimeZone get() = TimeZone.of(zoneId)

    /** The current wall-clock time in this city, computed from the shared system clock. */
    fun currentLocalTime(clock: Clock = Clock.System): LocalDateTime =
        clock.now().toLocalDateTime(timeZone)

    companion object {
        /**
         * Full catalogue of major world cities the user can pin to their grid.
         * [zoneId] must be a valid IANA timezone on every platform.
         */
        val ALL_CITIES: List<City> = listOf(
            City("home", "Home", TimeZone.currentSystemDefault().id),
            // North America
            City("nyc", "New York", "America/New_York"),
            City("los-angeles", "Los Angeles", "America/Los_Angeles"),
            City("chicago", "Chicago", "America/Chicago"),
            City("denver", "Denver", "America/Denver"),
            City("vancouver", "Vancouver", "America/Vancouver"),
            City("toronto", "Toronto", "America/Toronto"),
            City("mexico-city", "Mexico City", "America/Mexico_City"),
            City("saopaulo", "São Paulo", "America/Sao_Paulo"),
            City("buenos-aires", "Buenos Aires", "America/Argentina/Buenos_Aires"),
            // Europe
            City("london", "London", "Europe/London"),
            City("dublin", "Dublin", "Europe/Dublin"),
            City("lisbon", "Lisbon", "Europe/Lisbon"),
            City("madrid", "Madrid", "Europe/Madrid"),
            City("paris", "Paris", "Europe/Paris"),
            City("berlin", "Berlin", "Europe/Berlin"),
            City("amsterdam", "Amsterdam", "Europe/Amsterdam"),
            City("rome", "Rome", "Europe/Rome"),
            City("stockholm", "Stockholm", "Europe/Stockholm"),
            City("oslo", "Oslo", "Europe/Oslo"),
            City("copenhagen", "Copenhagen", "Europe/Copenhagen"),
            City("warsaw", "Warsaw", "Europe/Warsaw"),
            City("moscow", "Moscow", "Europe/Moscow"),
            City("istanbul", "Istanbul", "Europe/Istanbul"),
            // Africa & Middle East
            City("cairo", "Cairo", "Africa/Cairo"),
            City("lagos", "Lagos", "Africa/Lagos"),
            City("johannesburg", "Johannesburg", "Africa/Johannesburg"),
            City("nairobi", "Nairobi", "Africa/Nairobi"),
            City("dubai", "Dubai", "Asia/Dubai"),
            City("jerusalem", "Jerusalem", "Asia/Jerusalem"),
            City("riyadh", "Riyadh", "Asia/Riyadh"),
            // Asia & Pacific
            City("mumbai", "Mumbai", "Asia/Kolkata"),
            City("delhi", "New Delhi", "Asia/Kolkata"),
            City("karachi", "Karachi", "Asia/Karachi"),
            City("dhaka", "Dhaka", "Asia/Dhaka"),
            City("singapore", "Singapore", "Asia/Singapore"),
            City("hong-kong", "Hong Kong", "Asia/Hong_Kong"),
            City("shanghai", "Shanghai", "Asia/Shanghai"),
            City("beijing", "Beijing", "Asia/Shanghai"),
            City("tokyo", "Tokyo", "Asia/Tokyo"),
            City("seoul", "Seoul", "Asia/Seoul"),
            City("bangkok", "Bangkok", "Asia/Bangkok"),
            City("jakarta", "Jakarta", "Asia/Jakarta"),
            City("manila", "Manila", "Asia/Manila"),
            City("kuala-lumpur", "Kuala Lumpur", "Asia/Kuala_Lumpur"),
            City("sydney", "Sydney", "Australia/Sydney"),
            City("melbourne", "Melbourne", "Australia/Melbourne"),
            City("perth", "Perth", "Australia/Perth"),
            City("auckland", "Auckland", "Pacific/Auckland"),
            City("honolulu", "Honolulu", "Pacific/Honolulu"),
        )

        /** A good starter spread so the grid isn't empty on first launch. */
        val DEFAULTS: List<City> = ALL_CITIES.filter { city ->
            city.id in setOf(
                "home", "nyc", "london", "tokyo", "sydney",
                "dubai", "singapore", "saopaulo", "paris", "delhi",
            )
        }
    }
}

/**
 * Rough part of the day, used to drive the day/night visual slider in the UI
 * without needing sunrise/sunset data (which would require a location API).
 */
enum class DayPhase { DEEP_NIGHT, DAWN, MORNING, AFTERNOON, DUSK, NIGHT }

fun LocalDateTime.dayPhase(): DayPhase = when (hour) {
    in 0..4 -> DayPhase.DEEP_NIGHT
    in 5..7 -> DayPhase.DAWN
    in 8..11 -> DayPhase.MORNING
    in 12..16 -> DayPhase.AFTERNOON
    in 17..19 -> DayPhase.DUSK
    else -> DayPhase.NIGHT
}
