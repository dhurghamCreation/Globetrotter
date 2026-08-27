package com.globetrotter.app.model

import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure money-math tests: conversion and cents rounding, including edge cases. */
class MoneyMathTest {

    @Test
    fun convertMultipliesAmountByRate() {
        assertEquals(105.0, MoneyMath.convert(10.0, 10.5))
    }

    @Test
    fun convertWithFractionalRate() {
        assertEquals(7.5, MoneyMath.convert(3.0, 2.5))
    }

    @Test
    fun convertSmallCrossCurrency() {
        // 1 EUR -> 1.18 USD ; floating point needs a tolerance comparison.
        assertEquals(11.8, MoneyMath.convert(10.0, 1.18), 0.0001)
    }

    @Test
    fun roundToCentsKeepsExistingCents() {
        assertEquals(12.34, MoneyMath.roundToCents(12.34))
    }

    @Test
    fun roundToCentsRoundsUpToWhole() {
        assertEquals(10.0, MoneyMath.roundToCents(9.999))
    }

    @Test
    fun roundToCentsRoundsHundredths() {
        assertEquals(1234.57, MoneyMath.roundToCents(1234.567))
    }

    @Test
    fun roundToCentsZero() {
        assertEquals(0.0, MoneyMath.roundToCents(0.0))
    }

    @Test
    fun roundToCentsNegative() {
        assertEquals(-3.5, MoneyMath.roundToCents(-3.4999))
    }
}