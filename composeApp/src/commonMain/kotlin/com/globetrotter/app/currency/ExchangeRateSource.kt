package com.globetrotter.app.currency

import com.globetrotter.app.model.RateResult

/**
 * The single seam the expense splitter depends on for cross-currency rates.
 *
 * Declared as an interface so the pure expense math ([ExpenseSplitter]) can be
 * unit-tested with a tiny fake provider instead of a real network + SQLDelight
 * database. [CurrencyRepository] is the production implementation.
 */
fun interface ExchangeRateSource {
    suspend fun getRate(base: String, target: String): RateResult
}