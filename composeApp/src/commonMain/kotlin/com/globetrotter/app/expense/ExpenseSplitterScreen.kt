package com.globetrotter.app.expense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import com.globetrotter.app.ui.DangerTextButton
import com.globetrotter.app.ui.hoverableScale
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
import kotlin.math.round

@Composable
fun ExpenseSplitterScreen(viewModel: ExpenseViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()

    var label by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(state.homeCurrency) }
    var paidBy by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    val labelValid = label.isNotBlank()
    val amountValid = amount.toDoubleOrNull() != null && (amount.toDoubleOrNull() ?: 0.0) > 0.0
    val currencyValid = currency.isNotBlank()
    val paidByValid = paidBy.isNotBlank()
    val formValid = labelValid && amountValid && currencyValid && paidByValid

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Trip Expense Splitter",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = state.homeCurrency,
            onValueChange = viewModel::setHomeCurrency,
            label = { Text("Home currency") },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))
        Text(
            "Add expense",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )

        OutlinedTextField(
            value = label,
            onValueChange = {
                label = it
                showErrors = false
            },
            label = { Text("What was it for?") },
            isError = showErrors && !labelValid,
            supportingText = {
                if (showErrors && !labelValid) {
                    Text("Please enter a label", color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row {
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = it
                    showErrors = false
                },
                label = { Text("Amount") },
                isError = showErrors && !amountValid,
                supportingText = {
                    if (showErrors && !amountValid) {
                        Text("Enter a number > 0", color = MaterialTheme.colorScheme.error)
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = currency,
                onValueChange = {
                    currency = it
                    showErrors = false
                },
                label = { Text("Currency") },
                isError = showErrors && !currencyValid,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = paidBy,
            onValueChange = {
                paidBy = it
                showErrors = false
            },
            label = { Text("Paid by") },
            isError = showErrors && !paidByValid,
            supportingText = {
                if (showErrors && !paidByValid) {
                    Text("Who paid?", color = MaterialTheme.colorScheme.error)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = {
                if (formValid) {
                    viewModel.addExpense(
                        label.trim(),
                        amount.toDoubleOrNull() ?: 0.0,
                        currency.uppercase(),
                        paidBy.trim(),
                    )
                    label = ""
                    amount = ""
                    paidBy = ""
                    showErrors = false
                } else {
                    showErrors = true
                }
            },
            modifier = Modifier.fillMaxWidth().hoverableScale(),
        ) { Text("Add expense") }

        state.errorMessage?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(Modifier.height(16.dp))
        Divider()
        Spacer(Modifier.height(8.dp))

        state.summary?.let { summary ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                "Split summary",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "even split · ${summary.homeCurrencyCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            "${formatMoney(summary.totalInHomeCurrency)} ${summary.homeCurrencyCode}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Divider()
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Per person", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${formatMoney(summary.perPersonShare)} ${summary.homeCurrencyCode}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Balances",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        summary.balances.forEach { (person, balance) ->
                            BalanceRow(
                                person = person,
                                balance = balance,
                                code = summary.homeCurrencyCode,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (state.settlements.isNotEmpty()) {
                Text(
                    "Each person's share, in their own currency",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.settlements.forEach { s ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text(s.person, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        SettlementAmountRow(
                                            label = "Share",
                                            value = "${formatMoney(s.sharePreferredCurrency)} ${s.preferredCurrency}",
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        val verdict = if (s.balancePreferredCurrency >= 0) "is owed" else "owes"
                                        SettlementAmountRow(
                                            label = "Settle ($verdict)",
                                            value = "${formatMoney(kotlin.math.abs(s.balancePreferredCurrency))} ${s.preferredCurrency}",
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        if (s.usedFreshness == RateFreshness.CACHED) {
                                            Text(
                                                "using cached rate",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    SettleCurrencyDropdown(
                                        selectedCode = s.preferredCurrency,
                                        onSelected = { viewModel.setPersonCurrency(s.person, it) },
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (state.expenses.isNotEmpty()) {
            Text(
                "Logged expenses",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.expenses.forEach { expense ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(expense.label, style = MaterialTheme.typography.bodyLarge)
                            Text("Paid by ${expense.paidBy}", style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${expense.amount} ${expense.currencyCode}")
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Divider()
        Spacer(Modifier.height(12.dp))

        Text(
            "Export & import trip data",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Export a CSV for spreadsheets, or a shareable JSON string a friend can import on their own device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = viewModel::exportTripCsv,
                modifier = Modifier.hoverableScale(),
            ) { Text("Export CSV") }
            OutlinedButton(
                onClick = viewModel::exportTripJson,
                modifier = Modifier.hoverableScale(),
            ) { Text("Export JSON") }
            OutlinedButton(
                onClick = {
                    if (state.expenses.isNotEmpty()) {
                        importText = ""
                        showImportDialog = true
                    } else {
                        viewModel.transferMessage("Add or import an expense before sharing trip data.")
                    }
                },
                modifier = Modifier.hoverableScale(),
            ) { Text("Import") }
        }

        AnimatedVisibility(
            visible = state.transferMessage != null,
            enter = fadeIn(tween(300)),
        ) {
            state.transferMessage?.let { message ->
                Spacer(Modifier.height(10.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (message.startsWith("Couldn't") || message.startsWith("Your platform")) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                    ),
                ) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
    }

    if (showImportDialog) {
        ImportTripDialog(
            importText = importText,
            onTextChanged = { importText = it },
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                showImportDialog = false
                viewModel.importTrip(raw)
            },
        )
    }
}

/** Dialog where the user pastes a Globetrotter JSON (or CSV) string to import a friend's trip. */
@Composable
private fun ImportTripDialog(
    importText: String,
    onTextChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import trip data") },
        text = {
            Column {
                Text(
                    "Paste the JSON (or CSV) you received, then tap Import. Your existing expenses are kept.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = importText,
                    onValueChange = onTextChanged,
                    label = { Text("Globetrotter JSON or CSV") },
                    placeholder = { Text("{\"format\":\"globetrotter-trip\", ...") },
                    modifier = Modifier.fillMaxWidth().height(140.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onImport(importText) },
                enabled = importText.isNotBlank(),
            ) { Text("Import") }
        },
        dismissButton = {
            DangerTextButton(onClick = onDismiss) { tint -> Text("Cancel", color = tint) }
        },
    )
}

/** A single per-person balance row in the split-summary card (positive = owed). */
@Composable
private fun BalanceRow(person: String, balance: Double, code: String) {
    val owed = balance >= 0
    val color = if (owed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(person, style = MaterialTheme.typography.bodyMedium)
        Text(
            "${if (owed) "is owed" else "owes"} ${formatMoney(kotlin.math.abs(balance))} $code",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

/** One line in a person's settlement card: a left label and the amount pushed to the far right. */
@Composable
private fun SettlementAmountRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Compact exposed dropdown for choosing which currency a person settles in. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettleCurrencyDropdown(
    selectedCode: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = CURRENCY_OPTIONS.firstOrNull { it.code == selectedCode }?.name ?: selectedCode

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedButton(
            onClick = {},
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true),
        ) {
            Text("$selectedCode · $selected")
        }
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

/** Rounds to 2 decimals and drops a trailing ".0" so 10.00 shows as "10". */
private fun formatMoney(value: Double): String {
    val rounded = round(value * 100) / 100
    return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString() else rounded.toString()
}
