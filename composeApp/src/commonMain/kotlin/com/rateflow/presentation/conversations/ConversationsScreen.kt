package com.rateflow.presentation.conversations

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
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.ConversationType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

@Composable
fun ConversationsScreen(
    state: RateFlowUiState,
    onToggle: (String, Boolean) -> Unit,
    onAdd: (String, ConversationType) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ConversationType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    val filtered = state.conversations.filter { conversation ->
        (search.isBlank() || conversation.displayName.contains(search, ignoreCase = true)) &&
            (filter == null || conversation.type == filter)
    }

    LazyColumn(
        modifier = Modifier.padding(RateFlowSpacing.large),
        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
    ) {
        item {
            PageHeader(
                title = "Monitored conversations",
                subtitle = "Only explicitly enabled identities are eligible for notification processing",
                trailing = {
                    Button(onClick = { showAddDialog = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Configure")
                    }
                },
            )
        }
        item {
            SearchField(search, { search = it }, "Search conversations", Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                FilterChip(selected = filter == ConversationType.GROUP, onClick = { filter = ConversationType.GROUP }, label = { Text("Groups") })
                FilterChip(selected = filter == ConversationType.INDIVIDUAL, onClick = { filter = ConversationType.INDIVIDUAL }, label = { Text("Individuals") })
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    Icons.AutoMirrored.Outlined.Chat,
                    "No conversations found",
                    if (state.conversations.isEmpty()) {
                        "Android can discover names from available notification metadata, or you can add a disabled configuration for later verification."
                    } else {
                        "No configured conversations match the current search and filter."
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
                    Row(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
                    ) {
                        Icon(
                            if (conversation.type == ConversationType.GROUP) Icons.Outlined.Group else Icons.AutoMirrored.Outlined.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(conversation.displayName, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                StatusBadge(conversation.type.name, StatusTone.NEUTRAL)
                                StatusBadge(if (conversation.isEnabled) "MONITORED" else "IGNORED", if (conversation.isEnabled) StatusTone.SUCCESS else StatusTone.NEUTRAL)
                            }
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            Text(
                                conversation.lastObservedAtEpochMillis?.let { "Last observed: $it" }
                                    ?: "No verified notification observed yet",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = conversation.isEnabled,
                            onCheckedChange = { onToggle(conversation.id, it) },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddConversationDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, type ->
                onAdd(name, type)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun AddConversationDialog(onDismiss: () -> Unit, onAdd: (String, ConversationType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ConversationType.GROUP) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure conversation") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium)) {
                Text("Add a disabled local identity. Enable it only after matching it to observed Android notification metadata.")
                OutlinedTextField(name, { name = it }, label = { Text("Display name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    FilterChip(selected = type == ConversationType.GROUP, onClick = { type = ConversationType.GROUP }, label = { Text("Group") })
                    FilterChip(selected = type == ConversationType.INDIVIDUAL, onClick = { type = ConversationType.INDIVIDUAL }, label = { Text("Individual") })
                }
            }
        },
        confirmButton = { Button(onClick = { onAdd(name, type) }, enabled = name.isNotBlank()) { Text("Add disabled") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}