package com.globetrotter.app.currency

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.globetrotter.app.model.CurrencyHistoryPoint
import com.globetrotter.app.model.HistoryStats
import com.globetrotter.app.model.RateFreshness
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A dependency-free mini line chart for the 30-day exchange-rate trend. Drawn with the
 * shared Compose [Canvas] API (no chart library), so it runs identically on Android,
 * Desktop, and Wasm. Shows the line, a subtle gradient fill, a "last 30 days / +x%"
 * caption, and a "cached" marker when the series is offline.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
fun CurrencyTrendChart(
    points: List<CurrencyHistoryPoint>,
    freshness: RateFreshness?,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val fillColor = lineColor.copy(alpha = 0.12f)
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    val captionColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.fillMaxWidth().height(160.dp)) {
        if (points.size < 2) return@Canvas

        val w = size.width
        val h = size.height
        val padX = 8.dp.toPx()
        val padTop = 10.dp.toPx()
        val padBottom = 22.dp.toPx()
        val plotW = w - padX * 2
        val plotH = h - padTop - padBottom

        val minRate = points.minOf { it.rate }
        val maxRate = points.maxOf { it.rate }
        val range = (maxRate - minRate).takeIf { it > 0.0 } ?: 1.0

        fun xAt(index: Int): Float =
            padX + (plotW * index / (points.size - 1).toFloat())

        fun yAt(rate: Double): Float =
            padTop + (plotH - (plotH * ((rate - minRate) / range)).toFloat())

        // Horizontal gridlines: 0%, 50%, 100% of the range.
        listOf(0f, 0.5f, 1f).forEach { t ->
            val y = padTop + plotH * t
            drawLine(
                color = gridColor,
                start = Offset(padX, y),
                end = Offset(padX + plotW, y),
                strokeWidth = 1f,
            )
        }

        val stroke = Stroke(width = 2.dp.toPx())

        // Gradient area fill under the line.
        val area = Path().apply {
            moveTo(padX, padTop + plotH)
            points.forEachIndexed { i, p -> lineTo(xAt(i), yAt(p.rate)) }
            lineTo(padX + plotW, padTop + plotH)
            close()
        }
        drawPath(area, fillColor)

        // The line itself.
        val line = Path().apply {
            points.forEachIndexed { i, p ->
                if (i == 0) moveTo(xAt(i), yAt(p.rate)) else lineTo(xAt(i), yAt(p.rate))
            }
        }
        drawPath(line, lineColor, style = stroke)

        // Small dot at the latest point.
        drawCircle(
            color = lineColor,
            radius = 3.5.dp.toPx(),
            center = Offset(xAt(points.size - 1), yAt(points.last().rate)),
        )

        // Axis labels: earliest and latest day (dd/MM).
        val labelStyle = TextStyle(color = captionColor, fontSize = 9.sp)
        val leftLabel = formatShortDate(points.first().date)
        val rightLabel = formatShortDate(points.last().date)
        val leftLayout = textMeasurer.measure(AnnotatedString(leftLabel), labelStyle)
        val rightLayout = textMeasurer.measure(AnnotatedString(rightLabel), labelStyle)
        val labelY = padTop + plotH + 8.dp.toPx()
        drawText(leftLayout, topLeft = Offset(padX, labelY))
        drawText(rightLayout, topLeft = Offset(padX + plotW - rightLayout.size.width, labelY))
    }

    val change = HistoryStats.percentChange(points)
    val changeLabel = if (change >= 0) "+${formatPct(change)}%" else "${formatPct(change)}%"
    val caption = buildString {
        append("Last ${points.size} days · $changeLabel")
        if (freshness == RateFreshness.CACHED) append(" · cached")
    }
    androidx.compose.material3.Text(
        text = caption,
        style = MaterialTheme.typography.labelSmall,
        color = captionColor,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** "15/06"-style day/month label for chart axis. */
private fun formatShortDate(date: kotlinx.datetime.LocalDate): String =
    "${date.dayOfMonth.toString().padStart(2, '0')}/${date.monthNumber.toString().padStart(2, '0')}"

/** Rounds a percent-change to one decimal, dropping a trailing ".0". */
private fun formatPct(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (abs(rounded) == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}
