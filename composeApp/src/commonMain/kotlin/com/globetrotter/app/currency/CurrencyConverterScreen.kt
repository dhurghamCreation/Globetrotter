package com.globetrotter.app.currency

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.globetrotter.app.model.CURRENCY_OPTIONS
import com.globetrotter.app.model.RateFreshness
import com.globetrotter.app.ui.DangerIcon
import com.globetrotter.app.ui.hoverableScale
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.round

@Composable
fun CurrencyConverterScreen(viewModel: CurrencyViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Currency Converter",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = state.inputAmount,
            onValueChange = viewModel::onAmountChanged,
            label = { Text("Amount") },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            CurrencyDropdown(
                label = "From",
                selectedCode = state.fromCurrency,
                onSelected = viewModel::onFromCurrencyChanged,
                modifier = Modifier.weight(1f),
            )
            DangerIcon(
                onClick = viewModel::swapCurrencies,
                danger = false,
                contentDescription = "Swap currencies",
            ) { tint ->
                Icon(Icons.Default.SwapVert, contentDescription = "Swap currencies", tint = tint)
            }
            CurrencyDropdown(
                label = "To",
                selectedCode = state.toCurrency,
                onSelected = viewModel::onToCurrencyChanged,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(24.dp))

        when {
            state.isLoading -> CircularProgressIndicator()

            state.error != null -> {
                Text(
                    state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                // Timeouts & offline-without-cache land here: give the user an
                // explicit, one-tap Retry instead of a dead screen.
                if (state.isRetryable) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                    onClick = viewModel::retry,
                    modifier = Modifier.hoverableScale(),
                ) { Text("Retry") }
                }
            }

            state.convertedAmount != null -> {
                Text(
                    formatAmount(state.convertedAmount!!) + " " + state.toCurrency,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                FreshnessBadge(
                    freshness = state.freshness,
                    cachedAtEpochMillis = state.cachedAtEpochMillis,
                )
            }
        }

        state.lastUpdatedEpochMillis?.let { lastUpdated ->
            Spacer(Modifier.height(8.dp))
            Text(
                "Rates last updated ${formatTimestamp(lastUpdated)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = viewModel::convert,
            modifier = Modifier.hoverableScale(),
        ) { Text("Refresh rate") }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(12.dp))

        Text(
            "⚡ Smart quick calculator",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))
        QuickCalculatorSection(
            state = state,
            isTickerLoading = state.isTickerLoading,
            onBaseChanged = viewModel::onQuickBaseChanged,
            onTargetChanged = viewModel::onQuickTargetChanged,
            onTargetSelected = viewModel::onQuickTargetSelected,
            onPinToggled = viewModel::toggleQuickPin,
        )

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(12.dp))

        Text(
            "Live exchange rates · 1 ${state.fromCurrency} =",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))
        TickerSection(state.tickers, state.isTickerLoading)

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "30-day trend",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "${state.fromCurrency} → ${state.toCurrency}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        TrendSection(state, viewModel::retryHistory)
    }
}

/**
 * Grid of small cards, one per major currency, showing how much 1 base is worth in it.
 * Offline targets keep their last-cached value and show a "cached" marker.
 */
