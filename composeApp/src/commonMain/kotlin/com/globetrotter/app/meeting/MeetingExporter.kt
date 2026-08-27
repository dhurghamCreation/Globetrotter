package com.globetrotter.app.meeting

import com.globetrotter.app.model.City
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * Pure, testable builders for sharing meeting slots: an RFC 5545 .ics calendar entry
 * and a human-readable Slack/Email summary. No platform APIs — the platform-specific
 * file write lives behind [saveMeetingIcs].
 */
object MeetingExporter {

    /** Builds a single VEVENT .ics document (UTF-8, CRLF line endings). */
    fun buildIcs(
        summary: String,
        description: String,
        start: Instant,
        end: Instant,
    ): String {
        val uid = "globetrotter-" + start.toString().filter { it.isDigit() } + "@globetrotter.app"
        val dtStart = toIcsUtc(start)
        val dtEnd = toIcsUtc(end)
        val dtStamp = toIcsUtc(start)

        return listOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Globetrotter//Meeting Planner//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "BEGIN:VEVENT",
            "UID:$uid",
            "DTSTAMP:$dtStamp",
            "DTSTART:$dtStart",
            "DTEND:$dtEnd",
            "SUMMARY:${escape(summary)}",
            "DESCRIPTION:${escape(description)}",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
    }

    /** A copy-paste friendly summary for Slack/Email, e.g. "10:00 AM New York (GMT-4)". */
    fun buildSummary(
        title: String,
        start: Instant,
        end: Instant,
        cities: List<City>,
    ): String {
        val here = start.toLocalDateTime(TimeZone.UTC)
        val endHere = end.toLocalDateTime(TimeZone.UTC)
        fun p(n: Int) = n.toString().padStart(2, '0')
        val startDate = "${here.year}-${p(here.monthNumber)}-${p(here.dayOfMonth)}"
        val header = "$title on $startDate at ${hhmm(here)} – ${hhmm(endHere)} UTC"
        val lines = cities.map { city -> formatCityWindow(city, start, end) }
        return buildString {
            appendLine(header)
            appendLine("")
            lines.forEach { appendLine(it) }
        }.trimEnd()
    }

    /**
     * Builds a neatly formatted Markdown block for a meeting window: a compact one-line
     * slot summary (great for pasting into chat), the UTC range + duration, and a table
     * with every city's local time. Pure + unit-testable, no platform APIs.
     */
    fun buildMarkdown(
        title: String,
        start: Instant,
        end: Instant,
        cities: List<City>,
    ): String {
        val startUtc = start.toLocalDateTime(TimeZone.UTC)
        val endUtc = end.toLocalDateTime(TimeZone.UTC)

        val tableHeader = "| City | Local time |"
        val separator = "| --- | --- |"
        val rows = cities.map { city ->
            val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
            val s = start.toLocalDateTime(zone)
            val e = end.toLocalDateTime(zone)
            "| ${city.displayName} | ${hhmm(s)} – ${hhmm(e)} |"
        }

        return buildString {
            appendLine("# $title — ${formatIsoDate(startUtc)}")
            appendLine()
            appendLine("> ${buildSlotLine(title, start, cities)}")
            appendLine()
            appendLine(
                "**Best time to call** · ${hhmm(startUtc)} – ${hhmm(endUtc)} UTC · ${formatDurationBetween(start, end)}",
            )
            appendLine()
            appendLine(tableHeader)
            appendLine(separator)
            rows.forEach { appendLine(it) }
        }.trimEnd()
    }

    /**
     * A compact, plain-text one-liner for pasting into a Slack/Teams message or email:
     * "Team sync slots: New York 9 AM | London 2 PM | Tokyo 10 PM".
     */
    fun buildSlotLine(
        title: String,
        start: Instant,
        cities: List<City>,
    ): String {
        val parts = cities.map { city ->
            val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
            val s = start.toLocalDateTime(zone)
            "${city.displayName} ${formatHourAmPm(s.hour, s.minute)}"
        }
        return "$title slots: ${parts.joinToString(" | ")}"
    }

    /** Formats an hour+minute on a 12-hour clock: 9, 9:30, 14 -> "2 PM", 0 -> "12 AM". */
    fun formatHourAmPm(hour: Int, minute: Int): String {
        val h = when (hour) {
            0 -> 12
            in 13..23 -> hour - 12
            else -> hour
        }
        val suffix = if (hour < 12) "AM" else "PM"
        val mm = if (minute == 0) "" else ":" + minute.toString().padStart(2, '0')
        return "$h$mm $suffix"
    }

    private fun formatIsoDate(dt: LocalDateTime): String {
        fun p(n: Int) = n.toString().padStart(2, '0')
        return "${dt.year}-${p(dt.monthNumber)}-${p(dt.dayOfMonth)}"
    }

    private fun formatDurationBetween(start: Instant, end: Instant): String {
        val minutes = (end - start).inWholeMinutes
        val h = minutes / 60
        val m = minutes % 60
        return if (m == 0L) "${h}h" else "${h}h ${m}m"
    }

    private fun formatCityWindow(city: City, start: Instant, end: Instant): String {
        val zone = runCatching { city.timeZone }.getOrElse { TimeZone.UTC }
        val s = start.toLocalDateTime(zone)
        val e = end.toLocalDateTime(zone)
        return "${city.displayName}: ${hhmm(s)} – ${hhmm(e)} (local)"
    }

    /** Renders an hour as 24h "14:30". */
    fun hhmm(dt: LocalDateTime): String =
        "${dt.hour.toString().padStart(2, '0')}:${dt.minute.toString().padStart(2, '0')}"

    /** Instant -> "yyyyMMdd'T'HHmmss'Z'" in UTC (RFC 5545 basic format). */
    fun toIcsUtc(instant: Instant): String {
        val dt = instant.toLocalDateTime(TimeZone.UTC)
        fun p(n: Int) = n.toString().padStart(2, '0')
        return "${dt.year}${p(dt.monthNumber)}${p(dt.dayOfMonth)}T${p(dt.hour)}${p(dt.minute)}${p(dt.second)}Z"
    }

    private fun escape(s: String): String =
        s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")
}

/** Writes [content] (an .ics file) to disk on platforms that support it, returning the saved path. */
expect fun saveMeetingIcs(fileName: String, content: String): String?