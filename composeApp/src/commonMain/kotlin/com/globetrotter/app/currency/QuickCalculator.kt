package com.globetrotter.app.currency

import com.globetrotter.app.model.MoneyMath

/**
 * Pure math for the smart quick calculator. All rates are expressed relative to a single
 * reference currency (e.g. "how many units of X equal 1 USD"), which is exactly the shape
 * of one ticker snapshot — so any pair of currencies can be cross-converted through it
 * without an extra network call. Fully unit-testable, no platform APIs.
 */
object QuickCalculator {

    /**
     * Cross-rate `from → to` derived from reference rates. Returns 1.0 for identity and
     * null when either currency has no known rate.
     */
    fun crossRate(rates: Map<String, Double>, from: String, to: String): Double? {
        if (from == to) return 1.0
        val toRate = rates[to] ?: return null
        val fromRate = rates[from] ?: return null
        return toRate / fromRate
    }

    /**
     * Converts [amount] (in [from]) into every [targets] currency. Currencies without a
     * reference rate map to null so callers can render "rate unavailable" instead of 0.
     */
    fun convertAcross(
        rates: Map<String, Double>,
        from: String,
        amount: Double,
        targets: List<String>,
    ): Map<String, Double?> =
        targets.associateWith { to ->
            crossRate(rates, from, to)?.let { MoneyMath.roundToCents(amount * it) }
        }
}