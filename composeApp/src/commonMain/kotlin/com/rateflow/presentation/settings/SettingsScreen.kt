package com.rateflow.presentation.settings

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
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.ScrollableDialogContent
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.BurgundyAccent
import com.rateflow.theme.DeepTeal
import com.rateflow.theme.ErrorRed
import com.rateflow.theme.InformationBlue
import com.rateflow.theme.PremiumGold
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.SuccessGreen
import com.rateflow.theme.rateFlowPagePadding

private enum class SettingsSection(val label: String) {
    GENERAL("General"),
    PROCESSING("Processing"),
    PRIVACY("Privacy"),
    DATA("Data"),
}

@Composable
fun SettingsScreen(
    state: RateFlowUiState,
    onSetMonitoring: (Boolean) -> Unit,
    onSetCalculationInputField: (CalculationInputField) -> Unit,
    onSaveCalculationRule: (CalculationRuleDefinition, String, Int, String) -> Unit,
    onSetExtractionLabels: (String, String) -> Unit,
    onSetGroupingSeparators: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRefreshCapabilities: () -> Unit,
    onSetRetentionDays: (Int) -> Unit,
    onSetRetainRaw: (Boolean) -> Unit,
    onExportBackup: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onClearData: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var backupMode by remember { mutableStateOf<String?>(null) }
    var backupPassphrase by remember { mutableStateOf("") }
    var ftsLabels by remember(state.ftsLabels) { mutableStateOf(state.ftsLabels) }
    var gsRateLabels by remember(state.gsRateLabels) { mutableStateOf(state.gsRateLabels) }
    var selectedSection by remember { mutableStateOf(SettingsSection.GENERAL) }
    BoxWithConstraints {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
        ) {
        item { PageHeader("Settings", "App configuration and local data") }
        item {
            WrappingRow {
                SettingsSection.entries.forEach { section ->
                    FilterChip(
                        selected = selectedSection == section,
                        onClick = { selectedSection = section },
                        label = { Text(section.label) },
                    )
                }
            }
        }
        if (selectedSection == SettingsSection.GENERAL) {
        item {
            SettingsCard(Icons.Outlined.Notifications, "Monitoring", InformationBlue) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Process notifications", style = MaterialTheme.typography.titleMedium)
                        Text("Pause to ignore new notifications.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.monitoringEnabled, onSetMonitoring)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                WrappingRow {
                    if (state.platformCapabilities.supportsNotificationAccess) {
                        OutlinedButton(onClick = onOpenNotificationSettings) { Text("Notification access") }
                        OutlinedButton(onClick = onRefreshCapabilities) { Text("Refresh") }
                    }
                    StatusBadge(
                        if (state.platformCapabilities.notificationAccessGranted) "ACCESS GRANTED" else state.platformCapabilities.platformName.uppercase(),
                        if (state.platformCapabilities.notificationAccessGranted) StatusTone.SUCCESS else StatusTone.INFORMATION,
                    )
                }
            }
        }
        item {
            SectionHeader("About")
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text("RateFlow ${state.platformCapabilities.applicationVersion}")
            Text(state.platformCapabilities.platformName, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        }
        if (selectedSection == SettingsSection.PROCESSING) {
        item {
            SettingsCard(Icons.Outlined.Lock, "Authorization", DeepTeal) {
                Text("Authorized device", style = MaterialTheme.typography.labelLarge)
                Text(state.authorizedDeviceId ?: "Not bound yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(RateFlowSpacing.small))
                Text("WhatsApp profile", style = MaterialTheme.typography.labelLarge)
                Text(state.authorizedWhatsAppPackage ?: "Not bound yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                state.authorizationError?.let { message ->
                    Spacer(Modifier.height(RateFlowSpacing.small))
                    Text(
                        "Authorization alert: $message",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Settings, "Extraction", PremiumGold) {
                Text("Calculation input", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(RateFlowSpacing.small))
                WrappingRow {
                    FilterChip(
                        selected = state.calculationInputField == CalculationInputField.FTS,
                        onClick = { onSetCalculationInputField(CalculationInputField.FTS) },
                        label = { Text("FTS") },
                    )
                    FilterChip(
                        selected = state.calculationInputField == CalculationInputField.GS_RATE,
                        onClick = { onSetCalculationInputField(CalculationInputField.GS_RATE) },
                        label = { Text("G/S Rate") },
                    )
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                OutlinedTextField(
                    value = ftsLabels,
                    onValueChange = { ftsLabels = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("FTS labels") },
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                OutlinedTextField(
                    value = gsRateLabels,
                    onValueChange = { gsRateLabels = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("G/S Rate labels") },
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                OutlinedButton(onClick = { onSetExtractionLabels(ftsLabels, gsRateLabels) }) { Text("Save labels") }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use thousands separators", style = MaterialTheme.typography.titleMedium)
                        Text("Example: 10,100.00", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.useGroupingSeparators, onSetGroupingSeparators)
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Settings, "Calculation formulas", BurgundyAccent) {
                Text("BUY = FTS × 0.99", style = MaterialTheme.typography.titleMedium)
                Text("SELL = FTS × 1.01", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(RateFlowSpacing.medium))
                state.calculationRules.forEachIndexed { index, rule ->
                    CalculationRuleSettings(rule, onSaveCalculationRule)
                    if (index < state.calculationRules.lastIndex) {
                        HorizontalDivider(Modifier.padding(vertical = RateFlowSpacing.medium))
                    }
                }
            }
        }
        }
        if (selectedSection == SettingsSection.PRIVACY) {
        item {
            SettingsCard(Icons.Outlined.Lock, "Privacy and retention", SuccessGreen) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Retain notification text", style = MaterialTheme.typography.titleMedium)
                        Text("Encrypted and stored locally.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.retainRawNotifications, onSetRetainRaw)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Text("Retention period", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = { onSetRetentionDays(state.retentionDays - 30) }) {
                        Icon(Icons.Outlined.Remove, "Reduce retention")
                    }
                    Text("${state.retentionDays} days", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.IconButton(onClick = { onSetRetentionDays(state.retentionDays + 30) }) {
                        Icon(Icons.Outlined.Add, "Increase retention")
                    }
                }
                Text("Local only. No internet, cloud, analytics, or telemetry.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SettingsCard(Icons.Outlined.Save, "Encrypted backup", InformationBlue) {
                Text("Export or restore configuration with a passphrase.")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                WrappingRow {
                    Button(onClick = { backupPassphrase = ""; backupMode = "export" }) { Text("Export backup") }
                    OutlinedButton(onClick = { backupPassphrase = ""; backupMode = "restore" }) { Text("Restore backup") }
                }
                state.backupStatusMessage?.let { message ->
                    Spacer(Modifier.height(RateFlowSpacing.medium))
                    Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
        if (selectedSection == SettingsSection.DATA) {
        item {
            SettingsCard(Icons.Outlined.DeleteForever, "Delete local data", ErrorRed) {
                Text("Remove all RateFlow data from this device.")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Button(onClick = { confirmClear = true }) { Text("Delete local data") }
            }
        }
        }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all local data?") },
            text = { Text("This operation cannot be undone. It affects only this platform's local RateFlow database.") },
            confirmButton = {
                Button(onClick = { onClearData(); confirmClear = false }) { Text("Delete permanently") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (backupMode != null) {
        val restoring = backupMode == "restore"
        AlertDialog(
            onDismissRequest = { backupMode = null; backupPassphrase = "" },
            title = { Text(if (restoring) "Restore encrypted backup" else "Export encrypted backup") },
            text = {
                ScrollableDialogContent {
                    Text(
                        if (restoring) {
                            "Restored routing remains disabled until verified."
                        } else {
                            "This passphrase cannot be recovered."
                        },
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Minimum 8 characters", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (restoring) onRestoreBackup(backupPassphrase) else onExportBackup(backupPassphrase)
                        backupMode = null
                        backupPassphrase = ""
                    },
                    enabled = backupPassphrase.length >= 8,
                ) { Text(if (restoring) "Restore" else "Export") }
            },
            dismissButton = {
                TextButton(onClick = { backupMode = null; backupPassphrase = "" }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CalculationRuleSettings(
    rule: CalculationRuleDefinition,
    onSave: (CalculationRuleDefinition, String, Int, String) -> Unit,
) {
    var precision by remember(rule.id, rule.version) { mutableStateOf(rule.decimalPrecision) }
    var roundingMode by remember(rule.id, rule.version) { mutableStateOf(rule.roundingMode) }
    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
        StatusBadge(
            rule.transactionType.name,
            if (rule.transactionType == TransactionType.BUY) StatusTone.SUCCESS else StatusTone.INFORMATION,
        )
        Text("Factor ${rule.adjustment.toPlainString()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Decimal precision", style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = { precision = (precision - 1).coerceAtLeast(0) }) {
                Icon(Icons.Outlined.Remove, "Decrease precision")
            }
            Text(precision.toString(), Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.IconButton(onClick = { precision = (precision + 1).coerceAtMost(6) }) {
                Icon(Icons.Outlined.Add, "Increase precision")
            }
        }
        Text("Rounding mode", style = MaterialTheme.typography.labelLarge)
        WrappingRow {
            listOf("HALF_UP", "HALF_EVEN", "DOWN", "UP", "FLOOR", "CEILING").forEach { mode ->
                FilterChip(
                    selected = roundingMode == mode,
                    onClick = { roundingMode = mode },
                    label = { Text(mode) },
                )
            }
        }
        OutlinedButton(
            onClick = { onSave(rule, rule.adjustment.toPlainString(), precision, roundingMode) },
        ) { Text("Save ${rule.transactionType.name} settings") }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent)
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(RateFlowSpacing.medium))
            content()
        }
    }
}