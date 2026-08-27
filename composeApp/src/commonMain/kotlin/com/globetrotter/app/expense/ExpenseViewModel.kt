package com.globetrotter.app.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.globetrotter.app.clipboard.copyToClipboard
import com.globetrotter.app.model.Expense
import com.globetrotter.app.model.PersonSettlement
import com.globetrotter.app.model.SplitSummary
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random

data class ExpenseUiState(
    val homeCurrency: String = "EUR",
    val expenses: List<Expense> = emptyList(),
    val summary: SplitSummary? = null,
    /** Each participant's settlement expressed in the currency they picked to settle in. */
    val settlements: List<PersonSettlement> = emptyList(),
    /** What each participant wants to receive/pay their share in (person → ISO code). */
    val preferredCurrencies: Map<String, String> = emptyMap(),
    val isCalculating: Boolean = false,
    val errorMessage: String? = null,
    /** Feedback for the export/import card (file path, "copied", or an import error). */
    val transferMessage: String? = null,
)

class ExpenseViewModel(
    private val repository: ExpenseRepository,
    private val splitter: ExpenseSplitter,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExpenseUiState())
    val uiState: StateFlow<ExpenseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeExpenses().collectLatest { expenses ->
                // A failure in refresh/recalculate must never permanently kill the
                // observer, or new expenses would silently stop appearing.
                try {
                    _uiState.value = _uiState.value.copy(expenses = expenses)
                    recalculate()
                } catch (t: Throwable) {
                    Napier.w("Failed to refresh expense list", t)
                    _uiState.value = _uiState.value.copy(
                        errorMessage = "Failed to load expenses: ${t.message ?: "unknown error"}",
                    )
                }
            }
        }
    }

    fun addExpense(label: String, amount: Double, currencyCode: String, paidBy: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(errorMessage = null)
            try {
                repository.addExpense(
                    Expense(
                        // Millis-based so ids can't collide across app restarts a
                        // plain Random.nextLong() can.
                        id = "${Clock.System.now().toEpochMilliseconds()}-${Random.nextInt(1_000_000)}",
                        label = label,
                        amount = amount,
                        currencyCode = currencyCode,
                        paidBy = paidBy,
                        createdAtEpochMillis = Clock.System.now().toEpochMilliseconds(),
                    )
                )
            } catch (t: Throwable) {
                Napier.w("Failed to save expense", t)
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not save expense: ${t.message ?: "unknown error"}",
                )
            }
        }
    }

    fun removeExpense(id: String) {
        viewModelScope.launch {
            try {
                repository.removeExpense(id)
            } catch (t: Throwable) {
                Napier.w("Failed to delete expense", t)
                _uiState.value = _uiState.value.copy(errorMessage = "Could not delete expense")
            }
        }
    }

    fun setHomeCurrency(code: String) {
        _uiState.value = _uiState.value.copy(homeCurrency = code)
        viewModelScope.launch {
            try {
                recalculate()
            } catch (t: Throwable) {
                Napier.w("Failed to recalculate split", t)
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not recalculate split: ${t.message ?: "unknown error"}",
                )
            }
        }
    }

    /**
     * Sets the currency a single participant wants to settle in and immediately re-derives
     * their settlement so the amount shown changes with the picker.
     */
    fun setPersonCurrency(person: String, code: String) {
        _uiState.value = _uiState.value.copy(
            preferredCurrencies = _uiState.value.preferredCurrencies + (person to code.uppercase()),
        )
        viewModelScope.launch {
            try {
                recalculate()
            } catch (t: Throwable) {
                Napier.w("Failed to recalculate settlement after currency change", t)
                _uiState.value = _uiState.value.copy(
                    errorMessage = "Could not recalculate settlement: ${t.message ?: "unknown error"}",
                )
            }
        }
    }

    private suspend fun recalculate() {
        val state = _uiState.value
        if (state.expenses.isEmpty()) {
            _uiState.value = state.copy(summary = null, settlements = emptyList())
            return
        }
        _uiState.value = state.copy(isCalculating = true)
        val normalized = splitter.normalize(state.expenses, state.homeCurrency)
        val summary = splitter.split(normalized, state.homeCurrency)
        // Re-derive each participant's settlement in their preferred currency (defaults to
        // the home currency when none is set yet).
        val settlements = splitter.getPersonSettlements(
            summary = summary,
            homeCurrency = state.homeCurrency,
            preferredCurrencies = state.preferredCurrencies,
        )
        _uiState.value = _uiState.value.copy(summary = summary, settlements = settlements, isCalculating = false)
    }

    // ---- Export / import ----

    /** Writes the current trip to a CSV file (Downloads on Desktop/Android, browser on Web). */
    fun exportTripCsv() {
        viewModelScope.launch {
            val s = _uiState.value
            if (s.expenses.isEmpty()) {
                _uiState.value = s.copy(transferMessage = "Nothing to export yet — add at least one expense first.")
                return@launch
            }
            try {
                val trip = TripDataSerializer.buildTrip(s.homeCurrency, s.expenses, s.preferredCurrencies)
                val csv = TripDataSerializer.toCsv(trip)
                val path = saveTripCsv("globetrotter-expenses-${timestampForFile()}.csv", csv)
                _uiState.value = s.copy(
                    transferMessage = if (path != null) {
                        "CSV exported — $path"
                    } else {
                        "Couldn't write a CSV file here. Use \"Export JSON\" (copies a shareable string) instead."
                    },
                )
            } catch (t: Throwable) {
                Napier.w("CSV export failed", t)
                _uiState.value = s.copy(transferMessage = "CSV export failed: ${t.message ?: "unknown error"}")
            }
        }
    }

    /**
     * Copies the trip to the system clipboard as a pretty JSON string so a friend can
     * paste it into their own device (Split → Import → JSON).
     */
    fun exportTripJson() {
        val s = _uiState.value
        if (s.expenses.isEmpty()) {
            _uiState.value = s.copy(transferMessage = "Nothing to export yet — add at least one expense first.")
            return
        }
        val json = TripDataSerializer.toJson(TripDataSerializer.buildTrip(s.homeCurrency, s.expenses, s.preferredCurrencies))
        val copied = copyToClipboard(json)
        _uiState.value = s.copy(
            transferMessage = if (copied) {
                "Trip JSON copied to your clipboard — share it with anyone running Globetrotter."
            } else {
                "Your platform blocked the clipboard — here's the JSON to copy manually:\n\n$json"
            },
        )
    }

    /**
     * Imports a trip encoded as a shareable Globetrotter JSON (or a CSV table) string.
     * New expenses are appended; home currency + settlement preferences are adopted too.
     */
    fun importTrip(raw: String) {
        if (raw.isBlank()) {
            _uiState.value = _uiState.value.copy(transferMessage = "Paste a Globetrotter JSON or CSV string to import.")
            return
        }
        viewModelScope.launch {
            try {
                val trip = if (raw.trimStart().startsWith("{")) {
                    TripDataSerializer.fromJson(raw)
                } else {
                    TripDataSerializer.fromCsv(raw)
                }
                val freshIds = trip.expenses.map { dto ->
                    Expense(
                        id = "${Clock.System.now().toEpochMilliseconds()}-${Random.nextInt(1_000_000)}",
                        label = dto.label,
                        amount = dto.amount,
                        currencyCode = dto.currencyCode.uppercase(),
                        paidBy = dto.paidBy,
                        createdAtEpochMillis = dto.createdAtEpochMillis ?: Clock.System.now().toEpochMilliseconds(),
                    )
                }
                if (freshIds.isEmpty()) {
                    _uiState.value = _uiState.value.copy(transferMessage = "That payload had no expenses to import.")
                    return@launch
                }
                freshIds.forEach { repository.addExpense(it) }

                // Adopt the shared home currency + per-person settlement preferences.
                val prefs = _uiState.value.preferredCurrencies + trip.preferredCurrencies.mapValues { it.value.uppercase() }
                _uiState.value = _uiState.value.copy(homeCurrency = trip.homeCurrency.uppercase(), preferredCurrencies = prefs)
                _uiState.value = _uiState.value.copy(
                    transferMessage = "Imported ${freshIds.size} expense(s) from a friend's trip. 💼",
                )
            } catch (t: Throwable) {
                Napier.w("Failed to import trip data", t)
                _uiState.value = _uiState.value.copy(
                    transferMessage = "Couldn't import: ${t.message ?: "invalid data"}",
                )
            }
        }
    }

    private fun timestampForFile(): String {
        val dt = Clock.System.now().toLocalDateTime(TimeZone.UTC)
        fun p(n: Int) = n.toString().padStart(2, '0')
        return "${dt.year}${p(dt.monthNumber)}${p(dt.dayOfMonth)}-${p(dt.hour)}${p(dt.minute)}"
    }

    /** Sets the export/import feedback message (used by the screen for inline hints). */
    fun transferMessage(message: String) {
        _uiState.value = _uiState.value.copy(transferMessage = message)
    }
}
