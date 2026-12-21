package com.rateflow.presentation.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.workflow.AutomationRuleMatcher
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

@Composable
fun AutomationRulesScreen(
    state: RateFlowUiState,
    onCreate: () -> Unit,
    onSave: (AutomationRuleDefinition) -> Unit,
    onDelete: (String) -> Unit,
) {
    var selectedId by remember { mutableStateOf(state.automationRules.firstOrNull()?.id) }
    val selected = state.automationRules.firstOrNull { it.id == selectedId } ?: state.automationRules.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 980.dp) {
            Row(Modifier.fillMaxSize()) {
                RuleList(state, selected?.id, { selectedId = it }, onCreate, Modifier.width(360.dp))
                AutomationRuleEditor(selected, state, onSave, onDelete, Modifier.weight(1f))
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(RateFlowSpacing.large),
                verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
            ) {
                item {
                    PageHeader(
                        "Automation rules",
                        "Deterministic source filtering, extraction, routing, and conflict priority",
                        trailing = { Button(onClick = onCreate) { Icon(Icons.Outlined.Add, null); Text("New") } },
                    )
                }
                items(state.automationRules, key = { it.id }) { rule ->
                    RuleListItem(rule, selected?.id == rule.id) { selectedId = rule.id }
                }
                item { AutomationRuleEditor(selected, state, onSave, onDelete, Modifier.fillMaxWidth(), false) }
            }
        }
    }
}

@Composable
private fun RuleList(
    state: RateFlowUiState,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier,
) {
    LazyColumn(modifier.padding(RateFlowSpacing.large), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
        item {
            PageHeader(
                "Automation rules",
                "Highest matching priority wins; conflicting peers require review",
                trailing = { Button(onClick = onCreate) { Icon(Icons.Outlined.Add, null); Text("New") } },
            )
            Spacer(Modifier.height(RateFlowSpacing.medium))
        }
        if (state.automationRules.isEmpty()) {
            item { EmptyState(Icons.AutoMirrored.Outlined.Rule, "No automation rules", "Create a rule after configuring calculation rules and templates.") }
        } else {
            items(state.automationRules, key = { it.id }) { rule ->
                RuleListItem(rule, selectedId == rule.id) { onSelect(rule.id) }
            }
        }
    }
}

