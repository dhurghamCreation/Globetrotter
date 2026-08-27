package com.globetrotter.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A single currency amount, e.g. 42.50 USD. */
data class Money(val amount: Double, val currencyCode: String)

/** Metadata for the currency pickers: a short ISO code plus a human-readable name. */
data class CurrencyOption(val code: String, val name: String)

/**
 * Currencies surfaced in the converter pickers. Cheap to maintain (just names),
 * and the rate providers accept any ISO 4217 code even if it isn't listed here —
 * the picker is for convenience, the API still does the math.
 */
val CURRENCY_OPTIONS: List<CurrencyOption> = listOf(
    CurrencyOption("USD", "US Dollar"),
    CurrencyOption("EUR", "Euro"),
    CurrencyOption("GBP", "British Pound"),
    CurrencyOption("JPY", "Japanese Yen"),
    CurrencyOption("AUD", "Australian Dollar"),
    CurrencyOption("CAD", "Canadian Dollar"),
    CurrencyOption("CHF", "Swiss Franc"),
    CurrencyOption("CNY", "Chinese Yuan"),
    CurrencyOption("HKD", "Hong Kong Dollar"),
    CurrencyOption("SGD", "Singapore Dollar"),
    CurrencyOption("NZD", "New Zealand Dollar"),
    CurrencyOption("INR", "Indian Rupee"),
    CurrencyOption("BRL", "Brazilian Real"),
    CurrencyOption("MXN", "Mexican Peso"),
    CurrencyOption("ZAR", "South African Rand"),
    CurrencyOption("SEK", "Swedish Krona"),
    CurrencyOption("NOK", "Norwegian Krone"),
    CurrencyOption("DKK", "Danish Krone"),
    CurrencyOption("PLN", "Polish Złoty"),
    CurrencyOption("CZK", "Czech Koruna"),
    CurrencyOption("HUF", "Hungarian Forint"),
    CurrencyOption("RON", "Romanian Leu"),
    CurrencyOption("TRY", "Turkish Lira"),
    CurrencyOption("AED", "UAE Dirham"),
    CurrencyOption("SAR", "Saudi Riyal"),
    CurrencyOption("ILS", "Israeli Shekel"),
    CurrencyOption("THB", "Thai Baht"),
    CurrencyOption("IDR", "Indonesian Rupiah"),
    CurrencyOption("MYR", "Malaysian Ringgit"),
    CurrencyOption("PHP", "Philippine Peso"),
    CurrencyOption("KRW", "South Korean Won"),
    CurrencyOption("TWD", "Taiwan Dollar"),
    CurrencyOption("EGP", "Egyptian Pound"),
    CurrencyOption("NGN", "Nigerian Naira"),
    CurrencyOption("KES", "Kenyan Shilling"),
    CurrencyOption("PKR", "Pakistani Rupee"),
    CurrencyOption("BDT", "Bangladeshi Taka"),
    CurrencyOption("RUB", "Russian Ruble"),
    CurrencyOption("UAH", "Ukrainian Hryvnia"),
)

/** An exchange rate: 1 unit of [base] equals [rate] units of [target]. */
data class ExchangeRate(
    val base: String,
    val target: String,
    val rate: Double,
    val fetchedAtEpochMillis: Long,
)

/**
 * Raw shape returned by the public, no-API-key rate endpoints.
 *
 * The two providers we use return slightly different JSON, both carrying a
 * `rates: { CODE: value }` map:
 *  - Frankfurter / ECB: `{ "base": "EUR", "date": "...", "rates": {...} }`
 *  - open.er-api.com:   `{ "result": "success", "base_code": "EUR", "rates": {...} }`
 *
 * `rates` is therefore the only field the repository reads; the rest is informational.
 */
@Serializable
data class ExchangeRateApiResponse(
    val base: String? = null,
    @SerialName("base_code") val baseCode: String? = null,
    val date: String? = null,
    val rates: Map<String, Double> = emptyMap(),
) {
    /** The currency the provider interpreted the base as, in either JSON shape. */
    val baseCurrency: String? get() = base ?: baseCode
}

/** Marks where a rate value came from, so the UI can show "offline / cached" state honestly. */
enum class RateFreshness { LIVE, CACHED, UNAVAILABLE }

data class RateResult(
    val rate: ExchangeRate?,
    val freshness: RateFreshness,
)
