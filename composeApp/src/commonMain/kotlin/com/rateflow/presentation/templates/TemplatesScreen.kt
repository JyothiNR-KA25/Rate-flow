package com.rateflow.presentation.templates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.ScrollableDialogContent
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

private val templateVariables = listOf(
    "fts",
    "gs_rate",
    "transaction_type",
    "adjusted_rate",
    "buy_rate",
    "sell_rate",
    "source_name",
    "date",
    "time",
)

@Composable
fun TemplatesScreen(
    state: RateFlowUiState,
    onSave: (MessageTemplate) -> Unit,
    onDuplicate: (MessageTemplate) -> Unit,
    onCreate: (String, TransactionType) -> Unit,
) {
    var selectedId by remember { mutableStateOf(state.templates.firstOrNull()?.id) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var mobileEditor by remember { mutableStateOf(false) }
    val selected = state.templates.firstOrNull { it.id == selectedId } ?: state.templates.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= RateFlowBreakpoints.splitPane
        val pagePadding = rateFlowPagePadding(maxWidth)
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.width(340.dp).verticalScroll(rememberScrollState()).padding(pagePadding),
                    verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
                ) {
                    PageHeader(
                        "Templates",
                        "Generated message formats",
                        trailing = {
                            Button(onClick = { showCreateDialog = true }) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Text("New")
                            }
                        },
                    )
                    Spacer(Modifier.height(RateFlowSpacing.small))
                    if (state.templates.isEmpty()) {
                        EmptyState(Icons.AutoMirrored.Outlined.TextSnippet, "No templates", "Create a BUY or SELL template.")
                    } else {
                        state.templates.forEach { template ->
                            TemplateListItem(template, selected?.id == template.id) { selectedId = template.id }
                        }
                    }
                }
                TemplateEditor(selected, onSave, onDuplicate, Modifier.weight(1f))
            }
        } else if (mobileEditor && selected != null) {
            TemplateEditor(
                selected,
                onSave,
                onDuplicate,
                Modifier.fillMaxSize(),
                onBack = { mobileEditor = false },
            )
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding)) {
                PageHeader(
                    "Templates",
                    "Generated message formats",
                    trailing = { Button(onClick = { showCreateDialog = true }) { Text("New") } },
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                state.templates.forEach { template ->
                    TemplateListItem(template, selected?.id == template.id) {
                        selectedId = template.id
                        mobileEditor = true
                    }
                    Spacer(Modifier.height(RateFlowSpacing.small))
                }
                if (state.templates.isEmpty()) {
                    EmptyState(Icons.AutoMirrored.Outlined.TextSnippet, "No templates", "Create a BUY or SELL template.")
                }
            }
        }
    }
    if (showCreateDialog) {
        CreateTemplateDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, type ->
                onCreate(name, type)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun TemplateListItem(template: MessageTemplate, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(RateFlowSpacing.medium)) {
            Text(template.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
                StatusBadge(template.transactionType.name, StatusTone.INFORMATION)
            }
            Spacer(Modifier.height(RateFlowSpacing.xSmall))
            Text(
                "v${template.version}  •  ${if (template.isActive) "Active" else "Inactive"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TemplateEditor(
    template: MessageTemplate?,
    onSave: (MessageTemplate) -> Unit,
    onDuplicate: (MessageTemplate) -> Unit,
    modifier: Modifier,
    includePadding: Boolean = true,
    onBack: (() -> Unit)? = null,
) {
    if (template == null) {
        EmptyState(Icons.AutoMirrored.Outlined.TextSnippet, "Select a template", "Choose a template to edit its generated content.", modifier)
        return
    }
    var name by remember { mutableStateOf(template.name) }
    var content by remember { mutableStateOf(template.content) }
    var active by remember { mutableStateOf(template.isActive) }
    var demonstrationOnly by remember { mutableStateOf(template.isDemonstration) }
    LaunchedEffect(template.id, template.version) {
        name = template.name
        content = template.content
        active = template.isActive
        demonstrationOnly = template.isDemonstration
    }
    val draft = template.copy(name = name, content = content, isActive = active, isDemonstration = demonstrationOnly)
    val validation = DeterministicTemplateEngine().validate(draft)
    val preview = DeterministicTemplateEngine().render(
        draft.copy(isActive = true),
        mapOf(
            "fts" to "2650",
            "gs_rate" to "85.50",
            "transaction_type" to template.transactionType.name,
            "adjusted_rate" to if (template.transactionType == TransactionType.BUY) "9900.00" else "10100.00",
            "buy_rate" to "9900.00",
            "sell_rate" to "10100.00",
            "source_name" to "Bullion Desk",
            "date" to "2026-12-13",
            "time" to "10:30",
        ),
    )
    BoxWithConstraints(modifier) {
        val pagePadding = if (includePadding) rateFlowPagePadding(maxWidth) else 0.dp
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
        ) {
            if (onBack != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to templates") }
                    Text("Edit template", style = MaterialTheme.typography.headlineMedium)
                }
            } else {
                Text("Template editor", style = MaterialTheme.typography.headlineMedium)
            }
            Text("Version ${template.version}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Active", style = MaterialTheme.typography.titleMedium)
                Switch(active, { active = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Test-only", style = MaterialTheme.typography.titleMedium)
                Switch(demonstrationOnly, { demonstrationOnly = it })
            }
        OutlinedTextField(name, { name = it }, label = { Text("Template name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Available variables", style = MaterialTheme.typography.labelLarge)
        WrappingRow {
            templateVariables.forEach { variable ->
                OutlinedButton(onClick = { content += "{{$variable}}" }) { Text(variable) }
            }
        }
        OutlinedTextField(
            content,
            { content = it },
            label = { Text("Generated message content") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 6,
            supportingText = {
                Text(
                    validation.issues.joinToString(" ") { it.message }.ifBlank { "All variables are recognized." },
                    color = if (validation.issues.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
            },
        )
        Text("Live preview", style = MaterialTheme.typography.titleMedium)
        Card(
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(0.dp),
        ) {
            Text(preview.content ?: "Resolve template validation errors to preview.", Modifier.fillMaxWidth().padding(RateFlowSpacing.medium))
        }
        WrappingRow {
            Button(
                onClick = { onSave(draft.copy(version = template.version + 1)) },
                enabled = name.isNotBlank() && validation.issues.isEmpty(),
            ) { Text("Save version") }
            OutlinedButton(onClick = { onDuplicate(template) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                Text("Duplicate")
            }
        }
        Text(
            "Original incoming text cannot be inserted into templates.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RateFlowSpacing.medium))
        }
    }
}

@Composable
private fun CreateTemplateDialog(onDismiss: () -> Unit, onCreate: (String, TransactionType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.BUY) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create template") },
        text = {
            ScrollableDialogContent {
                OutlinedTextField(name, { name = it }, label = { Text("Template name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                WrappingRow {
                    FilterChip(type == TransactionType.BUY, { type = TransactionType.BUY }, label = { Text("BUY") })
                    FilterChip(type == TransactionType.SELL, { type = TransactionType.SELL }, label = { Text("SELL") })
                }
            }
        },
        confirmButton = { Button(onClick = { onCreate(name, type) }, enabled = name.isNotBlank()) { Text("Create inactive") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}