package com.rateflow.presentation.testing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.LabeledValue
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

private val validBuyPreset = "FTS: 2650\nG/S Rate: 85.50\nBUY"
private val validSellPreset = "FTS: 2650\nG/S Rate: 85.50\nSELL"
private val incompletePreset = "G/S Rate: 85.50\nBUY"
private val ambiguousPreset = "FTS: 2650\nG/S Rate: 85.50\nBUY SELL"

@Composable
fun TestConsoleScreen(
    state: RateFlowUiState,
    onInputChange: (String) -> Unit,
    onPreset: (String) -> Unit,
    onSetTransactionOverride: (TransactionType?) -> Unit,
    onRun: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.padding(RateFlowSpacing.large),
        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
    ) {
        item { PageHeader("Test console", "Run the complete deterministic pipeline without WhatsApp notifications") }
        item {
            Surface(color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f), shape = MaterialTheme.shapes.medium) {
                Text(
                    "All console records are permanently marked as demonstration data and cannot be prepared for sending.",
                    Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                )
            }
        }
        item {
            Text("Sample presets", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(RateFlowSpacing.small))
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                OutlinedButton(onClick = { onPreset(validBuyPreset) }) { Text("Valid BUY") }
                OutlinedButton(onClick = { onPreset(validSellPreset) }) { Text("Valid SELL") }
                OutlinedButton(onClick = { onPreset(incompletePreset) }) { Text("Missing FTS") }
                OutlinedButton(onClick = { onPreset(ambiguousPreset) }) { Text("Ambiguous") }
            }
        }
        item {
            Text("Manual transaction override (for unresolved/conflicting side)", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(RateFlowSpacing.small))
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                FilterChip(
                    selected = state.testTransactionOverride == null,
                    onClick = { onSetTransactionOverride(null) },
                    label = { Text("Auto") },
                )
                FilterChip(
                    selected = state.testTransactionOverride == TransactionType.BUY,
                    onClick = { onSetTransactionOverride(TransactionType.BUY) },
                    label = { Text("BUY") },
                )
                FilterChip(
                    selected = state.testTransactionOverride == TransactionType.SELL,
                    onClick = { onSetTransactionOverride(TransactionType.SELL) },
                    label = { Text("SELL") },
                )
            }
        }
        item {
            OutlinedTextField(
                value = state.testInput,
                onValueChange = onInputChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Synthetic incoming message") },
                minLines = 7,
                maxLines = 12,
            )
            Spacer(Modifier.height(RateFlowSpacing.medium))
            Button(onClick = onRun, enabled = !state.isBusy && state.testInput.isNotBlank()) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                Text(if (state.isBusy) "Processing" else "Run processing")
            }
        }
        state.lastTestResult?.let { result ->
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionHeader("Pipeline result", result.disposition.name.replace('_', ' '))
                    StatusBadge(
                        result.disposition.name.replace('_', ' '),
                        if (result.generatedMessage != null) StatusTone.SUCCESS else StatusTone.ERROR,
                    )
                }
            }
            item {
                BoxWithConstraints {
                    if (maxWidth >= 720.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium)) {
                            ResultPanel("Extracted data", Modifier.weight(1f)) {
                                LabeledValue("Transaction", result.parseResult?.transactionType?.name ?: "Unavailable")
                                LabeledValue("FTS", result.parseResult?.fts?.toPlainString() ?: "Missing")
                                LabeledValue("G/S Rate", result.parseResult?.gsRate?.toPlainString() ?: "Missing")
                                LabeledValue("Manual override", state.testTransactionOverride?.name ?: "Auto")
                            }
                            ResultPanel("Calculation", Modifier.weight(1f)) {
                                LabeledValue("Rule", result.calculationResult?.ruleName ?: "Not executed")
                                LabeledValue("Adjusted rate", result.calculationResult?.value?.toPlainString() ?: "Not calculated")
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium)) {
                            ResultPanel("Extracted data", Modifier.fillMaxWidth()) {
                                LabeledValue("Transaction", result.parseResult?.transactionType?.name ?: "Unavailable")
                                LabeledValue("FTS", result.parseResult?.fts?.toPlainString() ?: "Missing")
                                LabeledValue("G/S Rate", result.parseResult?.gsRate?.toPlainString() ?: "Missing")
                            }
                            ResultPanel("Calculation", Modifier.fillMaxWidth()) {
                                LabeledValue("Adjusted rate", result.calculationResult?.value?.toPlainString() ?: "Not calculated")
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader("Processing stages")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    result.stages.forEach { stage ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            Icon(
                                if (stage.succeeded) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = if (stage.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                            Column {
                                Text(stage.stage.name.replace('_', ' '), style = MaterialTheme.typography.labelLarge)
                                Text(stage.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                SectionHeader("Generated message")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Text(
                        result.generatedMessage ?: result.issues.joinToString("\n") { it.message }.ifBlank { "No message generated." },
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultPanel(title: String, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.padding(RateFlowSpacing.medium), verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}