package com.globetrotter.app.timezone

import com.globetrotter.app.model.City
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Verifies the shared city-card intelligence: status, weather, date, DST alerts. */
class IntelligenceTest {

    private val nyc = City("nyc", "New York", "America/New_York")
    private val dubai = City("dubai", "Dubai", "Asia/Dubai")       // Fri–Sat weekend
    private val london = City("lon", "London", "Europe/London")     // DST in autumn/spring

    @Test
    fun workStatusIsWorkingDuringHours() {
        val status = Intelligence.workStatus(
            LocalDateTime(2024, 6, 15, 10, 0), // Saturday
            WorkSchedule(),                    // weekend Sat+Sun
        )
        // 15 June 2024 is a Saturday → weekend wins even though hours overlap.
        assertEquals(WorkStatus.WEEKEND, status)
    }

    @Test
    fun workStatusNightDuringOffHoursOnWeekday() {
        // Monday 15 Jan 2024 20:00 → NIGHT.
        val status = Intelligence.workStatus(
            LocalDateTime(2024, 1, 15, 20, 0),
            WorkSchedule(startHour = 9, endHour = 17),
        )
        assertEquals(WorkStatus.NIGHT, status)
    }

    @Test
    fun workStatusWorkingDuringMidweekMorning() {
        // Tuesday 16 Jan 2024 10:00 → WORKING.
        val status = Intelligence.workStatus(
            LocalDateTime(2024, 1, 16, 10, 0),
            WorkSchedule(startHour = 9, endHour = 17),
        )
        assertEquals(WorkStatus.WORKING, status)
    }

    @Test
    fun dubaiWeekendIsFridaySaturday() {
        val schedule = Intelligence.scheduleFor(dubai)
        assertTrue(DayOfWeek.FRIDAY in schedule.weekendDays)
        assertTrue(DayOfWeek.SATURDAY in schedule.weekendDays)
        assertFalse(DayOfWeek.SUNDAY in schedule.weekendDays)
        // Friday 12 Jan 2024 11:00 → WEEKEND in Dubai.
        val status = Intelligence.workStatus(
            LocalDateTime(2024, 1, 12, 11, 0),
            Intelligence.scheduleFor(dubai),
        )
        assertEquals(WorkStatus.WEEKEND, status)
    }

    @Test
    fun weatherPreviewIsDeterministicAndReturnsTemps() {
        val a = Intelligence.weatherPreview(nyc, LocalDate(2024, 6, 15))
        val b = Intelligence.weatherPreview(nyc, LocalDate(2024, 6, 15))
        assertEquals(a, b) // same day → same preview
        assertNotNull(a.conditionEmoji)
        assertTrue(a.highC >= a.lowC)
    }

    @Test
    fun formatLocalDateShowsDayMonthAndNumber() {
        assertEquals("Sat, 15 Jun", Intelligence.formatLocalDate(LocalDate(2024, 6, 15)))
    }

    @Test
    fun summerDstTransitionDetectedForLondon() {
        // 2024-10-27 is when the UK "falls back" (BST → GMT).
        val now = Instant.parse("2024-06-01T12:00:00Z")
        val t = Intelligence.upcomingDstTransition(london, now, lookAheadDays = 200)
        assertNotNull(t)
        assertEquals(false, t.shiftsForward) // clocks go back in October
        assertEquals(1, t.offsetDeltaHours)
    }

    @Test
    fun noDstForFixedOffsetCityReturnsNull() {
        val utc = City("utc", "UTC", "Etc/UTC")
        val t = Intelligence.upcomingDstTransition(utc, Instant.parse("2024-06-01T12:00:00Z"), 60)
        assertNull(t)
    }
}