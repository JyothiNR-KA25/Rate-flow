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
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.presentation.components.userFacingStatus
import com.rateflow.theme.BurgundyAccent
import com.rateflow.theme.ErrorRed
import com.rateflow.theme.InformationBlue
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.SuccessGreen
import com.rateflow.theme.WarningAmber
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun DashboardScreen(
    state: RateFlowUiState,
    onNavigate: (AppDestination) -> Unit,
    onSelectApproval: (String) -> Unit,
    onOpenHistoryFiltered: (String?) -> Unit,
    onOpenApprovalsFiltered: (ApprovalStatus?) -> Unit,
) {
    val historyManualReviewCount = state.history.count { it.status == "NEEDS_MANUAL_REVIEW" }
    val incompleteCount = state.history.count { it.status == "INCOMPLETE" }
    val unresolvedWithoutRawCount = state.history.count { item ->
        (item.status == "NEEDS_MANUAL_REVIEW" || item.status == "INCOMPLETE") && item.contentRetained.isNullOrBlank()
    }
    val destinationSelectionCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.NEEDS_MANUAL_REVIEW &&
            item.destinationConversationId == null &&
            item.isValidationValid &&
            item.validationMessages.isBlank()
    }
    val pendingApprovalCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.PENDING_APPROVAL
    }
    val queueManualReviewCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.NEEDS_MANUAL_REVIEW &&
            !(item.destinationConversationId == null && item.isValidationValid && item.validationMessages.isBlank())
    }
    val manualIssueCount = maxOf(
        (historyManualReviewCount - destinationSelectionCount).coerceAtLeast(0),
        queueManualReviewCount,
    )
    val queueOpenedCount = state.approvalQueue.count { item ->
        item.status == ApprovalStatus.OPENED_IN_WHATSAPP || item.status == ApprovalStatus.PREPARED_IN_WHATSAPP
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
        ) {
        item {
            PageHeader(
                title = "Dashboard",
                subtitle = "Processing status and actions",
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
        if (manualIssueCount > 0 || incompleteCount > 0) {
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
                            Text("Needs attention", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        WrappingRow {
                            if (manualIssueCount > 0) StatusBadge("$manualIssueCount MANUAL ISSUE", StatusTone.ERROR)
                            if (incompleteCount > 0) StatusBadge("$incompleteCount MISSING DATA", StatusTone.ERROR)
                        }
                        if (unresolvedWithoutRawCount > 0) {
                            Text(
                                "$unresolvedWithoutRawCount item(s) need corrected values before reprocessing.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        WrappingRow {
                            if (manualIssueCount > 0) {
                                Button(onClick = { onOpenHistoryFiltered("NEEDS_MANUAL_REVIEW") }) { Text("Review manual") }
                            }
                            if (incompleteCount > 0) {
                                OutlinedButton(onClick = { onOpenHistoryFiltered("INCOMPLETE") }) { Text("View incomplete") }
                            }
                            if (queueManualReviewCount > 0) {
                                OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.NEEDS_MANUAL_REVIEW) }) { Text("Queue review") }
                            }
                            if (unresolvedWithoutRawCount > 0) {
                                OutlinedButton(onClick = { onNavigate(AppDestination.SETTINGS) }) { Text("Retention") }
                            }
                        }
                    }
                }
            }
        }
        if (destinationSelectionCount > 0 || pendingApprovalCount > 0 || queueOpenedCount > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.medium),
                        verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                            Icon(Icons.Outlined.PendingActions, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                "Awaiting your review",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        WrappingRow {
                            if (destinationSelectionCount > 0) {
                                StatusBadge("$destinationSelectionCount DESTINATION TO SELECT", StatusTone.WARNING)
                            }
                            if (pendingApprovalCount > 0) StatusBadge("$pendingApprovalCount TO APPROVE", StatusTone.INFORMATION)
                            if (queueOpenedCount > 0) StatusBadge("$queueOpenedCount OPENED", StatusTone.INFORMATION)
                        }
                        WrappingRow {
                            if (destinationSelectionCount > 0) {
                                Button(onClick = { onOpenApprovalsFiltered(ApprovalStatus.NEEDS_MANUAL_REVIEW) }) {
                                    Text("Select destination")
                                }
                            }
                            if (pendingApprovalCount > 0) {
                                OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.PENDING_APPROVAL) }) {
                                    Text("Review approvals")
                                }
                            }
                            if (queueOpenedCount > 0) {
                                OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.OPENED_IN_WHATSAPP) }) {
                                    Text("Opened items")
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            BoxWithConstraints {
                if (maxWidth >= RateFlowBreakpoints.wide) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                        MetricTile("Processed", state.dashboard.totalProcessed.toString(), Icons.Outlined.Inbox, InformationBlue, Modifier.weight(1f))
                        MetricTile("Pending", state.dashboard.pendingApprovals.toString(), Icons.Outlined.PendingActions, WarningAmber, Modifier.weight(1f))
                        MetricTile("Approved", state.dashboard.approved.toString(), Icons.Outlined.CheckCircle, SuccessGreen, Modifier.weight(1f))
                        MetricTile("Rejected", state.dashboard.rejected.toString(), Icons.Outlined.ErrorOutline, ErrorRed, Modifier.weight(1f))
                        MetricTile("Missing data", state.dashboard.incomplete.toString(), Icons.Outlined.History, BurgundyAccent, Modifier.weight(1f))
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
                            MetricTile("Missing data", state.dashboard.incomplete.toString(), Icons.Outlined.History, BurgundyAccent, Modifier.weight(1f))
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
                        MetricTile("Missing data", state.dashboard.incomplete.toString(), Icons.Outlined.History, BurgundyAccent, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            WrappingRow {
                OutlinedButton(onClick = { onOpenApprovalsFiltered(ApprovalStatus.PENDING_APPROVAL) }) {
                    Text("Open approval queue")
                }
            }
        }
        item { SectionHeader("Pending approvals", "Newest messages ready for review") }
        if (state.approvalQueue.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.PendingActions,
                    "No approval records",
                    "Processed messages ready for review will appear here.",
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
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(RateFlowSpacing.medium)) {
                        val compact = maxWidth < RateFlowBreakpoints.compact
                        if (compact) {
                            Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                                ApprovalSummary(item.sourceConversation, item.transactionType.name, item.calculatedValue, item.createdAtEpochMillis)
                                StatusBadge(userFacingStatus(item.status.name), StatusTone.WARNING)
                            }
                        } else {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    ApprovalSummary(item.sourceConversation, item.transactionType.name, item.calculatedValue, item.createdAtEpochMillis)
                                }
                                StatusBadge(userFacingStatus(item.status.name), StatusTone.WARNING)
                            }
                        }
                    }
                }
            }
        }
        item { SectionHeader("Recent processing activity") }
        if (state.recentActivity.isEmpty()) {
            item { Text("No processing activity yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(state.recentActivity.take(8), key = { it.id }) { activity ->
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compact = maxWidth < RateFlowBreakpoints.compact
                    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.xSmall)) {
                        Text(userFacingStatus(activity.stage), style = MaterialTheme.typography.labelLarge)
                        Text(activity.detail.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            formatEpochMillisForDisplay(activity.occurredAtEpochMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (compact) {
                            StatusBadge(activity.status, if (activity.status == "SUCCEEDED") StatusTone.SUCCESS else StatusTone.ERROR)
                        }
                    }
                    if (!compact) {
                        StatusBadge(
                            activity.status,
                            if (activity.status == "SUCCEEDED") StatusTone.SUCCESS else StatusTone.ERROR,
                            Modifier.align(Alignment.TopEnd),
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(RateFlowSpacing.medium)) }
        }
    }
}

@Composable
private fun MonitoringStatusText(state: RateFlowUiState) {
    Text(
        if (state.monitoringEnabled) "Monitoring enabled" else "Monitoring paused",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        if (state.platformCapabilities.notificationListenerConnected) {
            "Ready for enabled WhatsApp sources."
        } else {
            state.platformCapabilities.detail
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ApprovalSummary(source: String, transaction: String, value: String, createdAt: Long) {
    Text(source, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(RateFlowSpacing.xSmall))
    Text("$transaction  •  $value", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(RateFlowSpacing.xSmall))
    Text(formatEpochMillisForDisplay(createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}