@Composable
private fun RuleListItem(rule: AutomationRuleDefinition, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(RateFlowSpacing.medium)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(rule.name, style = MaterialTheme.typography.titleMedium)
                StatusBadge(if (rule.isActive) "ACTIVE" else "INACTIVE", if (rule.isActive) StatusTone.SUCCESS else StatusTone.NEUTRAL)
            }
            Text("Priority ${rule.priority} • v${rule.version}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AutomationRuleEditor(
    rule: AutomationRuleDefinition?,
    state: RateFlowUiState,
    onSave: (AutomationRuleDefinition) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier,
    includeHeader: Boolean = true,
) {
    if (rule == null) {
        EmptyState(Icons.AutoMirrored.Outlined.Rule, "Select an automation rule", "Choose a rule or create a new inactive rule.", modifier)
        return
    }
    var draft by remember { mutableStateOf(rule) }
    var includeText by remember { mutableStateOf(rule.includeKeywords.joinToString(", ")) }
    var excludeText by remember { mutableStateOf(rule.excludeKeywords.joinToString(", ")) }
    var ftsText by remember { mutableStateOf(rule.ftsLabels.joinToString(", ")) }
    var gsText by remember { mutableStateOf(rule.gsRateLabels.joinToString(", ")) }
    var priorityText by remember { mutableStateOf(rule.priority.toString()) }
    var stripTokensText by remember { mutableStateOf(rule.stripTokens.joinToString(", ")) }
    var minimumText by remember { mutableStateOf(rule.minimumInputValue?.toPlainString().orEmpty()) }
    var maximumText by remember { mutableStateOf(rule.maximumInputValue?.toPlainString().orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(rule.id, rule.version) {
        draft = rule
        includeText = rule.includeKeywords.joinToString(", ")
        excludeText = rule.excludeKeywords.joinToString(", ")
        ftsText = rule.ftsLabels.joinToString(", ")
        gsText = rule.gsRateLabels.joinToString(", ")
        priorityText = rule.priority.toString()
        stripTokensText = rule.stripTokens.joinToString(", ")
        minimumText = rule.minimumInputValue?.toPlainString().orEmpty()
        maximumText = rule.maximumInputValue?.toPlainString().orEmpty()
    }
    val regexIssue = AutomationRuleMatcher().validateRegex(draft.contentRegex)
    val selectedCalculation = state.calculationRules.firstOrNull { it.id == draft.calculationRuleId }
    val compatibleTemplates = state.templates.filter {
        selectedCalculation == null || it.transactionType == selectedCalculation.transactionType
    }
    val minimumValue = minimumText.takeIf { it.isNotBlank() }?.let { runCatching { FixedDecimal.parse(it.replace(",", "")) }.getOrNull() }
    val maximumValue = maximumText.takeIf { it.isNotBlank() }?.let { runCatching { FixedDecimal.parse(it.replace(",", "")) }.getOrNull() }
    val boundsValid = (minimumText.isBlank() || minimumValue != null) &&
        (maximumText.isBlank() || maximumValue != null) &&
        (minimumValue == null || maximumValue == null || minimumValue <= maximumValue)

    Column(modifier.padding(RateFlowSpacing.large), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium)) {
        if (includeHeader) PageHeader("Rule editor", "All matching inputs are deterministic and local")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Rule enabled", style = MaterialTheme.typography.titleMedium)
            Switch(draft.isActive, { draft = draft.copy(isActive = it) })
        }
        OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text("Rule name") }, modifier = Modifier.fillMaxWidth())
        SelectionRow("Source conversation", (listOf<String?>(null) + state.conversations.map { it.id }), draft.sourceConversationId, { id ->
            id?.let { sourceId -> state.conversations.firstOrNull { it.id == sourceId }?.displayName } ?: "Any source"
        }) { draft = draft.copy(sourceConversationId = it) }
        OutlinedTextField(includeText, { includeText = it }, label = { Text("Included keywords (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
            KeywordMatchMode.entries.forEach { mode ->
                FilterChip(draft.keywordMatchMode == mode, { draft = draft.copy(keywordMatchMode = mode) }, label = { Text(mode.name) })
            }
        }
        OutlinedTextField(excludeText, { excludeText = it }, label = { Text("Excluded keywords (comma-separated)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            draft.contentRegex.orEmpty(),
            { draft = draft.copy(contentRegex = it.ifBlank { null }) },
            label = { Text("Restricted content regex (optional)") },
            supportingText = { Text(regexIssue?.message ?: "Maximum 256 characters; lookarounds, backreferences, and nested quantifiers are blocked.") },
            isError = regexIssue != null,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(ftsText, { ftsText = it }, label = { Text("FTS labels") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(gsText, { gsText = it }, label = { Text("G/S Rate labels") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            stripTokensText,
            { stripTokensText = it },
            label = { Text("Currency/unit text to strip (comma-separated)") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
            OutlinedTextField(
                minimumText,
                { minimumText = it },
                label = { Text("Minimum input (optional)") },
                singleLine = true,
                isError = minimumText.isNotBlank() && minimumValue == null,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                maximumText,
                { maximumText = it },
                label = { Text("Maximum input (optional)") },
                singleLine = true,
                isError = maximumText.isNotBlank() && maximumValue == null,
                modifier = Modifier.weight(1f),
            )
        }
        SelectionRow("Calculation input", CalculationInputField.entries, draft.calculationInputField, { it.name }) {
            draft = draft.copy(calculationInputField = it)
        }
        SelectionRow("BUY/SELL method", TransactionIdentificationMethod.entries, draft.transactionIdentificationMethod, { it.name }) {
            draft = draft.copy(transactionIdentificationMethod = it)
        }
        SelectionRow("Calculation rule", state.calculationRules, selectedCalculation, { it.name }) {
            val template = state.templates.firstOrNull { candidate -> candidate.transactionType == it.transactionType }
            draft = draft.copy(calculationRuleId = it.id, templateId = template?.id ?: draft.templateId)
        }
        SelectionRow("Template", compatibleTemplates, compatibleTemplates.firstOrNull { it.id == draft.templateId }, { it.name }) {
            draft = draft.copy(templateId = it.id)
        }
        SelectionRow("Destination", (listOf<String?>(null) + state.destinations.map { it.id }), draft.destinationConversationId, { id ->
            id?.let { destinationId -> state.destinations.firstOrNull { it.id == destinationId }?.label } ?: "Select during review"
        }) { draft = draft.copy(destinationConversationId = it) }
        OutlinedTextField(priorityText, { priorityText = it.filter(Char::isDigit).take(6) }, label = { Text("Priority") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
            Button(
                onClick = {
                    onSave(
                        draft.copy(
                            includeKeywords = includeText.toListValues(),
                            excludeKeywords = excludeText.toListValues(),
                            ftsLabels = ftsText.toListValues(),
                            gsRateLabels = gsText.toListValues(),
                            priority = priorityText.toIntOrNull() ?: 0,
                            version = draft.version + 1,
                            stripTokens = stripTokensText.toListValues(),
                            minimumInputValue = minimumValue,
                            maximumInputValue = maximumValue,
                        ),
                    )
                },
                enabled = regexIssue == null && boundsValid && draft.name.isNotBlank() && ftsText.toListValues().isNotEmpty(),
            ) { Text("Save rule") }
            OutlinedButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, null); Text("Delete") }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete automation rule?") },
            text = { Text("Existing history remains, but this rule will no longer process new notifications.") },
            confirmButton = { Button(onClick = { onDelete(rule.id); confirmDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun <T> SelectionRow(
    label: String,
    options: List<T>,
    selected: T?,
    display: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.xSmall)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
            options.forEach { option ->
                FilterChip(selected == option, { onSelect(option) }, label = { Text(display(option)) })
            }
        }
    }
}

private fun String.toListValues(): List<String> =
    split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()