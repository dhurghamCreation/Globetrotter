package com.globetrotter.app.currency

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Tests the pure cross-rate math behind the smart quick calculator: reference-relative
 * rates (one snapshot) must be enough to convert between any pair of currencies.
 */
class QuickCalculatorTest {

    // Rates per 1 reference unit (e.g. USD): 1 USD = 0.92 EUR, 1 USD = 150 JPY.
    private val rates = mapOf("USD" to 1.0, "EUR" to 0.92, "JPY" to 150.0)

    @Test
    fun crossRateIdentityIsOne() {
        assertEquals(1.0, QuickCalculator.crossRate(rates, "USD", "USD")!!, 1e-9)
        assertEquals(1.0, QuickCalculator.crossRate(rates, "EUR", "EUR")!!, 1e-9)
    }

    @Test
    fun crossRateBetweenTwoPinsThroughReference() {
        // EUR -> JPY = 150 / 0.92 ≈ 163.04
        assertEquals(163.04347826086956, QuickCalculator.crossRate(rates, "EUR", "JPY")!!, 1e-6)
        // JPY -> EUR = 0.92 / 150 ≈ 0.00613
        assertEquals(0.006133333333333333, QuickCalculator.crossRate(rates, "JPY", "EUR")!!, 1e-6)
    }

    @Test
    fun crossRateMissingRateYieldsNull() {
        assertNull(QuickCalculator.crossRate(rates, "USD", "GBP"))
        assertNull(QuickCalculator.crossRate(rates, "GBP", "USD"))
    }

    @Test
    fun convertAcrossConvertsIntoEveryPinnedCurrency() {
        val out = QuickCalculator.convertAcross(rates, "USD", 100.0, listOf("USD", "EUR", "JPY", "GBP"))
        assertEquals(100.0, out["USD"]!!, 1e-6)
        assertEquals(92.0, out["EUR"]!!, 1e-6)
        assertEquals(15000.0, out["JPY"]!!, 1e-6)
        assertNull(out["GBP"])
    }

    @Test
    fun convertAcrossFromAPinnedCurrency() {
        // 50 EUR -> USD (50 / 0.92 ≈ 54.35) -> JPY (54.35 * 150 ≈ 8152.17)
        val out = QuickCalculator.convertAcross(rates, "EUR", 50.0, listOf("USD", "JPY"))
        assertEquals(54.35, out["USD"]!!, 0.01)
        assertEquals(8152.17, out["JPY"]!!, 0.01)
    }
}