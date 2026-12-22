package com.rateflow.presentation.destinations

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.rateflow.presentation.components.ScrollableDialogContent
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun DestinationsScreen(
    state: RateFlowUiState,
    onToggle: (String, Boolean) -> Unit,
    onAdd: (String, String, ConversationType) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<ConversationType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    val filtered = state.destinations.filter { destination ->
        (search.isBlank() || destination.label.contains(search, ignoreCase = true) || destination.displayName.contains(search, ignoreCase = true)) &&
            (filter == null || destination.type == filter)
    }

    BoxWithConstraints {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
        ) {
        item {
            PageHeader(
                title = "Destinations",
                subtitle = "Choose intended chats for reviewed messages.",
                trailing = {
                    Button(onClick = { showAddDialog = true }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Add")
                    }
                },
            )
        }
        item {
            SearchField(search, { search = it }, "Search destinations", Modifier.fillMaxWidth())
        }
        item {
            WrappingRow {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("All") })
                FilterChip(selected = filter == ConversationType.GROUP, onClick = { filter = ConversationType.GROUP }, label = { Text("Groups") })
                FilterChip(selected = filter == ConversationType.INDIVIDUAL, onClick = { filter = ConversationType.INDIVIDUAL }, label = { Text("Individuals") })
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyState(
                    Icons.AutoMirrored.Outlined.Chat,
                    "No destinations configured",
                    "Add a destination to continue processing.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { destination ->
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
                        Column(Modifier.weight(1f)) {
                            Text(destination.label, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            Text(destination.displayName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            WrappingRow {
                                StatusBadge(destination.type.name, StatusTone.NEUTRAL)
                                StatusBadge(
                                    if (destination.isActive) "ACTIVE" else "INACTIVE",
                                    if (destination.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                                )
                            }
                        }
                        Switch(
                            checked = destination.isActive,
                            onCheckedChange = { onToggle(destination.id, it) },
                        )
                    }
                }
            }
        }
        }
    }

    if (showAddDialog) {
        AddDestinationDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { label, name, type ->
                onAdd(label, name, type)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun AddDestinationDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, ConversationType) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ConversationType.GROUP) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add destination") },
        text = {
            ScrollableDialogContent {
                Text("Use a short label. You will still verify the recipient in WhatsApp.")
                OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(displayName, { displayName = it }, label = { Text("WhatsApp name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                WrappingRow {
                    FilterChip(selected = type == ConversationType.GROUP, onClick = { type = ConversationType.GROUP }, label = { Text("Group") })
                    FilterChip(selected = type == ConversationType.INDIVIDUAL, onClick = { type = ConversationType.INDIVIDUAL }, label = { Text("Individual") })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onAdd(label, displayName, type) }, enabled = label.isNotBlank() && displayName.isNotBlank()) {
                Text("Add destination")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
