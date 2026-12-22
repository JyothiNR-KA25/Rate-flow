package com.rateflow.presentation.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.format.formatEpochMillisForDisplay
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.LabeledValue
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.presentation.components.userFacingStatus
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun HistoryScreen(
    state: RateFlowUiState,
    onReprocess: (notificationId: String, manualTransactionOverride: TransactionType?, manualFts: String, manualGsRate: String) -> Unit,
    onStatusFilterChange: (String?) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var transactionFilter by remember { mutableStateOf<TransactionType?>(null) }
    var overrides by remember { mutableStateOf<Map<String, TransactionType?>>(emptyMap()) }
    var ftsCorrections by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var gsRateCorrections by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val filtered = state.history.filter { item ->
        (search.isBlank() || item.sourceConversation.contains(search, true) || item.status.contains(search, true)) &&
            (state.historyStatusFilter == null || item.status == state.historyStatusFilter) &&
            (transactionFilter == null || item.transactionType == transactionFilter)
    }
    BoxWithConstraints {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
        ) {
        item {
            PageHeader("History", "Processing results, issues, and corrections")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            SearchField(search, { search = it }, "Search conversation or status", Modifier.fillMaxWidth())
            if (state.historyStatusFilter != null) {
                Spacer(Modifier.height(RateFlowSpacing.small))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.small),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text(
                            "Filter: ${userFacingStatus(state.historyStatusFilter)}",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        TextButton(onClick = { onStatusFilterChange(null) }) { Text("Clear") }
                    }
                }
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
                FilterChip(state.historyStatusFilter == null, { onStatusFilterChange(null) }, label = { Text("All statuses") })
                FilterChip(
                    state.historyStatusFilter == "NEEDS_MANUAL_REVIEW",
                    { onStatusFilterChange("NEEDS_MANUAL_REVIEW") },
                    label = { Text("Manual review") },
                )
                FilterChip(
                    state.historyStatusFilter == "INCOMPLETE",
                    { onStatusFilterChange("INCOMPLETE") },
                    label = { Text("Missing data") },
                )
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
                FilterChip(transactionFilter == null, { transactionFilter = null }, label = { Text("All") })
                FilterChip(transactionFilter == TransactionType.BUY, { transactionFilter = TransactionType.BUY }, label = { Text("BUY") })
                FilterChip(transactionFilter == TransactionType.SELL, { transactionFilter = TransactionType.SELL }, label = { Text("SELL") })
                FilterChip(transactionFilter == TransactionType.UNKNOWN, { transactionFilter = TransactionType.UNKNOWN }, label = { Text("Unknown side") })
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyState(Icons.Outlined.History, "No history yet", "Processed notifications will appear here.") }
        } else {
            items(filtered, key = { it.notificationId }) { item ->
                val selectedOverride = overrides[item.notificationId]
                val correctedFts = ftsCorrections[item.notificationId] ?: item.ftsValue.orEmpty()
                val correctedGsRate = gsRateCorrections[item.notificationId] ?: item.gsRateValue.orEmpty()
                var confirmReprocess by remember(item.notificationId) { mutableStateOf(false) }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(Modifier.padding(RateFlowSpacing.medium)) {
                        Text(item.sourceConversation, style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatEpochMillisForDisplay(item.receivedAtEpochMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(RateFlowSpacing.small))
                        WrappingRow {
                            StatusBadge(userFacingStatus(item.status), statusTone(item.status))
                        }
                        Spacer(Modifier.height(RateFlowSpacing.medium))
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            if (maxWidth < RateFlowBreakpoints.compact) {
                                Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                    LabeledValue("Type", item.transactionType.name)
                                    LabeledValue("Source rate", item.originalRate ?: "Unavailable")
                                    LabeledValue("Adjusted rate", item.calculatedRate ?: "Not calculated")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.large)) {
                                    LabeledValue("Type", item.transactionType.name, Modifier.weight(1f))
                                    LabeledValue("Source rate", item.originalRate ?: "Unavailable", Modifier.weight(1f))
                                    LabeledValue("Adjusted rate", item.calculatedRate ?: "Not calculated", Modifier.weight(1f))
                                }
                            }
                        }
                        if (item.issueMessages.isNotBlank()) {
                            Spacer(Modifier.height(RateFlowSpacing.medium))
                            Text(item.issueMessages, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (item.status == "INCOMPLETE" || item.status == "NEEDS_MANUAL_REVIEW") {
                            Spacer(Modifier.height(RateFlowSpacing.medium))
                            Text("Manual reprocess", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(RateFlowSpacing.small))
                            WrappingRow {
                                FilterChip(
                                    selectedOverride == null,
                                    { overrides = overrides + (item.notificationId to null) },
                                    label = { Text("Auto") },
                                )
                                FilterChip(
                                    selectedOverride == TransactionType.BUY,
                                    { overrides = overrides + (item.notificationId to TransactionType.BUY) },
                                    label = { Text("BUY") },
                                )
                                FilterChip(
                                    selectedOverride == TransactionType.SELL,
                                    { overrides = overrides + (item.notificationId to TransactionType.SELL) },
                                    label = { Text("SELL") },
                                )
                            }
                            Spacer(Modifier.height(RateFlowSpacing.small))
                            Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                OutlinedTextField(
                                    value = correctedFts,
                                    onValueChange = { value -> ftsCorrections = ftsCorrections + (item.notificationId to value) },
                                    label = { Text("Corrected FTS") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = correctedGsRate,
                                    onValueChange = { value -> gsRateCorrections = gsRateCorrections + (item.notificationId to value) },
                                    label = { Text("Corrected G/S Rate") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Spacer(Modifier.height(RateFlowSpacing.small))
                            Button(
                                onClick = { confirmReprocess = true },
                                enabled = !item.contentRetained.isNullOrBlank() || correctedFts.isNotBlank() || correctedGsRate.isNotBlank(),
                            ) {
                                Text("Reprocess")
                            }
                            if (item.contentRetained.isNullOrBlank()) {
                                Spacer(Modifier.height(RateFlowSpacing.xSmall))
                                Text(
                                    "Enter corrected values to reprocess this item.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (confirmReprocess) {
                    AlertDialog(
                        onDismissRequest = { confirmReprocess = false },
                        title = { Text("Reprocess with these values?") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                LabeledValue("Transaction", selectedOverride?.name ?: "Auto")
                                LabeledValue("FTS", correctedFts.ifBlank { "Use extracted value" })
                                LabeledValue("G/S Rate", correctedGsRate.ifBlank { "Use extracted value" })
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    onReprocess(item.notificationId, selectedOverride, correctedFts, correctedGsRate)
                                    confirmReprocess = false
                                },
                            ) { Text("Reprocess") }
                        },
                        dismissButton = {
                            TextButton(onClick = { confirmReprocess = false }) { Text("Cancel") }
                        },
                    )
                }
            }
        }
        }
    }
}

private fun statusTone(status: String): StatusTone = when (status) {
    "APPROVED", "USER_CONFIRMED_SENT" -> StatusTone.SUCCESS
    "PENDING_APPROVAL", "NEEDS_MANUAL_REVIEW", "OPENED_IN_WHATSAPP", "PREPARED_IN_WHATSAPP" -> StatusTone.WARNING
    "REJECTED", "PROCESSING_FAILED", "INCOMPLETE" -> StatusTone.ERROR
    else -> StatusTone.NEUTRAL
}