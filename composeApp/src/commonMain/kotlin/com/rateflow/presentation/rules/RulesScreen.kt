package com.rateflow.presentation.rules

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.LabeledValue
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

@Composable
fun RulesScreen(state: RateFlowUiState, onSave: (CalculationRuleDefinition, String, Int) -> Unit) {
    var selectedId by remember { mutableStateOf(state.calculationRules.firstOrNull()?.id) }
    val selected = state.calculationRules.firstOrNull { it.id == selectedId } ?: state.calculationRules.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 900.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                RuleList(state, selected?.id, { selectedId = it }, Modifier.width(360.dp))
                RuleEditor(selected, onSave, Modifier.weight(1f))
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(RateFlowSpacing.large), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large)) {
                item { PageHeader("Calculation rules", "Temporary demonstration strategies; production activation is disabled") }
                items(state.calculationRules, key = { it.id }) { rule ->
                    RuleListItem(rule, selected?.id == rule.id) { selectedId = rule.id }
                }
                item { RuleEditor(selected, onSave, Modifier.fillMaxWidth(), includeHeader = false) }
            }
        }
    }
}

@Composable
private fun RuleList(state: RateFlowUiState, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.padding(RateFlowSpacing.large), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
        item {
            PageHeader("Calculation rules", "Production formulas are not configured")
            Spacer(Modifier.height(RateFlowSpacing.medium))
        }
        if (state.calculationRules.isEmpty()) {
            item { EmptyState(Icons.Outlined.Calculate, "No rules configured", "Restore demonstration configuration in Settings.") }
        } else {
            items(state.calculationRules, key = { it.id }) { rule ->
                RuleListItem(rule, selectedId == rule.id) { onSelect(rule.id) }
            }
        }
    }
}

@Composable
private fun RuleListItem(rule: CalculationRuleDefinition, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(RateFlowSpacing.medium)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(rule.name, style = MaterialTheme.typography.titleMedium)
                StatusBadge(rule.transactionType.name, if (rule.transactionType == TransactionType.BUY) StatusTone.SUCCESS else StatusTone.INFORMATION)
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text("Adjustment ${rule.adjustment.toPlainString()}  •  v${rule.version}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RuleEditor(
    rule: CalculationRuleDefinition?,
    onSave: (CalculationRuleDefinition, String, Int) -> Unit,
    modifier: Modifier,
    includeHeader: Boolean = true,
) {
    if (rule == null) {
        EmptyState(Icons.Outlined.Calculate, "Select a rule", "Choose a demonstration rule to inspect and test it.", modifier)
        return
    }
    var adjustment by remember { mutableStateOf(rule.adjustment.toPlainString()) }
    var precision by remember { mutableStateOf(rule.decimalPrecision) }
    LaunchedEffect(rule.id, rule.version) {
        adjustment = rule.adjustment.toPlainString()
        precision = rule.decimalPrecision
    }
    val preview = runCatching {
        val original = FixedDecimal.parse("85.50")
        val delta = FixedDecimal.parse(adjustment)
        (if (rule.transactionType == TransactionType.BUY) original + delta else original - delta)
            .rounded(precision)
            .toPlainString()
    }.getOrNull()

    Column(modifier.padding(RateFlowSpacing.large), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large)) {
        if (includeHeader) PageHeader(rule.name, "Rule version ${rule.version}", trailing = { StatusBadge("DEMONSTRATION", StatusTone.WARNING) })
        OutlinedTextField(
            value = adjustment,
            onValueChange = { adjustment = it },
            label = { Text("Adjustment value") },
            supportingText = { Text(if (rule.transactionType == TransactionType.BUY) "Added to the source rate" else "Subtracted from the source rate") },
            singleLine = true,
        )
        Column {
            Text("Decimal precision", style = MaterialTheme.typography.labelLarge)
            Row {
                IconButton(onClick = { precision = (precision - 1).coerceAtLeast(0) }) { Icon(Icons.Outlined.Remove, "Decrease precision") }
                Text(precision.toString(), Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = { precision = (precision + 1).coerceAtMost(6) }) { Icon(Icons.Outlined.Add, "Increase precision") }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    Icon(Icons.Outlined.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Test calculation", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                LabeledValue("Original sample rate", "85.50")
                Spacer(Modifier.height(RateFlowSpacing.small))
                LabeledValue("Result", preview ?: "Invalid adjustment")
            }
        }
        Button(onClick = { onSave(rule, adjustment, precision) }, enabled = preview != null) { Text("Save demonstration rule") }
        Text(
            "Saving this rule does not enable production processing or sending.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}