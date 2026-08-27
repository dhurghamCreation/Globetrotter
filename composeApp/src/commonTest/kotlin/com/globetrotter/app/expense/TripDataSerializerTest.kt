package com.globetrotter.app.expense

import com.globetrotter.app.model.Expense
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Pure round-trip tests for trip export/import (JSON + CSV), no platform dependencies. */
class TripDataSerializerTest {

    private val expenses = listOf(
        Expense("1", "Dinner, team", 120.0, "usd", "Alice", 1_000L),
        Expense("2", "Taxi \"airport\"", 45.5, "EUR", "Bob", 2_000L),
    )

    private fun trip() = TripDataSerializer.buildTrip(
        homeCurrency = "eur",
        expenses = expenses,
        preferredCurrencies = mapOf("alice" to "usd", "bob" to "jpy"),
    )

    @Test
    fun jsonRoundTripPreservesExpensesCurrencyAndPrefs() {
        val json = TripDataSerializer.toJson(trip())
        val decoded = TripDataSerializer.fromJson(json)

        assertTrue(decoded.isValid)
        assertEquals("EUR", decoded.homeCurrency)
        assertEquals(2, decoded.expenses.size)
        // Order is sorted newest-first (2_000 first).
        assertEquals("Bob", decoded.expenses.first().paidBy)
        val alice = decoded.expenses.first { it.paidBy == "Alice" }
        assertEquals("Dinner, team", alice.label)
        assertEquals(120.0, alice.amount)
        assertEquals("USD", alice.currencyCode)
        assertEquals(mapOf("alice" to "USD", "bob" to "JPY"), decoded.preferredCurrencies)
    }

    @Test
    fun jsonRejectsNonTripPayload() {
        assertFailsWith<IllegalArgumentException> {
            TripDataSerializer.fromJson("""{"foo":"bar"}""")
        }
    }

    @Test
    fun jsonRejectsBlankInput() {
        assertFailsWith<IllegalStateException> { TripDataSerializer.fromJson("") }
    }

    @Test
    fun csvRoundTripPreservesExpenseTable() {
        val csv = TripDataSerializer.toCsv(trip())
        val decoded = TripDataSerializer.fromCsv(csv)

        assertEquals(2, decoded.expenses.size)
        val dinner = decoded.expenses.first { it.label == "Dinner, team" }
        assertEquals("USD", dinner.currencyCode)
        assertEquals(120.0, dinner.amount)
        assertEquals("Alice", dinner.paidBy)
        val taxi = decoded.expenses.first { it.label == "Taxi \"airport\"" }
        assertEquals("EUR", taxi.currencyCode)
    }

    @Test
    fun csvEscapesCommasAndQuotes() {
        val csv = TripDataSerializer.toCsv(trip())
        // Label with a comma must be quoted.
        assertTrue(csv.contains("\"Dinner, team\""))
        // Label with embedded double-quotes must have them doubled inside a quoted field.
        assertTrue(csv.contains("\"Taxi \"\"airport\"\"\""))
    }

    @Test
    fun csvRejectsMissingHeader() {
        assertFailsWith<IllegalStateException> {
            TripDataSerializer.fromCsv("foo,bar\n1,2\n")
        }
    }

    @Test
    fun buildTripUsesUppercaseCurrencyAndNowTimestamp() {
        val t = TripDataSerializer.buildTrip("usd", expenses, emptyMap())
        assertEquals("USD", t.homeCurrency)
        assertTrue(t.exportedAtEpochMillis != null && t.exportedAtEpochMillis > 0)
        assertEquals(2, t.expenses.size)
    }

    @Test
    fun importTimestampPreservedFromDto() {
        val dto = TripExpenseDto("Lunch", 10.0, "GBP", "Chloe", 42L)
        val t = TripData(format = "globetrotter-trip", homeCurrency = "GBP", expenses = listOf(dto))
        assertEquals(42L, t.expenses.single().createdAtEpochMillis)
    }
}