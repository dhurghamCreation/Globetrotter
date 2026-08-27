package com.globetrotter.app.timezone

import com.globetrotter.app.model.City
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.cos

/** The day/night/weekend state shown on each city card. */
enum class WorkStatus {
    WORKING,
    NIGHT,
    WEEKEND,
}

/** Weather shown on a city card (typical local conditions — clearly labelled). */
data class WeatherPreview(
    val conditionEmoji: String,
    val conditionLabel: String,
    val temperatureC: Double,
    val highC: Int,
    val lowC: Int,
)

/** An upcoming Daylight Saving Time change for a city. */
data class DstTransition(
    val city: City,
    val transitionAt: Instant,
    val shiftsForward: Boolean, // true = clocks "spring forward", false = "fall back"
    val offsetDeltaHours: Int,
    val inDays: Long,
)

/** Local working hours + weekend days for a city (weekends differ by region). */
data class WorkSchedule(
    val startHour: Int = 9,
    val endHour: Int = 17,
    val weekendDays: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
) {
    val startMinutes: Int get() = startHour * 60
    val endMinutes: Int get() = endHour * 60
}

/**
 * Pure "local intelligence" logic: each city card's working status, a typical-conditions
 * weather preview, date formatting hints and upcoming-DST detection. No UI/platform APIs,
 * so everything here is unit-testable and identical on every target.
 */
object Intelligence {

    /** Classifies the current local moment as working, night (off-hours) or weekend. */
    fun workStatus(local: LocalDateTime, schedule: WorkSchedule): WorkStatus {
        val day = local.dayOfWeek
        if (day in schedule.weekendDays) return WorkStatus.WEEKEND
        val minutes = local.hour * 60 + local.minute
        val working = minutes >= schedule.startMinutes && minutes < schedule.endMinutes
        return if (working) WorkStatus.WORKING else WorkStatus.NIGHT
    }

    /** The working schedule for a city, honouring regional weekend differences. */
    fun scheduleFor(city: City): WorkSchedule =
        WorkSchedule(
            startHour = 9,
            endHour = 17,
            weekendDays = weekendFor(city.id),
        )

