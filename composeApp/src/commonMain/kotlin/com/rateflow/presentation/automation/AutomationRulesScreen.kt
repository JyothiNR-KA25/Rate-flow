package com.rateflow.presentation.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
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
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.workflow.AutomationRuleMatcher
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun AutomationRulesScreen(
    state: RateFlowUiState,
    onCreate: () -> Unit,
    onSave: (AutomationRuleDefinition) -> Unit,
    onDelete: (String) -> Unit,
) {
    var selectedId by remember { mutableStateOf(state.automationRules.firstOrNull()?.id) }
    var mobileEditor by remember { mutableStateOf(false) }
    val selected = state.automationRules.firstOrNull { it.id == selectedId } ?: state.automationRules.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= RateFlowBreakpoints.splitPane) {
            Row(Modifier.fillMaxSize()) {
                RuleList(state, selected?.id, { selectedId = it }, onCreate, Modifier.width(340.dp))
                AutomationRuleEditor(selected, state, onSave, onDelete, Modifier.weight(1f))
            }
        } else if (mobileEditor && selected != null) {
            AutomationRuleEditor(
                selected,
                state,
                onSave,
                { id -> onDelete(id); mobileEditor = false },
                Modifier.fillMaxSize(),
                onBack = { mobileEditor = false },
            )
        } else {
            RuleList(
                state,
                selected?.id,
                { id -> selectedId = id; mobileEditor = true },
                onCreate,
                Modifier.fillMaxSize(),
            )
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
    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            Modifier.fillMaxSize().padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
        ) {
        item {
            PageHeader(
                "Automation rules",
                "Route matched notifications to the right output.",
                trailing = { Button(onClick = onCreate) { Icon(Icons.Outlined.Add, null); Text("New") } },
            )
            Spacer(Modifier.height(RateFlowSpacing.medium))
        }
        if (state.automationRules.isEmpty()) {
            item { EmptyState(Icons.AutoMirrored.Outlined.Rule, "No automation rules", "Create a rule after adding calculations and templates.") }
        } else {
            items(state.automationRules, key = { it.id }) { rule ->
                RuleListItem(rule, selectedId == rule.id) { onSelect(rule.id) }
            }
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
            Text(rule.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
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
    onBack: (() -> Unit)? = null,
) {
    if (rule == null) {
        EmptyState(Icons.AutoMirrored.Outlined.Rule, "Select an automation rule", "Choose an existing rule or create a new one.", modifier)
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

    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        val compact = maxWidth < RateFlowBreakpoints.compact
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium),
        ) {
        if (includeHeader) {
            if (onBack != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to rules") }
                    Text("Edit automation", style = MaterialTheme.typography.headlineMedium)
                }
            } else {
                PageHeader("Rule editor", "Deterministic local routing")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Active", style = MaterialTheme.typography.titleMedium)
            Switch(draft.isActive, { draft = draft.copy(isActive = it) })
        }
        OutlinedTextField(draft.name, { draft = draft.copy(name = it) }, label = { Text("Rule name") }, modifier = Modifier.fillMaxWidth())
        SectionHeader("Match", "Choose the source and message conditions")
        SelectionRow("Source conversation", (listOf<String?>(null) + state.conversations.map { it.id }), draft.sourceConversationId, { id ->
            id?.let { sourceId -> state.conversations.firstOrNull { it.id == sourceId }?.displayName } ?: "Any source"
        }) { draft = draft.copy(sourceConversationId = it) }
        OutlinedTextField(includeText, { includeText = it }, label = { Text("Include keywords") }, modifier = Modifier.fillMaxWidth())
        WrappingRow {
            KeywordMatchMode.entries.forEach { mode ->
                FilterChip(draft.keywordMatchMode == mode, { draft = draft.copy(keywordMatchMode = mode) }, label = { Text(mode.name) })
            }
        }
        OutlinedTextField(excludeText, { excludeText = it }, label = { Text("Exclude keywords") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            draft.contentRegex.orEmpty(),
            { draft = draft.copy(contentRegex = it.ifBlank { null }) },
            label = { Text("Content pattern (optional)") },
            supportingText = { Text(regexIssue?.message ?: "Restricted safe pattern, up to 256 characters") },
            isError = regexIssue != null,
            modifier = Modifier.fillMaxWidth(),
        )
        SectionHeader("Extract", "Labels and accepted input range")
        OutlinedTextField(ftsText, { ftsText = it }, label = { Text("FTS labels") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(gsText, { gsText = it }, label = { Text("G/S Rate labels") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            stripTokensText,
            { stripTokensText = it },
            label = { Text("Text to remove") },
            modifier = Modifier.fillMaxWidth(),
        )
        if (compact) {
            Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                InputBoundField("Minimum input", minimumText, { minimumText = it }, minimumText.isNotBlank() && minimumValue == null, Modifier.fillMaxWidth())
                InputBoundField("Maximum input", maximumText, { maximumText = it }, maximumText.isNotBlank() && maximumValue == null, Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                InputBoundField("Minimum input", minimumText, { minimumText = it }, minimumText.isNotBlank() && minimumValue == null, Modifier.weight(1f))
                InputBoundField("Maximum input", maximumText, { maximumText = it }, maximumText.isNotBlank() && maximumValue == null, Modifier.weight(1f))
            }
        }
        SectionHeader("Route", "Calculation, template, and destination")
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
        WrappingRow {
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
        Spacer(Modifier.height(RateFlowSpacing.medium))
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
        WrappingRow {
            options.forEach { option ->
                FilterChip(selected == option, { onSelect(option) }, label = { Text(display(option)) })
            }
        }
    }
}

@Composable
private fun InputBoundField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier,
) {
    OutlinedTextField(
        value,
        onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        modifier = modifier,
    )
}

private fun String.toListValues(): List<String> =
    split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()