package com.rateflow.presentation.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.LabeledValue
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

@Composable
fun HistoryScreen(state: RateFlowUiState) {
    var search by remember { mutableStateOf("") }
    var transactionFilter by remember { mutableStateOf<TransactionType?>(null) }
    val filtered = state.history.filter { item ->
        (search.isBlank() || item.sourceConversation.contains(search, true) || item.status.contains(search, true)) &&
            (transactionFilter == null || item.transactionType == transactionFilter)
    }
    LazyColumn(
        modifier = Modifier.padding(RateFlowSpacing.large),
        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
    ) {
        item {
            PageHeader("Message history", "Chronological local processing records and failure reasons")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            SearchField(search, { search = it }, "Search conversation or status", Modifier.fillMaxWidth())
            Spacer(Modifier.height(RateFlowSpacing.small))
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                FilterChip(transactionFilter == null, { transactionFilter = null }, label = { Text("All") })
                FilterChip(transactionFilter == TransactionType.BUY, { transactionFilter = TransactionType.BUY }, label = { Text("BUY") })
                FilterChip(transactionFilter == TransactionType.SELL, { transactionFilter = TransactionType.SELL }, label = { Text("SELL") })
                FilterChip(transactionFilter == TransactionType.UNKNOWN, { transactionFilter = TransactionType.UNKNOWN }, label = { Text("Incomplete") })
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyState(Icons.Outlined.History, "No history records", "Run the test console or observe an authorized Android notification.") }
        } else {
            items(filtered, key = { it.notificationId }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(Modifier.padding(RateFlowSpacing.medium)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(item.sourceConversation, style = MaterialTheme.typography.titleMedium)
                                Text(item.receivedAtEpochMillis.toString(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(item.status.replace('_', ' '), statusTone(item.status))
                        }
                        Spacer(Modifier.height(RateFlowSpacing.medium))
                        Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.large)) {
                            LabeledValue("Type", item.transactionType.name, Modifier.weight(1f))
                            LabeledValue("Source rate", item.originalRate ?: "Unavailable", Modifier.weight(1f))
                            LabeledValue("Adjusted rate", item.calculatedRate ?: "Not calculated", Modifier.weight(1f))
                        }
                        if (item.issueMessages.isNotBlank()) {
                            Spacer(Modifier.height(RateFlowSpacing.medium))
                            Text(item.issueMessages, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

private fun statusTone(status: String): StatusTone = when (status) {
    "APPROVED", "USER_CONFIRMED_SENT" -> StatusTone.SUCCESS
    "PENDING_APPROVAL", "PREPARED_IN_WHATSAPP" -> StatusTone.WARNING
    "REJECTED", "PROCESSING_FAILED", "INCOMPLETE" -> StatusTone.ERROR
    else -> StatusTone.NEUTRAL
}