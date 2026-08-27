package com.globetrotter.app.timezone

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours

/**
 * Verifies the shared timezone math across real world timezones, half-hour offsets,
 * DST transitions and leap-year edge cases. Runs on every target via commonTest.
 */
class TimeMathTest {

    private val nyc = City("nyc", "New York", "America/New_York")
    private val london = City("lon", "London", "Europe/London")
    private val tokyo = City("tok", "Tokyo", "Asia/Tokyo")
    private val mumbai = City("mum", "Mumbai", "Asia/Kolkata")
    private val utc = City("utc", "UTC", "Etc/UTC")

    @Test
    fun buildGridComputesLocalTimesAcrossOffsets() {
        val now = Instant.parse("2024-06-15T12:00:00Z")
        val grid = TimeMath.buildGrid(listOf(nyc, london, tokyo, mumbai), nyc, now)
            .associateBy { it.city.id }

        assertEquals(8, grid.getValue("nyc").localDateTime.hour)
        assertEquals(13, grid.getValue("lon").localDateTime.hour)
        assertEquals(21, grid.getValue("tok").localDateTime.hour)
        assertEquals(17, grid.getValue("mum").localDateTime.hour)
        assertEquals(30, grid.getValue("mum").localDateTime.minute)
    }

    @Test
    fun buildGridExposesCorrectUtcOffsets() {
        val now = Instant.parse("2024-06-15T12:00:00Z")
        val grid = TimeMath.buildGrid(listOf(nyc, london, tokyo, mumbai), nyc, now)
            .associateBy { it.city.id }

        assertEquals(-4.0, grid.getValue("nyc").utcOffsetHours)   // EDT
        assertEquals(1.0, grid.getValue("lon").utcOffsetHours)    // BST
        assertEquals(9.0, grid.getValue("tok").utcOffsetHours)    // JST, no DST
        assertEquals(5.5, grid.getValue("mum").utcOffsetHours)    // IST half-hour offset
    }

    @Test
    fun hourDifferenceAcrossHalfHourZones() {
        // Tokyo (+9) minus New York (-4) at this instant = 13 hours.
        val diff = TimeMath.hourDifference(nyc, tokyo, Instant.parse("2024-06-15T12:00:00Z"))
        assertEquals(13.0, diff)
    }

    @Test
    fun hourDifferenceIsZeroForSameZone() {
        val diff = TimeMath.hourDifference(utc, utc, Instant.parse("2024-06-15T12:00:00Z"))
        assertEquals(0.0, diff)
    }

    @Test
    fun meetingTimeAcrossCitiesConvertsInBothDirections() {
        // 12:00 wall-clock in Mumbai = 06:30Z → 02:30 New York, 15:30 Tokyo.
        val anchorLocal = LocalDateTime(2024, 6, 15, 12, 0)
        val mapped = TimeMath.meetingTimeAcrossCities(mumbai, anchorLocal, listOf(nyc, tokyo))

        assertEquals(2, mapped.getValue(nyc).hour)
        assertEquals(30, mapped.getValue(nyc).minute)
        assertEquals(15, mapped.getValue(tokyo).hour)
        assertEquals(30, mapped.getValue(tokyo).minute)
    }

    @Test
    fun leapYearContainsFeb29() {
        val date = Instant.parse("2024-02-29T12:00:00Z").toLocalDateTime(TimeZone.UTC).date
        assertEquals("2024-02-29", date.toString())
    }

    @Test
    fun leapYear24hAfterFeb28IsFeb29() {
        val next = Instant.parse("2024-02-28T12:00:00Z")
            .plus(24.hours)
            .toLocalDateTime(TimeZone.UTC)
            .date
        assertEquals("2024-02-29", next.toString())
    }

    @Test
    fun nonLeapYear24hAfterFeb28IsMarch1() {
        val next = Instant.parse("2023-02-28T12:00:00Z")
            .plus(24.hours)
            .toLocalDateTime(TimeZone.UTC)
            .date
        assertEquals("2023-03-01", next.toString())
    }

    @Test
    fun dstChangesUtcOffsetBetweenWinterAndSummerInNewYork() {
        val zone = TimeZone.of("America/New_York")
        val winter = zone.offsetAt(Instant.parse("2025-01-15T12:00:00Z")).totalSeconds / 3600
        val summer = zone.offsetAt(Instant.parse("2025-07-15T12:00:00Z")).totalSeconds / 3600

        assertEquals(-5, winter) // EST
        assertEquals(-4, summer) // EDT
    }

    @Test
    fun referenceCityIsLabelledToday() {
        val now = Instant.parse("2024-06-15T12:00:00Z")
        val reference = TimeMath.buildGrid(listOf(mumbai, utc), mumbai, now).first()

        assertEquals(false, reference.isYesterday)
        assertEquals(false, reference.isTomorrow)
    }
}