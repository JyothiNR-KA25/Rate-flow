package com.rateflow.presentation.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.domain.format.formatEpochMillisForDisplay
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.presentation.AppDestination
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.MetricTile
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.theme.ErrorRed
import com.rateflow.theme.InformationBlue
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.SuccessGreen
import com.rateflow.theme.WarningAmber

@Composable
fun DashboardScreen(
    state: RateFlowUiState,
    onNavigate: (AppDestination) -> Unit,
    onSelectApproval: (String) -> Unit,
    onOpenHistoryFiltered: (String?) -> Unit,
    onOpenApprovalsFiltered: (ApprovalStatus?) -> Unit,
) {
    val manualReviewCount = state.history.count { it.status == "NEEDS_MANUAL_REVIEW" }
    val incompleteCount = state.history.count { it.status == "INCOMPLETE" }
    val unresolvedWithoutRawCount = state.history.count { item ->
        (item.status == "NEEDS_MANUAL_REVIEW" || item.status == "INCOMPLETE") && item.contentRetained.isNullOrBlank()
    }
    val pendingReviewCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.PENDING_APPROVAL || item.status == ApprovalStatus.NEEDS_MANUAL_REVIEW
    }
    val queueManualReviewCount = state.approvalQueue.count { item -> item.status == ApprovalStatus.NEEDS_MANUAL_REVIEW }
    val queueOpenedCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.OPENED_IN_WHATSAPP || item.status == ApprovalStatus.PREPARED_IN_WHATSAPP
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(RateFlowSpacing.large),
        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
    ) {
        item {
            PageHeader(
                title = "Dashboard",
                subtitle = "Local processing and approval activity",
                trailing = {
                    if (state.productionProcessingEnabled) {
                        StatusBadge("PRODUCTION MODE", StatusTone.SUCCESS)
                    } else {
                        StatusBadge("DEMONSTRATION MODE", StatusTone.WARNING)
                    }
                },
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                elevation = CardDefaults.cardElevation(0.dp),
            ) {
                BoxWithConstraints(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
                    val compact = maxWidth < 520.dp
                    if (compact) {
                        Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            MonitoringStatusText(state)
                            StatusBadge(
                                if (state.platformCapabilities.notificationListenerConnected) "LISTENER CONNECTED" else state.platformCapabilities.platformName.uppercase(),
                                if (state.platformCapabilities.notificationListenerConnected) StatusTone.SUCCESS else StatusTone.INFORMATION,
                            )
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) { MonitoringStatusText(state) }
                            StatusBadge(
                                if (state.platformCapabilities.notificationListenerConnected) "LISTENER CONNECTED" else state.platformCapabilities.platformName.uppercase(),
                                if (state.platformCapabilities.notificationListenerConnected) StatusTone.SUCCESS else StatusTone.INFORMATION,
                            )
                        }
                    }
                }
            }
        }
        if (manualReviewCount > 0 || incompleteCount > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.62f)),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text("Attention required", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Text(
                            "$manualReviewCount manual-review items, $incompleteCount incomplete items, $pendingReviewCount approval-queue items pending review.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        if (queueManualReviewCount > 0 || queueOpenedCount > 0) {
                            Text(
                                "$queueManualReviewCount queue items need manual-review decision, $queueOpenedCount queue items are opened in WhatsApp awaiting user confirmation.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (unresolvedWithoutRawCount > 0) {
                            Text(
                                "$unresolvedWithoutRawCount unresolved items cannot be reprocessed because raw notification content was not retained.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val compact = maxWidth < 600.dp
                            if (compact) {
                                Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                    Button(
                                        onClick = { onOpenHistoryFiltered("NEEDS_MANUAL_REVIEW") },
                                        enabled = manualReviewCount > 0,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Manual review") }
                                    OutlinedButton(
                                        onClick = { onOpenHistoryFiltered("INCOMPLETE") },
                                        enabled = incompleteCount > 0,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Incomplete") }
                                    OutlinedButton(
                                        onClick = { onOpenApprovalsFiltered(ApprovalStatus.PENDING_APPROVAL) },
                                        enabled = pendingReviewCount > 0,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text("Open approvals") }
                                    if (queueManualReviewCount > 0) {
                                        OutlinedButton(
                                            onClick = { onOpenApprovalsFiltered(ApprovalStatus.NEEDS_MANUAL_REVIEW) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Queue manual review") }
                                    }
                                    if (queueOpenedCount > 0) {
                                        OutlinedButton(
                                            onClick = { onOpenApprovalsFiltered(ApprovalStatus.OPENED_IN_WHATSAPP) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("WhatsApp opened") }
                                    }
                                    if (unresolvedWithoutRawCount > 0) {
                                        OutlinedButton(
                                            onClick = { onNavigate(AppDestination.SETTINGS) },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { Text("Update retention") }
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                    Button(
                                        onClick = { onOpenHistoryFiltered("NEEDS_MANUAL_REVIEW") },
                                        enabled = manualReviewCount > 0,
                                    ) { Text("Manual review") }
                                    OutlinedButton(
                                        onClick = { onOpenHistoryFiltered("INCOMPLETE") },
                                        enabled = incompleteCount > 0,
                                    ) { Text("Incomplete") }
                                    OutlinedButton(
                                        onClick = { onOpenApprovalsFiltered(ApprovalStatus.PENDING_APPROVAL) },
                                        enabled = pendingReviewCount > 0,
                                    ) { Text("Open approvals") }
                                    if (queueManualReviewCount > 0) {
                                        OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.NEEDS_MANUAL_REVIEW) }) {
                                            Text("Queue manual review")
                                        }
                                    }
                                    if (queueOpenedCount > 0) {
                                        OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.OPENED_IN_WHATSAPP) }) {
                                            Text("WhatsApp opened")
                                        }
                                    }
                                    if (unresolvedWithoutRawCount > 0) {
                                        OutlinedButton(onClick = { onNavigate(AppDestination.SETTINGS) }) { Text("Update retention") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            BoxWithConstraints {
                if (maxWidth >= 1_100.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                        MetricTile("Processed", state.dashboard.totalProcessed.toString(), Icons.Outlined.Inbox, InformationBlue, Modifier.weight(1f))
                        MetricTile("Pending", state.dashboard.pendingApprovals.toString(), Icons.Outlined.PendingActions, WarningAmber, Modifier.weight(1f))
                        MetricTile("Approved", state.dashboard.approved.toString(), Icons.Outlined.CheckCircle, SuccessGreen, Modifier.weight(1f))
                        MetricTile("Rejected", state.dashboard.rejected.toString(), Icons.Outlined.ErrorOutline, ErrorRed, Modifier.weight(1f))
                        MetricTile("Incomplete", state.dashboard.incomplete.toString(), Icons.Outlined.History, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                    }
                } else if (maxWidth >= 950.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            MetricTile("Processed", state.dashboard.totalProcessed.toString(), Icons.Outlined.Inbox, InformationBlue, Modifier.weight(1f))
                            MetricTile("Pending", state.dashboard.pendingApprovals.toString(), Icons.Outlined.PendingActions, WarningAmber, Modifier.weight(1f))
                            MetricTile("Approved", state.dashboard.approved.toString(), Icons.Outlined.CheckCircle, SuccessGreen, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            MetricTile("Rejected", state.dashboard.rejected.toString(), Icons.Outlined.ErrorOutline, ErrorRed, Modifier.weight(1f))
                            MetricTile("Incomplete", state.dashboard.incomplete.toString(), Icons.Outlined.History, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                            Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            MetricTile("Processed", state.dashboard.totalProcessed.toString(), Icons.Outlined.Inbox, InformationBlue, Modifier.weight(1f))
                            MetricTile("Pending", state.dashboard.pendingApprovals.toString(), Icons.Outlined.PendingActions, WarningAmber, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            MetricTile("Approved", state.dashboard.approved.toString(), Icons.Outlined.CheckCircle, SuccessGreen, Modifier.weight(1f))
                            MetricTile("Rejected", state.dashboard.rejected.toString(), Icons.Outlined.ErrorOutline, ErrorRed, Modifier.weight(1f))
                        }
                        MetricTile("Incomplete", state.dashboard.incomplete.toString(), Icons.Outlined.History, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                Button(onClick = { onNavigate(AppDestination.TEST_CONSOLE) }) {
                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                    Text("Run test")
                }
                OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.PENDING_APPROVAL) }) {
                    Text("Open approval queue")
                }
            }
        }
        item { SectionHeader("Pending approvals", "Newest generated messages awaiting review") }
        if (state.approvalQueue.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.PendingActions,
                    "No approval records",
                    "Use the test console to run the demonstration pipeline.",
                )
            }
        } else {
            items(state.approvalQueue.take(5), key = { it.approvalId }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        onSelectApproval(item.generatedMessageId)
                        onOpenApprovalsFiltered(null)
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.sourceConversation, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            Text(
                                "${item.transactionType.name}  •  ${item.calculatedValue}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(RateFlowSpacing.xSmall))
                            Text(
                                formatEpochMillisForDisplay(item.createdAtEpochMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusBadge(item.status.name.replace('_', ' '), StatusTone.WARNING)
                    }
                }
            }
        }
        item { SectionHeader("Recent processing activity") }
        if (state.recentActivity.isEmpty()) {
            item { Text("No processing activity yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(state.recentActivity.take(8), key = { it.id }) { activity ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(activity.stage.replace('_', ' '), style = MaterialTheme.typography.labelLarge)
                        Text(activity.detail.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatEpochMillisForDisplay(activity.occurredAtEpochMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge(activity.status, if (activity.status == "SUCCEEDED") StatusTone.SUCCESS else StatusTone.ERROR)
                }
            }
        }
        item { Spacer(Modifier.height(RateFlowSpacing.medium)) }
    }
}

@Composable
private fun MonitoringStatusText(state: RateFlowUiState) {
    Text(
        if (state.monitoringEnabled) "Monitoring enabled" else "Monitoring paused",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        state.platformCapabilities.detail,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}