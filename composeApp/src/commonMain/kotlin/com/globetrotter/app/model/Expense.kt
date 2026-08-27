package com.globetrotter.app.model

data class Expense(
    val id: String,
    val label: String,
    val amount: Double,
    val currencyCode: String,
    val paidBy: String,
    val createdAtEpochMillis: Long,
)

/** An expense normalized into the trip's home currency for splitting/reporting. */
data class NormalizedExpense(
    val original: Expense,
    val amountInHomeCurrency: Double,
    val homeCurrencyCode: String,
    val usedFreshness: RateFreshness,
)

/** Final per-person tally after splitting all trip expenses evenly. */
data class SplitSummary(
    val totalInHomeCurrency: Double,
    val homeCurrencyCode: String,
    val perPersonShare: Double,
    val balances: Map<String, Double>, // positive = owed money, negative = owes money
)

/**
 * A participant's settlement expressed in *their own* currency so the group can settle
 * across currencies (e.g. Alice's share converted to USD, Bob's to EUR, Chloe's to JPY)
 * after expenses were normalized into the trip's home currency.
 */
data class PersonSettlement(
    val person: String,
    val shareHomeCurrency: Double,     // even per-person share, in home currency
    val balanceHomeCurrency: Double,   // signed: + owed money, − owes money (home currency)
    val preferredCurrency: String,     // the currency this person wants to settle in
    val sharePreferredCurrency: Double,
    val balancePreferredCurrency: Double,
    val usedFreshness: RateFreshness,
)
