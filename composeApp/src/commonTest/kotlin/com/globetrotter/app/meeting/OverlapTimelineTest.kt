package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Verifies the 24-hour per-city working-overlay logic. */
class OverlapTimelineTest {

    private val nyc = City("nyc", "New York", "America/New_York")
    private val london = City("lon", "London", "Europe/London")

    @Test
    fun isHourWorkingInsideWindow() {
        val hours = WorkingHours(startHour = 9, endHour = 17)
        assertTrue(OverlapTimeline.isHourWorking(9, hours))
        assertTrue(OverlapTimeline.isHourWorking(12, hours))
        assertFalse(OverlapTimeline.isHourWorking(17, hours)) // exclusive end
        assertFalse(OverlapTimeline.isHourWorking(8, hours))
    }

    @Test
    fun overnightWindowMatchesLateAndEarlyHours() {
        val overnight = WorkingHours(startHour = 22, endHour = 2)
        assertFalse(OverlapTimeline.isHourWorking(12, overnight))
        assertTrue(OverlapTimeline.isHourWorking(22, overnight))
        assertTrue(OverlapTimeline.isHourWorking(1, overnight))
        assertFalse(OverlapTimeline.isHourWorking(3, overnight))
    }

    @Test
    fun coverageProducesRowsAndAllOverlap() {
        // Summer: NY = UTC-4, London = UTC+1.
        val (rows, all) = OverlapTimeline.coverage(
            cities = listOf(nyc, london),
            hoursByCity = mapOf(
                "nyc" to WorkingHours(startHour = 9, endHour = 17),
                "lon" to WorkingHours(startHour = 9, endHour = 17),
            ),
            from = Instant.parse("2024-06-15T12:00:00Z"),
        )

        assertEquals(2, rows.size)
        assertEquals(24, rows[0].working.size)
        assertEquals(24, all.size)

        // NY 9-17 EDT = 13:00Z-21:00Z
        assertTrue(rows[0].working[13])
        assertFalse(rows[0].working[4])
        // London 9-17 BST = 08:00Z-16:00Z
        assertTrue(rows[1].working[8])
        assertFalse(rows[1].working[20])

        // All-overlap only where both working: 13-16Z
        assertTrue(all[13])
        assertTrue(all[15])
        assertFalse(all[12])
        assertFalse(all[16])
    }

    @Test
    fun emptyCitiesGivesAllFalseOverlap() {
        val (rows, all) = OverlapTimeline.coverage(emptyList(), emptyMap(), Instant.parse("2024-06-15T12:00:00Z"))
        assertTrue(rows.isEmpty())
        all.forEach { assertFalse(it) }
    }
}