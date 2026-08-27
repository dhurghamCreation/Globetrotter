package com.globetrotter.app.currency

import com.globetrotter.app.model.ExchangeRateApiResponse
import com.globetrotter.app.model.ExchangeRateHistoryApiResponse
import io.github.aakira.napier.Napier
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Thin wrapper around public, no-API-key exchange rate endpoints.
 *
 * The previous default (`api.exchangerate.host`) now rejects every request that has
 * no `access_key` parameter (HTTP-200 body `{"success": false, "error": {"code": 101}}`),
 * which is why the converter always fell back to "No rate available offline".
 *
 * This implementation instead tries two independent, key-free providers in order —
 * [open.er-api.com] then [api.frankfurter.app] (ECB rates via the Frankfurter project) —
 * so a single provider outage or a missing currency can't take the converter down.
 */
class CurrencyApi(
    private val httpClient: HttpClient,
) {
    /** name is only used for logging; url must return a JSON body with a `rates` map. */
    private data class Provider(val name: String, val url: (base: String) -> String)

    private val providers: List<Provider> = listOf(
        Provider("open.er-api.com") { base -> "https://open.er-api.com/v6/latest/$base" },
        Provider("api.frankfurter.app") { base -> "https://api.frankfurter.app/latest?from=$base" },
    )

    suspend fun fetchRates(base: String): ExchangeRateApiResponse {
        var lastError: Throwable? = null

        for (provider in providers) {
            try {
                val response: ExchangeRateApiResponse = httpClient.get(provider.url(base)).body()
                if (response.rates.isEmpty()) {
                    error("${provider.name} returned no rates for base '$base'")
                }
                Napier.d("Got rates for $base from ${provider.name}")
                return response
            } catch (t: Throwable) {
                lastError = t
                Napier.w("Rate provider ${provider.name} failed for base '$base'; trying next", t)
            }
        }

        throw lastError ?: IllegalStateException("No exchange-rate provider configured")
    }

    /**
     * Fetches a daily time series of `base → every other currency` between [start] and [end]
     * (ISO `yyyy-MM-dd` strings) from the key-free Frankfurter (ECB) endpoint. Frankfurter is
     * used here rather than open.er-api.com because its time-series endpoint needs no API key.
     */
    suspend fun fetchHistory(base: String, start: String, end: String): ExchangeRateHistoryApiResponse {
        val url = "https://api.frankfurter.app/$start..$end?from=$base"
        val response: ExchangeRateHistoryApiResponse = httpClient.get(url).body()
        if (response.rates.isEmpty()) {
            error("Frankfurter returned no historical rates for base '$base' ($start..$end)")
        }
        Napier.d("Got ${response.rates.size} historical points for $base from $start..$end")
        return response
    }
}

/** Creates the platform Ktor engine (Android/Desktop use OkHttp, Wasm uses the JS engine — see expect/actual). */
expect fun createHttpClient(): HttpClient

/** Shared Ktor configuration applied on top of whatever engine each platform provides. */
fun HttpClientConfig<*>.applyGlobetrotterDefaults() {
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 8_000
    }
    install(Logging) {
        level = LogLevel.INFO
    }
}
