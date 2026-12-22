package com.rateflow.presentation.conversations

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
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.format.formatEpochMillisForDisplay
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun ConversationsScreen(
    state: RateFlowUiState,
    onToggle: (String, Boolean) -> Unit,
    onSetDefaultSide: (String, TransactionType?) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ConversationType?>(null) }
    val filtered = state.conversations.filter { conversation ->
        (search.isBlank() || conversation.displayName.contains(search, ignoreCase = true)) &&
            (filter == null || conversation.type == filter)
    }

    BoxWithConstraints {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
        ) {
        item {
            PageHeader(
                title = "Sources",
                subtitle = "Verify and enable chats discovered from WhatsApp notifications.",
            )
        }
        item {
            SearchField(search, { search = it }, "Search conversations", Modifier.fillMaxWidth())
        }
        item {
            WrappingRow {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                FilterChip(selected = filter == ConversationType.GROUP, onClick = { filter = ConversationType.GROUP }, label = { Text("Groups") })
                FilterChip(selected = filter == ConversationType.INDIVIDUAL, onClick = { filter = ConversationType.INDIVIDUAL }, label = { Text("Individuals") })
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text(
                "Enable a source only after verifying its displayed name.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    Icons.AutoMirrored.Outlined.Chat,
                    "No conversations found",
                    if (state.conversations.isEmpty()) {
                        "Wait for a notification from the required chat. It will appear here disabled for verification."
                    } else {
                        "No sources match this filter."
                    },
                )
            }
        } else {
            items(filtered, key = { it.id }) { conversation ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (conversation.type == ConversationType.GROUP) Icons.Outlined.Group else Icons.AutoMirrored.Outlined.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                conversation.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f).padding(horizontal = RateFlowSpacing.small),
                            )
                            Switch(
                                checked = conversation.isEnabled,
                                onCheckedChange = { onToggle(conversation.id, it) },
                            )
                        }
                        WrappingRow {
                            StatusBadge(conversation.type.name, StatusTone.NEUTRAL)
                            StatusBadge(
                                if (conversation.isEnabled) "MONITORED" else "IGNORED",
                                if (conversation.isEnabled) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                            )
                        }
                        Text("Default side", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        WrappingRow {
                            FilterChip(
                                selected = conversation.defaultTransactionType == null,
                                onClick = { onSetDefaultSide(conversation.id, null) },
                                label = { Text("Auto") },
                            )
                            FilterChip(
                                selected = conversation.defaultTransactionType == TransactionType.BUY,
                                onClick = { onSetDefaultSide(conversation.id, TransactionType.BUY) },
                                label = { Text("BUY") },
                            )
                            FilterChip(
                                selected = conversation.defaultTransactionType == TransactionType.SELL,
                                onClick = { onSetDefaultSide(conversation.id, TransactionType.SELL) },
                                label = { Text("SELL") },
                            )
                        }
                        Text(
                            conversation.lastObservedAtEpochMillis?.let { "Seen ${formatEpochMillisForDisplay(it)}" }
                                ?: "Waiting for a verified notification",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        }
    }
}