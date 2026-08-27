package com.globetrotter.app.expense

import com.globetrotter.app.currency.ExchangeRateSource
import com.globetrotter.app.model.ExchangeRate
import com.globetrotter.app.model.Expense
import com.globetrotter.app.model.NormalizedExpense
import com.globetrotter.app.model.RateFreshness
import com.globetrotter.app.model.RateResult
import com.globetrotter.app.model.SplitSummary
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Tests the shared expense-splitting math. A fake [ExchangeRateSource] injects a
 * known rate so no network or database is needed — the seam makes the maths testable
 * independently of any screen or platform.
 */
class ExpenseSplitterTest {

    private val fakeSource = object : ExchangeRateSource {
        override suspend fun getRate(base: String, target: String): RateResult =
            RateResult(ExchangeRate(base, target, 2.0, 0L), RateFreshness.LIVE)
    }

    @Test
    fun normalizeConvertsViaSourceRate() = runTest {
        val splitter = ExpenseSplitter(fakeSource)
        val expense = Expense("1", "Dinner", 50.0, "USD", "Alice", 0L)

        val normalized = splitter.normalize(listOf(expense), "EUR")

        assertEquals(100.0, normalized.single().amountInHomeCurrency)
        assertEquals("EUR", normalized.single().homeCurrencyCode)
    }

    @Test
    fun normalizeKeepsSameCurrencyFaceValue() = runTest {
        val splitter = ExpenseSplitter(fakeSource)
        val expense = Expense("1", "Dinner", 50.0, "EUR", "Alice", 0L)

        val normalized = splitter.normalize(listOf(expense), "EUR")

        assertEquals(50.0, normalized.single().amountInHomeCurrency)
    }

    @Test
    fun normalizeRoundsToCentsAfterConversion() = runTest {
        val splitter = ExpenseSplitter(fakeSource)
        val expense = Expense("1", "Dinner", 33.333, "USD", "Alice", 0L)

        val normalized = splitter.normalize(listOf(expense), "EUR")

        // 33.333 × 2 = 66.666 → rounded to cents = 66.67
        assertEquals(66.67, normalized.single().amountInHomeCurrency)
    }

    @Test
    fun splitEvenAcrossTwoPeople() {
        val splitter = ExpenseSplitter(fakeSource)
        val a = NormalizedExpense(Expense("1", "A", 100.0, "EUR", "Alice", 0L), 100.0, "EUR", RateFreshness.LIVE)
        val b = NormalizedExpense(Expense("2", "B", 50.0, "EUR", "Bob", 0L), 50.0, "EUR", RateFreshness.LIVE)

        val summary = splitter.split(listOf(a, b), "EUR")

        assertEquals(150.0, summary.totalInHomeCurrency)
        assertEquals(75.0, summary.perPersonShare)
        assertEquals(25.0, summary.balances["Alice"])   // group owes Alice
        assertEquals(-25.0, summary.balances["Bob"])    // Bob owes the group
    }

    @Test
    fun splitSingleParticipantPaysZeroBalance() {
        val splitter = ExpenseSplitter(fakeSource)
        val a = NormalizedExpense(Expense("1", "A", 80.0, "EUR", "Alice", 0L), 80.0, "EUR", RateFreshness.LIVE)

        val summary = splitter.split(listOf(a), "EUR")

        assertEquals(80.0, summary.totalInHomeCurrency)
        assertEquals(80.0, summary.perPersonShare)
        assertEquals(0.0, summary.balances["Alice"])
    }

    @Test
    fun splitEmptyListYieldsZeroTotals() {
        val splitter = ExpenseSplitter(fakeSource)

        val summary = splitter.split(emptyList(), "EUR")

        assertEquals(0.0, summary.totalInHomeCurrency)
        assertEquals(0.0, summary.perPersonShare)
        assertEquals(emptyMap(), summary.balances)
    }

    @Test
    fun personSettlementsConvertToPreferredCurrency() = runTest {
        val splitter = ExpenseSplitter(fakeSource)
        val summary = SplitSummary(150.0, "EUR", 75.0, mapOf("Alice" to 25.0, "Bob" to -25.0))

        val settlements = splitter.getPersonSettlements(
            summary = summary,
            homeCurrency = "EUR",
            preferredCurrencies = mapOf("Alice" to "USD", "Bob" to "JPY"),
        )

        val alice = settlements.first { it.person == "Alice" }
        val bob = settlements.first { it.person == "Bob" }
        // fake rate is 2.0 → share 75 EUR = 150 USD, balance 25 EUR = 50 USD
        assertEquals("USD", alice.preferredCurrency)
        assertEquals(150.0, alice.sharePreferredCurrency)
        assertEquals(50.0, alice.balancePreferredCurrency)
        // Bob's chosen currency also uses the 2.0 rate
        assertEquals("JPY", bob.preferredCurrency)
        assertEquals(150.0, bob.sharePreferredCurrency)
        assertEquals(-50.0, bob.balancePreferredCurrency)
    }

    @Test
    fun settlementsDefaultToHomeCurrencyWhenNoPreferenceSet() = runTest {
        val splitter = ExpenseSplitter(fakeSource)
        val summary = SplitSummary(100.0, "USD", 50.0, mapOf("Alice" to 10.0))

        val settlements = splitter.getPersonSettlements(summary, "USD", emptyMap())

        val alice = settlements.single()
        assertEquals("USD", alice.preferredCurrency)
        assertEquals(50.0, alice.sharePreferredCurrency)
        assertEquals(10.0, alice.balancePreferredCurrency)
        // Same-currency path reports LIVE freshness (no conversion needed).
        assertEquals(RateFreshness.LIVE, alice.usedFreshness)
    }

    @Test
    fun settlementsMultiCurrencyRoundTripKeepsSum() = runTest {
        // Each participant settles a different slice in their own currency; converting
        // everything back to the home currency should reproduce the home-currency totals.
        val splitter = ExpenseSplitter(fakeSource)
        val summary = SplitSummary(225.0, "EUR", 75.0, mapOf("Alice" to 25.0, "Bob" to 0.0, "Chloe" to -25.0))

        val settlements = splitter.getPersonSettlements(
            summary = summary,
            homeCurrency = "EUR",
            preferredCurrencies = mapOf("Alice" to "USD", "Bob" to "GBP", "Chloe" to "JPY"),
        )

        // rate 2.0 EUR->each: shares equal 150 in each currency; converted back = 75 each.
        val sumOfConvertedBack = settlements.sumOf { it.sharePreferredCurrency / 2.0 }
        assertEquals(225.0, sumOfConvertedBack)
    }
}