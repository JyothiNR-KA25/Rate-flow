package com.rateflow.presentation.rules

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.material3.Switch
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
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding
import java.math.RoundingMode

@Composable
fun RulesScreen(
    state: RateFlowUiState,
    onSave: (CalculationRuleDefinition, String, Int, String, Boolean) -> Unit,
) {
    var selectedId by remember { mutableStateOf(state.calculationRules.firstOrNull()?.id) }
    var mobileEditor by remember { mutableStateOf(false) }
    val selected = state.calculationRules.firstOrNull { it.id == selectedId } ?: state.calculationRules.firstOrNull()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= RateFlowBreakpoints.splitPane
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                RuleList(state, selected?.id, { selectedId = it }, Modifier.width(340.dp))
                RuleEditor(selected, onSave, Modifier.weight(1f))
            }
        } else if (mobileEditor && selected != null) {
            RuleEditor(selected, onSave, Modifier.fillMaxSize(), onBack = { mobileEditor = false })
        } else {
            RuleList(
                state,
                selected?.id,
                { id -> selectedId = id; mobileEditor = true },
                Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun RuleList(state: RateFlowUiState, selectedId: String?, onSelect: (String) -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(Modifier.fillMaxSize().padding(pagePadding), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
        item {
            PageHeader("Calculation rules", "BUY and SELL formulas")
            Spacer(Modifier.height(RateFlowSpacing.medium))
        }
        if (state.calculationRules.isEmpty()) {
            item { EmptyState(Icons.Outlined.Calculate, "No rules configured", "Restore the default configuration in Settings.") }
        } else {
            items(state.calculationRules, key = { it.id }) { rule ->
                RuleListItem(rule, selectedId == rule.id) { onSelect(rule.id) }
            }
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
            Text(rule.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
                StatusBadge(rule.transactionType.name, if (rule.transactionType == TransactionType.BUY) StatusTone.SUCCESS else StatusTone.INFORMATION)
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text("Factor ${rule.adjustment.toPlainString()}  •  v${rule.version}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RuleEditor(
    rule: CalculationRuleDefinition?,
    onSave: (CalculationRuleDefinition, String, Int, String, Boolean) -> Unit,
    modifier: Modifier,
    includeHeader: Boolean = true,
    onBack: (() -> Unit)? = null,
) {
    if (rule == null) {
        EmptyState(Icons.Outlined.Calculate, "Select a rule", "Choose a rule to inspect and test it.", modifier)
        return
    }
    var adjustment by remember { mutableStateOf(rule.adjustment.toPlainString()) }
    var precision by remember { mutableStateOf(rule.decimalPrecision) }
    var roundingMode by remember { mutableStateOf(rule.roundingMode) }
    var demonstrationOnly by remember { mutableStateOf(rule.isDemonstration) }
    LaunchedEffect(rule.id, rule.version) {
        adjustment = rule.adjustment.toPlainString()
        precision = rule.decimalPrecision
        roundingMode = rule.roundingMode
        demonstrationOnly = rule.isDemonstration
    }
    val preview = runCatching {
        val original = FixedDecimal.parse("10000")
        val factor = FixedDecimal.parse(adjustment)
        val rounded = (original.toPlainString().toBigDecimal() * factor.toPlainString().toBigDecimal())
            .setScale(precision, RoundingMode.valueOf(roundingMode))
        FixedDecimal.parse(rounded.toPlainString())
            .rounded(precision)
            .toPlainString()
    }.getOrNull()

    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
        ) {
        if (includeHeader) {
            if (onBack != null) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to rules") }
                    Text(rule.name, style = MaterialTheme.typography.headlineMedium)
                }
                StatusBadge(if (demonstrationOnly) "TEST-ONLY" else "PRODUCTION", if (demonstrationOnly) StatusTone.WARNING else StatusTone.SUCCESS)
            } else {
                PageHeader(
                    rule.name,
                    "Version ${rule.version}",
                    trailing = {
                        StatusBadge(if (demonstrationOnly) "TEST-ONLY" else "PRODUCTION", if (demonstrationOnly) StatusTone.WARNING else StatusTone.SUCCESS)
                    },
                )
            }
        }
        OutlinedTextField(
            value = adjustment,
            onValueChange = { adjustment = it },
            label = { Text("Formula factor") },
            supportingText = { Text(if (rule.transactionType == TransactionType.BUY) "BUY uses FTS × factor" else "SELL uses FTS × factor") },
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
        Column {
            Text("Rounding mode", style = MaterialTheme.typography.labelLarge)
            WrappingRow {
                listOf("HALF_UP", "HALF_EVEN", "DOWN", "UP", "FLOOR", "CEILING").forEach { mode ->
                    androidx.compose.material3.FilterChip(
                        selected = roundingMode == mode,
                        onClick = { roundingMode = mode },
                        label = { Text(mode) },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("Test-only", style = MaterialTheme.typography.titleMedium)
                Text("Test-only rules cannot be sent.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = demonstrationOnly, onCheckedChange = { demonstrationOnly = it })
        }
        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = MaterialTheme.shapes.medium) {
            Column(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    Icon(Icons.Outlined.Science, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Test calculation", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                LabeledValue("Original sample FTS", "10000")
                Spacer(Modifier.height(RateFlowSpacing.small))
                LabeledValue("Result", preview ?: "Invalid adjustment")
            }
        }
        Button(
            onClick = { onSave(rule, adjustment, precision, roundingMode, demonstrationOnly) },
            enabled = preview != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Save rule")
        }
        Text(
            if (demonstrationOnly) {
                "Test-only rules cannot open WhatsApp."
            } else {
                "Production results still require approval."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RateFlowSpacing.medium))
        }
    }
}