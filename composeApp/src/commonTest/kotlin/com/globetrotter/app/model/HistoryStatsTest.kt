package com.globetrotter.app.model

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure trend-math tests: percent change over a 30-day window (shared, no platform deps). */
class HistoryStatsTest {

    private fun pt(day: Int, month: Int, rate: Double, year: Int = 2024) =
        CurrencyHistoryPoint(LocalDate(year, month, day), rate)

    @Test
    fun percentChangePositiveWhenRateRose() {
        val points = listOf(pt(1, 6, 1.00), pt(15, 6, 1.10), pt(30, 6, 1.20))
        assertEquals(20.0, HistoryStats.percentChange(points), 0.0001)
    }

    @Test
    fun percentChangeNegativeWhenRateFell() {
        val points = listOf(pt(1, 6, 1.20), pt(30, 6, 0.90))
        assertEquals(-25.0, HistoryStats.percentChange(points), 0.0001)
    }

    @Test
    fun percentChangeZeroForFlatSeries() {
        val points = listOf(pt(1, 6, 1.00), pt(30, 6, 1.00))
        assertEquals(0.0, HistoryStats.percentChange(points))
    }

    @Test
    fun percentChangeZeroForEmptySeries() {
        assertEquals(0.0, HistoryStats.percentChange(emptyList()))
    }

    @Test
    fun singlePointHasNoChange() {
        assertEquals(0.0, HistoryStats.percentChange(listOf(pt(5, 6, 1.0))))
    }
}