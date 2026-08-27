package com.globetrotter.app.model

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One daily exchange-rate observation for the 30-day trend chart: 1 unit of the
 * base currency was worth [rate] of the target currency on [date]. Plain Kotlin so it
 * can be built from the network, the SQLDelight cache, or a test — all three converge here.
 */
data class CurrencyHistoryPoint(
    val date: LocalDate,
    val rate: Double,
) {
    /** Midnight-UTC epoch millis for the day — the DB row key and the chart's x-axis. */
    val dayEpochMillis: Long get() = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    companion object {
        /** Rebuild from a DB row (day-bucket epoch millis stored at midnight UTC). */
        fun fromDayEpochMillis(epochMillis: Long, rate: Double): CurrencyHistoryPoint {
            val day = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.UTC).date
            return CurrencyHistoryPoint(day, rate)
        }
    }
}

/**
 * Raw shape returned by the key-free Frankfurter (ECB) time-series endpoint:
 * `https://api.frankfurter.app/{start}..{end}?from=EUR` yields `rates` keyed by ISO date,
 * each value being `{ TARGET: number }`.
 */
@Serializable
data class ExchangeRateHistoryApiResponse(
    val base: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    val rates: Map<String, Map<String, Double>> = emptyMap(),
)

/** The repository's answer for a history fetch: the series plus how fresh it is. */
data class RateHistoryResult(
    val points: List<CurrencyHistoryPoint>,
    val updatedAtEpochMillis: Long?,
    val freshness: RateFreshness,
)

/**
 * Pure trend math, shared and unit-testable with no platform dependencies:
 * simple percent change between the oldest and newest point in a 30-day window.
 */
object HistoryStats {
    /** (latest − earliest) / earliest × 100 — positive means the target appreciated against the base. */
    fun percentChange(points: List<CurrencyHistoryPoint>): Double {
        if (points.isEmpty()) return 0.0
        return ((points.last().rate - points.first().rate) / points.first().rate) * 100.0
    }
}