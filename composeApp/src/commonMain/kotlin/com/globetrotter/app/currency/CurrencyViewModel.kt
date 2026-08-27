package com.globetrotter.app.currency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globetrotter.app.model.CurrencyHistoryPoint
import com.globetrotter.app.model.MoneyMath
import com.globetrotter.app.model.RateFreshness
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One row of the live ticker feed: "1 base = rate target". */
data class TickerQuote(
    val base: String,
    val target: String,
    val rate: Double,
    val freshness: RateFreshness,
)

/** Which of the two quick-calculator fields the user is currently editing. */
enum class QuickSource { BASE, TARGET }

/** One derived row of the quick calculator: an amount converted into a pinned currency. */
data class QuickPinnedQuote(
    val baseCode: String,
    val currencyCode: String,
    val amount: Double?,
    val rate: Double?,
    val freshness: RateFreshness?,
)

/** Currencies surfaced as live tickers against the base currency. */
val TICKER_TARGETS: List<String> = listOf("USD", "EUR", "GBP", "JPY", "CNY", "CAD", "AUD", "CHF")

/** The currencies pinned by default in the quick calculator (a sensible "world" spread). */
val QUICK_DEFAULT_PINS: List<String> = listOf("USD", "EUR", "GBP", "JPY", "CAD")

data class CurrencyUiState(
    val fromCurrency: String = "EUR",
    val toCurrency: String = "USD",
    val inputAmount: String = "100",
    val convertedAmount: Double? = null,
    val freshness: RateFreshness? = null,
    val cachedAtEpochMillis: Long? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isRetryable: Boolean = false,
    // Live ticker feed
    val tickers: List<TickerQuote> = emptyList(),
    val isTickerLoading: Boolean = false,
    val lastUpdatedEpochMillis: Long? = null,
    // 30-day trend
    val history: List<CurrencyHistoryPoint> = emptyList(),
    val historyFreshness: RateFreshness? = null,
    val historyUpdatedAtEpochMillis: Long? = null,
    val isHistoryLoading: Boolean = false,
    val historyError: String? = null,
    // Smart quick calculator
    val quickBaseText: String = "100",
    val quickTargetCode: String = "USD",
    val quickTargetText: String = "",
    val quickSource: QuickSource = QuickSource.BASE,
    val quickPins: List<String> = QUICK_DEFAULT_PINS,
    val quickRows: List<QuickPinnedQuote> = emptyList(),
)

/**
 * Drives the currency tab: a single conversion, a live multi-currency ticker feed, and the
 * 30-day trend chart. Backed by [CurrencyRepository] which never throws towards the UI
 * (online success → LIVE + cache; network failure → CACHED with last-known rates; nothing
 * cached → UNAVAILABLE), so every feature degrades gracefully to offline state with honest
 * timestamps. Every code path is wrapped in try/catch so an unexpected platform/parsing bug
 * degrades to a friendly error instead of crashing the app.
 */
