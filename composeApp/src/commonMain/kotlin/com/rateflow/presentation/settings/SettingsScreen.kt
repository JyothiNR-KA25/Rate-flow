package com.rateflow.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.ThemePreference
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.RateFlowSpacing

@Composable
fun SettingsScreen(
    state: RateFlowUiState,
    onSetMonitoring: (Boolean) -> Unit,
    onSetProductionProcessing: (Boolean) -> Unit,
    onSetCalculationInputField: (CalculationInputField) -> Unit,
    onSetExtractionLabels: (String, String) -> Unit,
    onSetGroupingSeparators: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRefreshCapabilities: () -> Unit,
    onSetTheme: (ThemePreference) -> Unit,
    onSetRetentionDays: (Int) -> Unit,
    onSetRetainRaw: (Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onExportBackup: (String) -> Unit,
    onRestoreBackup: (String) -> Unit,
    onClearData: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var backupMode by remember { mutableStateOf<String?>(null) }
    var backupPassphrase by remember { mutableStateOf("") }
    var ftsLabels by remember(state.ftsLabels) { mutableStateOf(state.ftsLabels) }
    var gsRateLabels by remember(state.gsRateLabels) { mutableStateOf(state.gsRateLabels) }
    LazyColumn(
        modifier = Modifier.padding(RateFlowSpacing.large),
        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
    ) {
        item { PageHeader("Settings", "Local preferences, privacy controls, and platform capabilities") }
        item {
            SettingsCard(Icons.Outlined.Notifications, "Monitoring") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Enable notification processing", style = MaterialTheme.typography.titleMedium)
                        Text("Disabled monitoring ignores newly observed notifications.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.monitoringEnabled, onSetMonitoring)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    if (state.platformCapabilities.supportsNotificationAccess) {
                        OutlinedButton(onClick = onOpenNotificationSettings) { Text("Manage notification access") }
                        OutlinedButton(onClick = onRefreshCapabilities) { Text("Refresh status") }
                    }
                    StatusBadge(
                        if (state.platformCapabilities.notificationAccessGranted) "ACCESS GRANTED" else state.platformCapabilities.platformName.uppercase(),
                        if (state.platformCapabilities.notificationAccessGranted) StatusTone.SUCCESS else StatusTone.INFORMATION,
                    )
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Settings, "Processing mode") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Enable production processing", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Production processing is required for client operation and stays enabled.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(state.productionProcessingEnabled, onSetProductionProcessing, enabled = false)
                }
                Spacer(Modifier.height(RateFlowSpacing.small))
                Text(
                    "Client mode is ON. Review approvals before opening WhatsApp.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Text("Authorized device", style = MaterialTheme.typography.titleMedium)
                Text(state.authorizedDeviceId ?: "Not bound yet", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(RateFlowSpacing.small))
                Text("Authorized WhatsApp profile", style = MaterialTheme.typography.titleMedium)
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
            SettingsCard(Icons.Outlined.Settings, "Extraction and calculation input") {
                Text("Calculation input field", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(RateFlowSpacing.small))
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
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
                Text("FTS labels (comma-separated)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(RateFlowSpacing.xSmall))
                androidx.compose.material3.OutlinedTextField(
                    value = ftsLabels,
                    onValueChange = { ftsLabels = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Text("G/S Rate labels (comma-separated)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(RateFlowSpacing.xSmall))
                androidx.compose.material3.OutlinedTextField(
                    value = gsRateLabels,
                    onValueChange = { gsRateLabels = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(RateFlowSpacing.medium))
                OutlinedButton(onClick = { onSetExtractionLabels(ftsLabels, gsRateLabels) }) { Text("Save extraction settings") }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Use thousands separators", style = MaterialTheme.typography.titleMedium)
                        Text("Example: 10,100.00 instead of 10100.00 in generated messages.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.useGroupingSeparators, onSetGroupingSeparators)
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Settings, "Appearance") {
                Text("Theme", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(RateFlowSpacing.small))
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    ThemePreference.entries.forEach { preference ->
                        FilterChip(
                            selected = state.themePreference == preference,
                            onClick = { onSetTheme(preference) },
                            label = { Text(preference.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Lock, "Privacy and retention") {
                Text("Source notification content is encrypted and retained by default so approval previews and manual review remain auditable. It follows the configured retention period and is never transmitted.")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Retain raw notification content", style = MaterialTheme.typography.titleMedium)
                        Text("Enable only for local troubleshooting; content follows the same retention period.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(state.retainRawNotifications, onSetRetainRaw)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Text("Structured record retention", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = { onSetRetentionDays(state.retentionDays - 30) }) {
                        Icon(Icons.Outlined.Remove, "Reduce retention")
                    }
                    Text("${state.retentionDays} days", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.IconButton(onClick = { onSetRetentionDays(state.retentionDays + 30) }) {
                        Icon(Icons.Outlined.Add, "Increase retention")
                    }
                }
                Text("No telemetry, analytics, cloud storage, synchronization, or internet permission is used by the application.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            SettingsCard(Icons.Outlined.Restore, "Business rule configuration") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Production requires approved configuration", style = MaterialTheme.typography.titleMedium)
                        Text("Default formulas are BUY = FTS × 0.99 and SELL = FTS × 1.01. Update only with approved changes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusBadge("PENDING CLIENT RULES", StatusTone.WARNING)
                }
                Spacer(Modifier.height(RateFlowSpacing.medium))
                OutlinedButton(onClick = onRestoreDefaults) { Text("Restore default configuration") }
            }
        }
        item {
            SettingsCard(Icons.Outlined.Save, "Encrypted backup and restore") {
                Text("Export configuration as a passphrase-encrypted file. Device authorization is never included, and restored routing stays disabled until verified.")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    Button(onClick = { backupPassphrase = ""; backupMode = "export" }) { Text("Export backup") }
                    OutlinedButton(onClick = { backupPassphrase = ""; backupMode = "restore" }) { Text("Restore backup") }
                }
            }
        }
        item {
            SettingsCard(Icons.Outlined.DeleteForever, "Local data management") {
                Text("Delete all RateFlow conversations, records, approvals, templates, rules, settings, and errors from this platform.")
                Spacer(Modifier.height(RateFlowSpacing.medium))
                Button(onClick = { confirmClear = true }) { Text("Delete local data") }
            }
        }
        item {
            SectionHeader("About")
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text("RateFlow ${state.platformCapabilities.applicationVersion}")
            Text(state.platformCapabilities.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    Text(
                        if (restoring) {
                            "Choose the backup file next. Restored source, destination, and automation entries are disabled until you verify them."
                        } else {
                            "Remember this passphrase. It is not stored and the backup cannot be restored without it."
                        },
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = { Text("Backup passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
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
                ) { Text(if (restoring) "Choose and restore" else "Choose export location") }
            },
            dismissButton = {
                TextButton(onClick = { backupMode = null; backupPassphrase = "" }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(RateFlowSpacing.medium))
            content()
        }
    }
}