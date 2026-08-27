package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/** Verifies the shared "everyone free?" overlap math with fixed instants. */
class MeetingPlannerTest {

    private val nyc = City("nyc", "New York", "America/New_York")
    private val london = City("lon", "London", "Europe/London")

    private fun defaultHours() = mapOf(
        "nyc" to WorkingHours(startHour = 9, endHour = 17),
        "lon" to WorkingHours(startHour = 9, endHour = 17),
    )

    @Test
    fun londonAndNycOverlapForThreeHours() {
        // Summer: NY = UTC-4 (13:00Z–21:00Z local 9–5), London = UTC+1 (08:00Z–16:00Z).
        // Common 9–5 window = 13:00Z–16:00Z → 3 hours.
        val from = Instant.parse("2024-06-15T12:00:00Z")

        val windows = MeetingPlanner.computeOverlaps(
            cities = listOf(nyc, london),
            hoursByCity = defaultHours(),
            forecastDays = 1,
            requiredCount = 2,
            from = from,
        )

        assertEquals(1, windows.size)
        val w = windows.single()
        assertEquals("2024-06-15T13:00:00Z", w.start.toString())
        assertEquals("2024-06-15T16:00:00Z", w.end.toString())
        assertEquals(3.0, w.duration.inWholeHours.toDouble())
    }

    @Test
    fun emptyCitiesReturnsNoWindows() {
        val windows = MeetingPlanner.computeOverlaps(
            cities = emptyList(),
            hoursByCity = emptyMap(),
            forecastDays = 3,
            requiredCount = 2,
            from = Instant.parse("2024-06-15T12:00:00Z"),
        )
        assertTrue(windows.isEmpty())
    }

    @Test
    fun requiredCountGreaterThanCitiesReturnsEmpty() {
        val windows = MeetingPlanner.computeOverlaps(
            cities = listOf(nyc),
            hoursByCity = mapOf("nyc" to WorkingHours(startHour = 9, endHour = 17)),
            forecastDays = 3,
            requiredCount = 2, // asking for 2 but only 1 city
            from = Instant.parse("2024-06-15T12:00:00Z"),
        )
        assertTrue(windows.isEmpty())
    }

    @Test
    fun midnightCrossingWindowSpansNextDay() {
        // 22:00–02:00 (overnight) in New York (UTC-4) → 02:00Z–06:00Z next day.
        val from = Instant.parse("2024-06-15T12:00:00Z")
        val overnight = mapOf("nyc" to WorkingHours(startHour = 22, endHour = 2))

        val windows = MeetingPlanner.computeOverlaps(
            cities = listOf(nyc),
            hoursByCity = overnight,
            forecastDays = 1,
            requiredCount = 1,
            from = from,
        )

        assertEquals(1, windows.size)
        // 22:00 EDT 06-15 = 02:00Z 06-16
        assertEquals("2024-06-16T02:00:00Z", windows.single().start.toString())
        // 02:00 EDT 06-16 = 06:00Z 06-16
        assertEquals("2024-06-16T06:00:00Z", windows.single().end.toString())
        assertEquals(4.0, windows.single().duration.inWholeHours.toDouble())
    }

    @Test
    fun windowCarriesExpectedCities() {
        val from = Instant.parse("2024-06-15T12:00:00Z")
        val windows = MeetingPlanner.computeOverlaps(
            cities = listOf(nyc, london),
            hoursByCity = defaultHours(),
            forecastDays = 1,
            requiredCount = 2,
            from = from,
        )
        val ids = windows.single().cities.map { it.id }.toSet()
        assertEquals(setOf("nyc", "lon"), ids)
    }

    @Test
    fun durationsAreAlwaysPositive() {
        val from = Instant.parse("2024-06-15T12:00:00Z")
        val windows = MeetingPlanner.computeOverlaps(
            cities = listOf(nyc, london),
            hoursByCity = defaultHours(),
            forecastDays = 7,
            requiredCount = 1,
            from = from,
        )
        assertTrue(windows.isNotEmpty())
        windows.forEach { assertTrue(it.end > it.start) }
    }
}