class CurrencyViewModel(
    private val repository: CurrencyRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CurrencyUiState())
    val uiState: StateFlow<CurrencyUiState> = _uiState.asStateFlow()

    init {
        convert()
        refreshDerivedData()
    }

    fun onAmountChanged(text: String) {
        _uiState.value = _uiState.value.copy(inputAmount = text)
        convert()
    }

    fun onFromCurrencyChanged(code: String) {
        _uiState.value = _uiState.value.copy(
            fromCurrency = code,
            quickRows = emptyList(), // tickers will refresh for the new base
        )
        convert()
        refreshDerivedData()
    }

    fun onToCurrencyChanged(code: String) {
        _uiState.value = _uiState.value.copy(toCurrency = code)
        convert()
        refreshDerivedData()
    }

    fun swapCurrencies() {
        val s = _uiState.value
        _uiState.value = s.copy(fromCurrency = s.toCurrency, toCurrency = s.fromCurrency)
        convert()
        refreshDerivedData()
    }

    /** Re-runs the last conversion — used by the Retry button after an error. */
    fun retry() = convert()

    fun retryHistory() {
        viewModelScope.launch { loadHistory() }
    }

    // ---- Smart quick calculator ----

    /** The user typed into the base amount field; re-derive the target + all pins. */
    fun onQuickBaseChanged(text: String) {
        _uiState.value = _uiState.value.copy(quickBaseText = text, quickSource = QuickSource.BASE)
        recomputeQuick()
    }

    /** The user typed into the target field; convert back to base and re-derive all pins. */
    fun onQuickTargetChanged(text: String) {
        _uiState.value = _uiState.value.copy(quickTargetText = text, quickSource = QuickSource.TARGET)
        recomputeQuick()
    }

    /** The secondary field now converts into [code] (one of the pinned currencies). */
    fun onQuickTargetSelected(code: String) {
        if (code.isBlank()) return
        _uiState.value = _uiState.value.copy(quickTargetCode = code)
        recomputeQuick()
    }

    /** Pins/unpins a currency from the quick-calculator grid. */
    fun toggleQuickPin(code: String) {
        val pins = _uiState.value.quickPins
        _uiState.value = _uiState.value.copy(
            quickPins = if (code in pins) pins - code else pins + code,
        )
        recomputeQuick()
    }

    /**
     * Recomputes the quick-calculator grid + secondary field from the current editor state.
     * Rates come from the last ticker snapshot (already cached), so this is instant and
     * works fully offline once a snapshot has been fetched once.
     */
    private fun recomputeQuick() {
        val s = _uiState.value
        val rates = buildQuickRateMap()
        val source = s.quickSource

        // The authoritative amount, taken from whichever field the user last edited.
        val baseAmount: Double = if (source == QuickSource.BASE) {
            s.quickBaseText.toDoubleOrNull()
        } else {
            val targetRate = rates[s.quickTargetCode]
            s.quickTargetText.toDoubleOrNull()?.let { amount ->
                if (targetRate != null && targetRate != 0.0) amount / targetRate else null
            }
        } ?: 0.0

        val rows = s.quickPins.map { code ->
            val rate = rates[code]
            QuickPinnedQuote(
                baseCode = s.fromCurrency,
                currencyCode = code,
                amount = rate?.let { MoneyMath.roundToCents(baseAmount * it) },
                rate = rate,
                freshness = s.tickers.firstOrNull { it.target == code }?.freshness,
            )
        }

        val targetRate = rates[s.quickTargetCode]
        _uiState.value = s.copy(
            // Never overwrite the field the user is actively typing in.
            quickBaseText = if (source == QuickSource.TARGET) formatQuickAmount(baseAmount) else s.quickBaseText,
            quickTargetText = if (source == QuickSource.BASE) {
                targetRate?.let { formatQuickAmount(baseAmount * it) } ?: s.quickTargetText
            } else {
                s.quickTargetText
            },
            quickRows = rows,
        )
    }

    /** All known rates vs the current base, from the last ticker snapshot (base → 1.0). */
    private fun buildQuickRateMap(): Map<String, Double> {
        val base = _uiState.value.fromCurrency
        return buildMap {
            put(base, 1.0)
            _uiState.value.tickers.forEach { quote ->
                if (quote.rate > 0.0) put(quote.target, quote.rate)
            }
        }
    }

    /** Formats a derived amount for the quick-calculator text fields (no trailing ".0"). */
    private fun formatQuickAmount(value: Double): String {
        val rounded = if (kotlin.math.abs(value) >= 1000.0) kotlin.math.round(value) else MoneyMath.roundToCents(value)
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
    }

    private fun refreshDerivedData() {
        viewModelScope.launch { loadTicker() }
        viewModelScope.launch { loadHistory() }
    }

    fun convert() {
        val amount = _uiState.value.inputAmount.toDoubleOrNull()
        if (amount == null) {
            _uiState.value = _uiState.value.copy(
                convertedAmount = null,
                error = "Enter a valid number",
                isRetryable = false,
            )
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, isRetryable = false)
            try {
                val state = _uiState.value
                val result = repository.getRate(state.fromCurrency, state.toCurrency)

                if (result.rate != null) {
                    _uiState.value = _uiState.value.copy(
                        convertedAmount = repository.convert(amount, result.rate),
                        freshness = result.freshness,
                        cachedAtEpochMillis = result.rate.fetchedAtEpochMillis,
                        lastUpdatedEpochMillis = result.rate.fetchedAtEpochMillis,
                        isLoading = false,
                        error = null,
                        isRetryable = false,
                    )
                } else {
                    // Live fetch failed and nothing was ever cached → user-facing
                    // error with an explicit Retry affordance.
                    _uiState.value = _uiState.value.copy(
                        convertedAmount = null,
                        freshness = result.freshness,
                        cachedAtEpochMillis = null,
                        isLoading = false,
                        error = "No rate available offline for ${state.fromCurrency} → ${state.toCurrency}",
                        isRetryable = true,
                    )
                }
            } catch (t: Throwable) {
                // Absolute last line of defence: an unexpected bug here must never
                // crash production — surface it and let the user retry.
                Napier.w("Currency conversion failed unexpectedly", t)
                _uiState.value = _uiState.value.copy(
                    convertedAmount = null,
                    isLoading = false,
                    error = "Something went wrong while fetching rates (${t.message ?: "network error"}). Check your connection and retry.",
                    isRetryable = true,
                )
            }
        }
    }

    private suspend fun loadTicker() {
        val base = _uiState.value.fromCurrency
        _uiState.value = _uiState.value.copy(isTickerLoading = true)
        try {
            val results = repository.getTickerRates(base, TICKER_TARGETS)
            val quotes = results.mapNotNull { r ->
                r.rate?.let { rate -> TickerQuote(rate.base, rate.target, rate.rate, r.freshness) }
            }
            _uiState.value = _uiState.value.copy(
                tickers = quotes,
                isTickerLoading = false,
                lastUpdatedEpochMillis = results.firstNotNullOfOrNull { it.rate?.fetchedAtEpochMillis }
                    ?: _uiState.value.lastUpdatedEpochMillis,
            )
            recomputeQuick()
        } catch (t: Throwable) {
            Napier.w("Ticker load failed", t)
            _uiState.value = _uiState.value.copy(isTickerLoading = false)
        }
    }

    private suspend fun loadHistory() {
        val state = _uiState.value
        _uiState.value = _uiState.value.copy(isHistoryLoading = true, historyError = null)
        try {
            val result = repository.getHistory(state.fromCurrency, state.toCurrency, 30)
            _uiState.value = _uiState.value.copy(
                history = result.points,
                historyFreshness = result.freshness,
                historyUpdatedAtEpochMillis = result.updatedAtEpochMillis,
                isHistoryLoading = false,
            )
        } catch (t: Throwable) {
            Napier.w("History load failed", t)
            _uiState.value = _uiState.value.copy(
                isHistoryLoading = false,
                historyError = "Couldn't load the 30-day trend (${t.message ?: "network error"})",
            )
        }
    }
}