    private fun weekendFor(cityId: String): Set<DayOfWeek> {
        // Regions where the weekend is Friday–Saturday rather than Sat–Sun.
        val friSatIds = setOf("dubai", "riyadh", "jerusalem", "cairo")
        return if (cityId in friSatIds) {
            setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY)
        } else {
            setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        }
    }

    /** Human-readable local date, e.g. "Sat, 24 Jun". */
    fun formatLocalDate(date: LocalDate): String {
        val day = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "Mon"; DayOfWeek.TUESDAY -> "Tue"
            DayOfWeek.WEDNESDAY -> "Wed"; DayOfWeek.THURSDAY -> "Thu"
            DayOfWeek.FRIDAY -> "Fri"; DayOfWeek.SATURDAY -> "Sat"
            DayOfWeek.SUNDAY -> "Sun"
        }
        val month = when (date.month) {
            kotlinx.datetime.Month.JANUARY -> "Jan"; kotlinx.datetime.Month.FEBRUARY -> "Feb"
            kotlinx.datetime.Month.MARCH -> "Mar"; kotlinx.datetime.Month.APRIL -> "Apr"
            kotlinx.datetime.Month.MAY -> "May"; kotlinx.datetime.Month.JUNE -> "Jun"
            kotlinx.datetime.Month.JULY -> "Jul"; kotlinx.datetime.Month.AUGUST -> "Aug"
            kotlinx.datetime.Month.SEPTEMBER -> "Sep"; kotlinx.datetime.Month.OCTOBER -> "Oct"
            kotlinx.datetime.Month.NOVEMBER -> "Nov"; kotlinx.datetime.Month.DECEMBER -> "Dec"
        }
        return "$day, ${date.dayOfMonth} $month"
    }

    /** A deterministic, "typical" weather preview for a city given its local date. */
    fun weatherPreview(city: City, localDate: LocalDate): WeatherPreview {
        val fn = climateFor(city.id)
        val dayOfYear = localDate.dayOfYear
        val centre = if (fn.northern) 208 else 18
        val seasonal = fn.annualRangeC * cos(2 * PI * (dayOfYear - centre) / 365.0)
        val base = fn.baseTempC + seasonal

        val seed = (city.id.hashCode() * 31 + dayOfYear / 3) and 0x7fffffff
        val cond = when (seed % 5) {
            0 -> Triple("☀️", "Sunny", base)
            1 -> Triple("🌤️", "Mostly sunny", base - 1)
            2 -> Triple("⛅", "Partly cloudy", base)
            3 -> Triple("☁️", "Overcast", base - 2)
            else -> Triple("🌧️", "Chance of rain", base - 1)
        }

        return WeatherPreview(
            conditionEmoji = cond.first,
            conditionLabel = cond.second,
            temperatureC = cond.third,
            highC = (base + 4).toInt(),
            lowC = (base - 5).toInt(),
        )
    }

    /**
     * Finds the next DST transition within [lookAheadDays] by scanning each upcoming
     * day's UTC-noon offset for a change, then binary-searching that exact instant.
     * Returns null for fixed-offset zones with no DST.
     */
    fun upcomingDstTransition(
        city: City,
        now: Instant,
        lookAheadDays: Int = 14,
    ): DstTransition? {
        val zone = runCatching { city.timeZone }.getOrNull() ?: return null
        val today = now.toLocalDateTime(zone).date

        var prevOffset = zone.offsetAt(now).totalSeconds

        for (d in 1..lookAheadDays) {
            val date = today.plus(d, kotlinx.datetime.DateTimeUnit.DAY)
            val noonLocal = LocalDateTime(date.year, date.month, date.dayOfMonth, 12, 0)
            val noonUtc = runCatching { noonLocal.toInstant(zone) }.getOrNull() ?: continue
            val offset = zone.offsetAt(noonUtc).totalSeconds

            if (offset != prevOffset) {
                val delta = (offset - prevOffset) / 3600
                val transitionUtc = findTransitionInstant(date, zone, prevOffset)
                return DstTransition(
                    city = city,
                    transitionAt = transitionUtc,
                    shiftsForward = delta > 0,
                    offsetDeltaHours = abs(delta),
                    inDays = d.toLong(),
                )
            }
            prevOffset = offset
        }
        return null
    }

    /** Binary-search the exact instant (within the day) when the offset leaves [before]. */
    private fun findTransitionInstant(date: LocalDate, zone: TimeZone, before: Int): Instant {
        val dayStart = LocalDateTime(date.year, date.month, date.dayOfMonth, 0, 0).toInstant(zone)
        var lo = dayStart
        var hi = dayStart + 1.days
        repeat(60) {
            val mid = lo + (hi - lo) / 2
            if (zone.offsetAt(mid).totalSeconds == before) lo = mid else hi = mid
        }
        return hi
    }

    private class Climate(val baseTempC: Double, val annualRangeC: Double, val northern: Boolean)

    private fun climateFor(cityId: String): Climate = when (cityId) {
        "nyc", "los-angeles", "chicago", "denver", "toronto", "vancouver",
        "london", "paris", "berlin", "amsterdam", "dublin", "madrid", "rome",
        "moscow", "warsaw", "stockholm", "oslo", "copenhagen", "istanbul" ->
            Climate(13.0, 11.0, true)
        "tokyo", "seoul", "beijing", "shanghai", "hong-kong", "singapore", "mumbai",
        "bangkok", "kuala-lumpur", "dhaka", "karachi", "delhi" ->
            Climate(26.0, 7.0, true)
        "sydney", "melbourne", "perth", "auckland", "manila", "jakarta", "johannesburg", "nairobi" ->
            Climate(23.0, 7.0, false)
        "dubai", "riyadh", "jerusalem", "cairo", "lagos" ->
            Climate(28.0, 8.0, true)
        else -> Climate(20.0, 10.0, true)
    }
}