package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Verifies the .ics builder and the Slack/Email summary formatter. */
class MeetingExporterTest {

    private val nyc = City("nyc", "New York", "America/New_York")

    @Test
    fun buildIcsProducesValidCalStartAndEnd() {
        val ics = MeetingExporter.buildIcs(
            summary = "Team Sync",
            description = "desc",
            start = Instant.parse("2024-06-15T13:00:00Z"),
            end = Instant.parse("2024-06-15T16:00:00Z"),
        )

        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.endsWith("END:VCALENDAR"))
        assertTrue(ics.contains("DTSTART:20240615T130000Z"))
        assertTrue(ics.contains("DTEND:20240615T160000Z"))
        assertTrue(ics.contains("SUMMARY:Team Sync"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("END:VEVENT"))
    }

    @Test
    fun buildIcsEscapesSpecialChars() {
        val ics = MeetingExporter.buildIcs(
            summary = "Sync; with, team",
            description = "a\nb",
            start = Instant.parse("2024-06-15T13:00:00Z"),
            end = Instant.parse("2024-06-15T14:00:00Z"),
        )
        assertTrue(ics.contains("SUMMARY:Sync\\; with\\, team"))
        assertTrue(ics.contains("DESCRIPTION:a\\nb"))
    }

    @Test
    fun buildSummaryListsEachCityLocalTime() {
        val summary = MeetingExporter.buildSummary(
            title = "Let's meet",
            start = Instant.parse("2024-06-15T13:00:00Z"),
            end = Instant.parse("2024-06-15T16:00:00Z"),
            cities = listOf(nyc),
        )
        assertTrue(summary.contains("Let's meet"))
        assertTrue(summary.contains("New York"))
        // 13:00Z = 09:00 EDT
        assertTrue(summary.contains("09:00"))
        assertTrue(summary.contains("12:00"))
    }

    @Test
    fun toIcsUtcFormatsBasicFormat() {
        assertEquals(
            "20240615T130000Z",
            MeetingExporter.toIcsUtc(Instant.parse("2024-06-15T13:00:00Z")),
        )
    }

    @Test
    fun buildSlotLineFormatsEachCityLocalTimeAmPm() {
        val london = City("london", "London", "Europe/London")
        val slot = MeetingExporter.buildSlotLine(
            title = "Team sync",
            start = Instant.parse("2024-06-15T13:00:00Z"), // 09:00 EDT, 14:00 BST
            cities = listOf(nyc, london),
        )
        assertEquals("Team sync slots: New York 9 AM | London 2 PM", slot)
    }

    @Test
    fun buildMarkdownHasHeaderUtcDurationAndCityTable() {
        val md = MeetingExporter.buildMarkdown(
            title = "Team sync",
            start = Instant.parse("2024-06-15T13:00:00Z"),
            end = Instant.parse("2024-06-15T14:30:00Z"),
            cities = listOf(nyc),
        )
        assertTrue(md.startsWith("# Team sync — 2024-06-15"))
        assertTrue(md.contains("13:00 – 14:30 UTC"))
        assertTrue(md.contains("1h 30m"))
        assertTrue(md.contains("| City | Local time |"))
        // 13:00Z -> 09:00 EDT, 14:30Z -> 10:30 EDT
        assertTrue(md.contains("| New York | 09:00 – 10:30 |"))
        // The blockquote slot line appears inside the Markdown block too.
        assertTrue(md.contains("> Team sync slots: New York 9 AM"))
    }

    @Test
    fun formatHourAmPmHandlesNoonMidnightAndMinutes() {
        assertEquals("9 AM", MeetingExporter.formatHourAmPm(9, 0))
        assertEquals("2 PM", MeetingExporter.formatHourAmPm(14, 0))
        assertEquals("12 AM", MeetingExporter.formatHourAmPm(0, 0))
        assertEquals("12 PM", MeetingExporter.formatHourAmPm(12, 0))
        assertEquals("7:30 PM", MeetingExporter.formatHourAmPm(19, 30))
        assertEquals("9:05 AM", MeetingExporter.formatHourAmPm(9, 5))
    }
}