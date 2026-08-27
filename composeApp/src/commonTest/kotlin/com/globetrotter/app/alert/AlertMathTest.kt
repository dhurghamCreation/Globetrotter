package com.globetrotter.app.alert

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure tests for the shared alert trigger math (DST-aware next-fire computation). */
class AlertMathTest {

    @Test
    fun nextTriggerReturnsTodayWhenTargetNotYetPassed() {
        // 2024-06-15 10:00 UTC in UTC zone -> target 17:00 is later today.
        val from = Instant.parse("2024-06-15T10:00:00Z")
        val next = AlertMath.nextTrigger(TimeZone.UTC, 17, from)
        val dt = next.toLocalDateTime(TimeZone.UTC)
        assertEquals(2024, dt.year)
        assertEquals(6, dt.monthNumber)
        assertEquals(15, dt.dayOfMonth)
        assertEquals(17, dt.hour)
    }

    @Test
    fun nextTriggerRollsToTomorrowWhenTargetAlreadyPassed() {
        val from = Instant.parse("2024-06-15T20:00:00Z")
        val next = AlertMath.nextTrigger(TimeZone.UTC, 17, from)
        val dt = next.toLocalDateTime(TimeZone.UTC)
        assertEquals(2024, dt.year)
        assertEquals(6, dt.monthNumber)
        assertEquals(16, dt.dayOfMonth)
        assertEquals(17, dt.hour)
    }

    @Test
    fun nextTriggerIsStrictlyInTheFuture() {
        val from = Instant.parse("2024-06-15T17:00:00Z")
        val next = AlertMath.nextTrigger(TimeZone.UTC, 17, from)
        // Exactly on the hour counts as passed -> must roll forward, never equal `from`.
        assertEquals(true, next > from)
    }

    @Test
    fun nextTriggerIsResolvedToLocalTimeOfCityZone() {
        // NYC is UTC-4 in June. 5 PM (17:00) local in NYC = 21:00 UTC.
        val nyc = TimeZone.of("America/New_York")
        val from = Instant.parse("2024-06-15T00:00:00Z")
        val next = AlertMath.nextTrigger(nyc, 17, from)
        val dt = next.toLocalDateTime(nyc)
        assertEquals(17, dt.hour)
        assertEquals(0, dt.minute)
        // The instant itself is 21:00 UTC.
        assertEquals(21, next.toLocalDateTime(TimeZone.UTC).hour)
    }

    @Test
    fun nextTriggerHandlesMidnightHour() {
        val from = Instant.parse("2024-06-15T00:00:00Z")
        // Target 0:00 tomorrow (today's 00:00 already passed at `from` precisely).
        val next = AlertMath.nextTrigger(TimeZone.UTC, 0, from)
        val dt = next.toLocalDateTime(TimeZone.UTC)
        assertEquals(16, dt.dayOfMonth) // rolled to next day
        assertEquals(0, dt.hour)
    }
}