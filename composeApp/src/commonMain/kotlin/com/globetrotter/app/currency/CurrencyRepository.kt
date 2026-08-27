package com.globetrotter.app.currency

import com.globetrotter.app.db.GlobetrotterDatabase
import com.globetrotter.app.model.CurrencyHistoryPoint
import com.globetrotter.app.model.ExchangeRate
import com.globetrotter.app.model.MoneyMath
import com.globetrotter.app.model.RateFreshness
import com.globetrotter.app.model.RateHistoryResult
import com.globetrotter.app.model.RateResult
import io.github.aakira.napier.Napier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/**
 * The core "offline fallback" contract for the whole app:
 * 1. Try the network for a fresh rate.
 * 2. On success, cache it and return LIVE.
 * 3. On any failure (no network, timeout, server error), fall back to the last
 *    cached value and return CACHED — the UI can then say "showing rates from 2h ago".
 * 4. Only if nothing was ever cached do we report UNAVAILABLE.
 */
class CurrencyRepository(
    private val api: CurrencyApi,
    private val db: GlobetrotterDatabase,
) : ExchangeRateSource {

    override suspend fun getRate(base: String, target: String): RateResult = withContext(Dispatchers.Default) {
        if (base == target) {
            return@withContext RateResult(
                rate = ExchangeRate(base, target, 1.0, Clock.System.now().toEpochMilliseconds()),
                freshness = RateFreshness.LIVE,
            )
        }

        try {
            val response = api.fetchRates(base)
            val liveRate = response.rates[target]
                ?: error("Currency '$target' missing from API response for base '$base'")

            val now = Clock.System.now().toEpochMilliseconds()
            db.globetrotterQueries.upsertRate(base, target, liveRate, now)

            RateResult(
                rate = ExchangeRate(base, target, liveRate, now),
                freshness = RateFreshness.LIVE,
            )
        } catch (t: Throwable) {
            Napier.w("Live rate fetch failed, falling back to cache", t)
            readCachedRate(base, target)
        }
    }

    /**
     * Fetches one snapshot for the whole base and returns a quote for each requested
     * [targets] currency in a single round-trip. Every quote is cached to SQLDelight; if
     * the network is down each target degrades independently to its last cached value.
     * Powers the "live tickers" feed.
     */
    suspend fun getTickerRates(base: String, targets: List<String>): List<RateResult> = withContext(Dispatchers.Default) {
        var fetched: Map<String, Double> = emptyMap()
        val now = Clock.System.now().toEpochMilliseconds()

        try {
            val response = api.fetchRates(base)
            fetched = response.rates
            fetched.forEach { (target, rate) -> db.globetrotterQueries.upsertRate(base, target, rate, now) }
        } catch (t: Throwable) {
            Napier.w("Ticker snapshot failed; falling back to cached rates per currency", t)
        }

        targets.map { target ->
            when {
                target == base -> RateResult(ExchangeRate(base, target, 1.0, now), RateFreshness.LIVE)
                fetched[target] != null -> RateResult(ExchangeRate(base, target, fetched.getValue(target), now), RateFreshness.LIVE)
                else -> readCachedRate(base, target)
            }
        }
    }

    /**
     * Loads an up-to-30-day daily series for `base → target`. Live results replace the
     * cached series (so the chart still works offline with honest freshness); if the network
     * is down it returns the last cached series with CACHED freshness.
     */
    suspend fun getHistory(base: String, target: String, days: Int): RateHistoryResult = withContext(Dispatchers.Default) {
        val end = Clock.System.now().toLocalDateTime(TimeZone.UTC).date
        val start = end.minus(days - 1, DateTimeUnit.DAY)

        try {
            val response = api.fetchHistory(base, start.toString(), end.toString())
            val now = Clock.System.now().toEpochMilliseconds()
            val points = response.rates
                .mapNotNull { (isoDate, targetRates) ->
                    val rate = targetRates[target] ?: return@mapNotNull null
                    runCatching { CurrencyHistoryPoint(kotlinx.datetime.LocalDate.parse(isoDate), rate) }.getOrNull()
                }
                .sortedBy { it.date }
            if (points.isEmpty()) {
                error("Frankfurter returned no $target points for base '$base' ($start..$end)")
            }

            // Replace the cached series so offline users see the same recent window.
            db.globetrotterQueries.deleteHistory(base, target)
            points.forEach { db.globetrotterQueries.insertHistory(base, target, it.dayEpochMillis, it.rate, now) }

            RateHistoryResult(points, now, RateFreshness.LIVE)
        } catch (t: Throwable) {
            Napier.w("History fetch failed, falling back to cached series", t)
            readCachedHistory(base, target)
        }
    }

    private fun readCachedHistory(base: String, target: String): RateHistoryResult {
        val rows = db.globetrotterQueries.selectHistory(base, target).executeAsList()
        if (rows.isEmpty()) {
            return RateHistoryResult(emptyList(), null, RateFreshness.UNAVAILABLE)
        }
        val points = rows.map { CurrencyHistoryPoint.fromDayEpochMillis(it.dayEpochMillis, it.rate) }
        val latestUpdated = rows.maxOfOrNull { it.fetchedAtEpochMillis }
        return RateHistoryResult(points, latestUpdated, RateFreshness.CACHED)
    }

    private fun readCachedRate(base: String, target: String): RateResult {
        val cached = db.globetrotterQueries.selectRate(base, target).executeAsOneOrNull()
        return if (cached != null) {
            RateResult(
                rate = ExchangeRate(cached.baseCurrency, cached.targetCurrency, cached.rate, cached.fetchedAtEpochMillis),
                freshness = RateFreshness.CACHED,
            )
        } else {
            RateResult(rate = null, freshness = RateFreshness.UNAVAILABLE)
        }
    }

    fun convert(amount: Double, rate: ExchangeRate): Double = MoneyMath.convert(amount, rate.rate)
}
