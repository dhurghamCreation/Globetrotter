package com.globetrotter.app.model

import kotlin.math.round

/**
 * Pure, side-effect-free money math shared by every money operation in the app
 * (currency conversion, expense normalization and splitting). Keeping it in a
 * plain object — with no UI, network, or database — makes it trivially unit-testable
 * from the shared [commonTest](src) suite.
 */
object MoneyMath {
    /** amount × rate — the one place unit conversion happens. */
    fun convert(amount: Double, rate: Double): Double = amount * rate

    /** Rounds to 2 decimal places (half-up), the standard "cents" rounding. */
    fun roundToCents(value: Double): Double = round(value * 100) / 100
}