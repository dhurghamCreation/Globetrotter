package com.globetrotter.app.expense

import com.globetrotter.app.currency.ExchangeRateSource
import com.globetrotter.app.model.Expense
import com.globetrotter.app.model.MoneyMath
import com.globetrotter.app.model.NormalizedExpense
import com.globetrotter.app.model.PersonSettlement
import com.globetrotter.app.model.RateFreshness
import com.globetrotter.app.model.SplitSummary

/**
 * Converts a list of expenses (possibly in several currencies) into the trip's home
 * currency and computes an even split across participants. This is plain Kotlin —
 * no platform APIs — so it runs identically everywhere and is trivially unit-testable.
 *
 * Rates come through the narrow [ExchangeRateSource] seam, so tests can inject a fake
 * provider and validate the math without any network or database.
 */
class ExpenseSplitter(
    private val currencyRepository: ExchangeRateSource,
) {
    suspend fun normalize(expenses: List<Expense>, homeCurrency: String): List<NormalizedExpense> =
        expenses.map { expense ->
            if (expense.currencyCode == homeCurrency) {
                NormalizedExpense(expense, expense.amount, homeCurrency, RateFreshness.LIVE)
            } else {
                val result = currencyRepository.getRate(expense.currencyCode, homeCurrency)
                val converted = result.rate?.let { MoneyMath.convert(expense.amount, it.rate) }
                    ?: expense.amount // best-effort: if totally offline & never cached, count face value
                NormalizedExpense(
                    original = expense,
                    amountInHomeCurrency = MoneyMath.roundToCents(converted),
                    homeCurrencyCode = homeCurrency,
                    usedFreshness = result.freshness,
                )
            }
        }

    /**
     * Even split across everyone who paid at least one expense. Returns a signed balance
     * per person: positive means the group owes them money, negative means they owe the group.
     */
    fun split(normalized: List<NormalizedExpense>, homeCurrency: String): SplitSummary {
        val total = normalized.sumOf { it.amountInHomeCurrency }
        val participants = normalized.map { it.original.paidBy }.distinct()
        val perPerson = if (participants.isEmpty()) 0.0 else total / participants.size

        val paidByPerson = normalized
            .groupBy { it.original.paidBy }
            .mapValues { (_, items) -> items.sumOf { it.amountInHomeCurrency } }

        val balances = participants.associateWith { person ->
            MoneyMath.roundToCents((paidByPerson[person] ?: 0.0) - perPerson)
        }

        return SplitSummary(
            totalInHomeCurrency = MoneyMath.roundToCents(total),
            homeCurrencyCode = homeCurrency,
            perPersonShare = MoneyMath.roundToCents(perPerson),
            balances = balances,
        )
    }

    /**
     * Re-expresses each participant's even share and signed balance in the settlement
     * currency *they* prefer, so a group whose expenses were in several currencies can
     * settle each share in a chosen currency. Rates go through the same
     * [ExchangeRateSource] seam (live → cached → face value if fully offline).
     */
    suspend fun getPersonSettlements(
        summary: SplitSummary,
        homeCurrency: String,
        preferredCurrencies: Map<String, String>,
    ): List<PersonSettlement> =
        summary.balances.map { (person, balanceHome) ->
            val preferred = preferredCurrencies[person]?.uppercase()?.takeIf { it.isNotBlank() } ?: homeCurrency
            val shareHome = summary.perPersonShare

            if (preferred == homeCurrency) {
                PersonSettlement(
                    person = person,
                    shareHomeCurrency = shareHome,
                    balanceHomeCurrency = balanceHome,
                    preferredCurrency = preferred,
                    sharePreferredCurrency = MoneyMath.roundToCents(shareHome),
                    balancePreferredCurrency = balanceHome,
                    usedFreshness = RateFreshness.LIVE, // same currency — no conversion needed
                )
            } else {
                val result = currencyRepository.getRate(homeCurrency, preferred)
                val rate = result.rate?.rate
                fun convert(v: Double) = rate?.let { MoneyMath.roundToCents(v * it) } ?: v
                PersonSettlement(
                    person = person,
                    shareHomeCurrency = shareHome,
                    balanceHomeCurrency = balanceHome,
                    preferredCurrency = preferred,
                    sharePreferredCurrency = convert(shareHome),
                    balancePreferredCurrency = MoneyMath.roundToCents(convert(balanceHome)),
                    usedFreshness = result.freshness,
                )
            }
        }
}