@Composable
private fun TickerSection(tickers: List<TickerQuote>, isLoading: Boolean) {
    if (isLoading && tickers.isEmpty()) {
        CircularProgressIndicator()
        return
    }
    if (tickers.isEmpty()) {
        Text(
            "No ticker rates available offline yet — tap Refresh rate once you're online.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        tickers.forEach { quote ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .hoverableScale(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(quote.target, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "1 ${quote.base} = ${formatAmount(quote.rate)} ${quote.target}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (quote.freshness == RateFreshness.CACHED) {
                        Text(
                            "cached",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}

/** The 30-day line chart, or honest empty/error states when history is unavailable. */
@Composable
private fun TrendSection(state: CurrencyUiState, onRetryHistory: () -> Unit) {
    when {
        state.isHistoryLoading && state.history.isEmpty() -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Loading the last 30 days…", style = MaterialTheme.typography.bodySmall)
            }
        }

        state.historyError != null && state.history.isEmpty() -> {
            Text(
                state.historyError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onRetryHistory,
                modifier = Modifier.hoverableScale(),
            ) { Text("Retry trend") }
        }

        state.history.size >= 2 -> {
            CurrencyTrendChart(
                points = state.history,
                freshness = state.historyFreshness,
            )
            state.historyUpdatedAtEpochMillis?.let { updated ->
                Spacer(Modifier.height(4.dp))
                Text(
                    "Trend data from ${formatTimestamp(updated)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        else -> Text(
            "No 30-day trend available yet — pick a currency pair and refresh once online.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The smart quick calculator: two dual-input fields (base + a selectable target) plus a
 * grid of pinned-currency results. Every edit re-derives the rest instantly from the last
 * ticker snapshot, so it works offline once any rates have been fetched.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickCalculatorSection(
    state: CurrencyUiState,
    isTickerLoading: Boolean,
    onBaseChanged: (String) -> Unit,
    onTargetChanged: (String) -> Unit,
    onTargetSelected: (String) -> Unit,
    onPinToggled: (String) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Dual-input converter",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Type any amount in either field — every pinned currency updates instantly.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.quickBaseText,
                    onValueChange = onBaseChanged,
                    label = { Text("Amount (${state.fromCurrency})") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.quickTargetText,
                    onValueChange = onTargetChanged,
                    label = { Text("In ${state.quickTargetCode}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Pinned results",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(6.dp))

            when {
                isTickerLoading && state.quickRows.isEmpty() -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.width(18.dp).height(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Loading rates…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                state.quickRows.isEmpty() -> Text(
                    "No rates loaded yet — tap \"Refresh rate\" once to build the calculator.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.quickRows.forEach { row ->
                        QuickPinnedRow(
                            row = row,
                            selected = row.currencyCode == state.quickTargetCode,
                            onClick = { onTargetSelected(row.currencyCode) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "Pin currencies (tap to show/hide in the grid)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TICKER_TARGETS.forEach { code ->
                    FilterChip(
                        selected = code in state.quickPins,
                        onClick = { onPinToggled(code) },
                        label = { Text(code) },
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "Tap any result to make it the second input field.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A single pinned-currency result row; selected row = the second dual input field. */
@Composable
private fun QuickPinnedRow(
    row: QuickPinnedQuote,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hoverableScale()
            .clickable(onClick = onClick),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    row.currencyCode,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                val rateLine = row.rate?.let { "1 ${row.baseCode} = ${formatAmount(it)} ${row.currencyCode}" }
                    ?: "rate unavailable"
                Text(
                    rateLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                row.amount?.let { formatAmount(it) } ?: "…",
                style = MaterialTheme.typography.titleLarge,
                color = if (row.amount != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }
    }
}

/** A Material "exposed" dropdown that shows the currency code and its full name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyDropdown(
    label: String,
    selectedCode: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = CURRENCY_OPTIONS.firstOrNull { it.code == selectedCode }
    val display = selected?.let { "${it.code} · ${it.name}" } ?: selectedCode

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = display,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    type = MenuAnchorType.PrimaryNotEditable,
                    enabled = true,
                ),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            CURRENCY_OPTIONS.forEach { option ->
                DropdownMenuItem(
                    text = { Text("${option.code} — ${option.name}") },
                    onClick = {
                        onSelected(option.code)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun FreshnessBadge(
    freshness: RateFreshness?,
    cachedAtEpochMillis: Long?,
) {
    val (text, color) = when (freshness) {
        RateFreshness.LIVE -> "● Live rate" to MaterialTheme.colorScheme.primary
        RateFreshness.CACHED -> {
            val whenCached = cachedAtEpochMillis?.let { " from ${formatTimestamp(it)}" } ?: ""
            "● Offline — showing cached rates$whenCached" to MaterialTheme.colorScheme.tertiary
        }
        RateFreshness.UNAVAILABLE, null -> "● No rate available" to MaterialTheme.colorScheme.error
    }
    Text(text, style = MaterialTheme.typography.labelMedium, color = color)
}

/** "08/24 21:15"-style local timestamp for the offline banner. */
private fun formatTimestamp(epochMillis: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMillis)
        .toLocalDateTime(TimeZone.currentSystemDefault())
    val mm = (dt.month.ordinal + 1).toString().padStart(2, '0')
    val dd = dt.dayOfMonth.toString().padStart(2, '0')
    val hh = dt.hour.toString().padStart(2, '0')
    val min = dt.minute.toString().padStart(2, '0')
    return "$mm/$dd $hh:$min"
}

/** Show big amounts with thousands separators and up to 2 decimal places. */
private fun formatAmount(value: Double): String {
    val rounded = round(value * 100) / 100
    val asString = if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
    return asString
}
