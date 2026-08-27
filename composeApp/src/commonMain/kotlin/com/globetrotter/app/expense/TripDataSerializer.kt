package com.globetrotter.app.expense

import com.globetrotter.app.model.Expense
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A transportable representation of a trip's expense data. JSON is the round-trip
 * (shareable) format: a friend can paste it into their own device and get the exact same
 * expenses + home currency + settlement-currency preferences. CSV is the spreadsheet
 * summary (label, amount, currency, paid-by) for opening in Excel/Sheets.
 *
 * The pure, platform-free logic lives here so it is trivially unit-testable — export
 * and import work identically on Android, Desktop, and Web.
 */
@Serializable
data class TripExpenseDto(
    val label: String,
    val amount: Double,
    val currencyCode: String,
    val paidBy: String,
    val createdAtEpochMillis: Long? = null,
)

@Serializable
data class TripData(
    val format: String,
    val version: Int = 1,
    val exportedAtEpochMillis: Long? = null,
    val homeCurrency: String = "EUR",
    val expenses: List<TripExpenseDto> = emptyList(),
    val preferredCurrencies: Map<String, String> = emptyMap(),
) {
    /** True when a decoded payload is a genuine Globetrotter trip (guards against garbage). */
    val isValid: Boolean get() = format == "globetrotter-trip" && version >= 1
}

object TripDataSerializer {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    // ---- builds ----

    fun buildTrip(
        homeCurrency: String,
        expenses: List<Expense>,
        preferredCurrencies: Map<String, String>,
    ): TripData = TripData(
        format = "globetrotter-trip",
        exportedAtEpochMillis = Clock.System.now().toEpochMilliseconds(),
        homeCurrency = homeCurrency.uppercase(),
        expenses = expenses.map { it.toDto() }.sortedByDescending { it.createdAtEpochMillis ?: 0L },
        preferredCurrencies = preferredCurrencies.mapValues { it.value.uppercase() },
    )

    private fun Expense.toDto(): TripExpenseDto = TripExpenseDto(
        label = label,
        amount = amount,
        currencyCode = currencyCode.uppercase(),
        paidBy = paidBy,
        createdAtEpochMillis = createdAtEpochMillis,
    )

    // ---- JSON ----

    fun toJson(trip: TripData): String = json.encodeToString(TripData.serializer(), trip)

    /** Decodes a trip payload; throws with a helpful message for structurally invalid input. */
    fun fromJson(raw: String): TripData {
        if (raw.isBlank()) error("The JSON string is empty.")
        val trip = json.decodeFromString(TripData.serializer(), raw)
        if (!trip.isValid) error("This isn't a Globetrotter trip file (missing the 'globetrotter-trip' marker).")
        return trip
    }

    // ---- CSV ----

    private val CSV_HEADER = "label,amount,currencyCode,paidBy,createdAtEpochMillis"

    /** Builds a spreadsheet-friendly CSV table of the trip's expenses (header + rows). */
    fun toCsv(trip: TripData): String = buildString {
        appendLine(CSV_HEADER)
        trip.expenses.sortedByDescending { it.createdAtEpochMillis ?: 0L }.forEach { e ->
            appendLine(
                listOf(
                    e.label,
                    e.amount.toString(),
                    e.currencyCode.uppercase(),
                    e.paidBy,
                    e.createdAtEpochMillis?.toString().orEmpty(),
                ).joinToString(",") { escapeCsvField(it) },
            )
        }
    }.trimEnd()

    /** Parses a CSV table (header + rows) back into a [TripData]. Home currency defaults to USD. */
    fun fromCsv(raw: String): TripData {
        if (raw.isBlank()) error("The CSV text is empty.")
        val rows = raw.lineSequence().toList()
        val header = parseCsvLine(rows.firstOrNull() ?: error("The CSV text is empty."))
        val idxLabel = header.indexOf("label")
        val idxAmount = header.indexOf("amount")
        val idxCurrency = header.indexOf("currencyCode")
        val idxPaidBy = header.indexOf("paidBy")
        if (idxLabel < 0 || idxAmount < 0 || idxCurrency < 0 || idxPaidBy < 0) {
            error("CSV is missing required columns: label, amount, currencyCode, paidBy.")
        }
        val idxCreated = header.indexOf("createdAtEpochMillis")

        val expenses = mutableListOf<TripExpenseDto>()
        rows.drop(1).forEach { line ->
            val row = parseCsvLine(line)
            if (row.size < 4) return@forEach
            val amount = row[idxAmount].toDoubleOrNull() ?: return@forEach
            if (row[idxLabel].isBlank() || row[idxPaidBy].isBlank()) return@forEach
            expenses += TripExpenseDto(
                label = row[idxLabel],
                amount = amount,
                currencyCode = row[idxCurrency].trim().uppercase(),
                paidBy = row[idxPaidBy],
                createdAtEpochMillis = if (idxCreated >= 0) row.getOrNull(idxCreated)?.toLongOrNull() else null,
            )
        }
        if (expenses.isEmpty()) error("No valid expense rows were found in the CSV.")
        return TripData(format = "globetrotter-trip", homeCurrency = "USD", expenses = expenses)
    }

    private fun escapeCsvField(value: String): String {
        val needsQuoting = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuoting) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun parseCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                c == '"' -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    fields += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        fields += current.toString()
        return fields
    }
}