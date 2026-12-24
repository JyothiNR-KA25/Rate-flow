package com.rateflow.presentation.approval

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rateflow.data.repository.ApprovalQueueItem
import com.rateflow.domain.format.formatEpochMillisForDisplay
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.TransactionType
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.presentation.components.EmptyState
import com.rateflow.presentation.components.LabeledValue
import com.rateflow.presentation.components.PageHeader
import com.rateflow.presentation.components.ScrollableDialogContent
import com.rateflow.presentation.components.SearchField
import com.rateflow.presentation.components.SectionHeader
import com.rateflow.presentation.components.StatusBadge
import com.rateflow.presentation.components.StatusTone
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.presentation.components.userFacingStatus
import com.rateflow.theme.RateFlowBreakpoints
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun ApprovalQueueScreen(
    state: RateFlowUiState,
    onSelect: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onPrepare: () -> Unit,
    onConfirmSent: () -> Unit,
    onStatusFilterChange: (ApprovalStatus?) -> Unit,
    onEditGeneratedMessage: (String) -> Unit,
    onSelectDestination: (String?) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var transactionFilter by remember { mutableStateOf<TransactionType?>(null) }
    var mobileDetail by remember { mutableStateOf(false) }
    val selected = state.approvalQueue.firstOrNull { it.generatedMessageId == state.selectedApprovalId }
    val filtered = state.approvalQueue.filter { item ->
        (search.isBlank() || item.sourceConversation.contains(search, true) || item.generatedMessage.contains(search, true)) &&
            (state.approvalStatusFilter == null || item.status == state.approvalStatusFilter) &&
            (transactionFilter == null || item.transactionType == transactionFilter)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= RateFlowBreakpoints.splitPane
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                ApprovalList(
                    state,
                    filtered,
                    search,
                    { search = it },
                    state.approvalStatusFilter,
                    onStatusFilterChange,
                    transactionFilter,
                    { transactionFilter = it },
                    onSelect,
                    Modifier.width(380.dp).fillMaxHeight(),
                )
                HorizontalDivider(Modifier.fillMaxHeight().width(1.dp))
                ApprovalDetail(selected, state, onApprove, onReject, onPrepare, onConfirmSent, onEditGeneratedMessage, onSelectDestination, Modifier.weight(1f))
            }
        } else if (mobileDetail && selected != null) {
            ApprovalDetail(
                selected,
                state,
                onApprove,
                onReject,
                onPrepare,
                onConfirmSent,
                onEditGeneratedMessage,
                onSelectDestination,
                Modifier.fillMaxSize(),
                onBack = { mobileDetail = false },
            )
        } else {
            ApprovalList(
                state,
                filtered,
                search,
                { search = it },
                state.approvalStatusFilter,
                onStatusFilterChange,
                transactionFilter,
                { transactionFilter = it },
                onSelect = {
                    onSelect(it)
                    mobileDetail = true
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ApprovalList(
    state: RateFlowUiState,
    items: List<ApprovalQueueItem>,
    search: String,
    onSearch: (String) -> Unit,
    statusFilter: ApprovalStatus?,
    onStatusFilter: (ApprovalStatus?) -> Unit,
    transactionFilter: TransactionType?,
    onTransactionFilter: (TransactionType?) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small),
        ) {
        item {
            PageHeader("Review", "${state.dashboard.pendingApprovals} pending")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            SearchField(search, onSearch, "Search approvals", Modifier.fillMaxWidth())
            if (statusFilter != null) {
                Spacer(Modifier.height(RateFlowSpacing.small))
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(RateFlowSpacing.small),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Filter: ${approvalFilterLabel(statusFilter)}",
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        TextButton(onClick = { onStatusFilter(null) }) { Text("Clear") }
                    }
                }
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            WrappingRow {
                FilterChip(statusFilter == null, { onStatusFilter(null) }, label = { Text("All") })
                FilterChip(statusFilter == ApprovalStatus.PENDING_APPROVAL, { onStatusFilter(ApprovalStatus.PENDING_APPROVAL) }, label = { Text("Pending") })
                FilterChip(
                    statusFilter == ApprovalStatus.NEEDS_MANUAL_REVIEW,
                    { onStatusFilter(ApprovalStatus.NEEDS_MANUAL_REVIEW) },
                    label = { Text("Needs review") },
                )
                FilterChip(statusFilter == ApprovalStatus.APPROVED, { onStatusFilter(ApprovalStatus.APPROVED) }, label = { Text("Approved") })
            }
            WrappingRow {
                FilterChip(transactionFilter == null, { onTransactionFilter(null) }, label = { Text("Any type") })
                FilterChip(transactionFilter == TransactionType.BUY, { onTransactionFilter(TransactionType.BUY) }, label = { Text("BUY") })
                FilterChip(transactionFilter == TransactionType.SELL, { onTransactionFilter(TransactionType.SELL) }, label = { Text("SELL") })
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
        }
        if (items.isEmpty()) {
            item { EmptyState(Icons.Outlined.PendingActions, "No approvals", "Processed messages ready for review will appear here.") }
        } else {
            items(items, key = { it.approvalId }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onSelect(item.generatedMessageId) },
                    border = BorderStroke(
                        1.dp,
                        if (state.selectedApprovalId == item.generatedMessageId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(0.dp),
                ) {
                    Column(Modifier.padding(RateFlowSpacing.medium)) {
                        Text(item.sourceConversation, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(RateFlowSpacing.xSmall))
                        WrappingRow {
                            StatusBadge(approvalStatusLabel(item), statusTone(item.status))
                        }
                        Spacer(Modifier.height(RateFlowSpacing.small))
                        Text("${item.transactionType.name}  •  ${item.calculatedValue}", color = MaterialTheme.colorScheme.primary)
                        Text(item.generatedMessage, maxLines = 2, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ApprovalDetail(
    item: ApprovalQueueItem?,
    state: RateFlowUiState,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
    onPrepare: () -> Unit,
    onConfirmSent: () -> Unit,
    onEditGeneratedMessage: (String) -> Unit,
    onSelectDestination: (String?) -> Unit,
    modifier: Modifier,
    onBack: (() -> Unit)? = null,
) {
    var showRejectDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    if (item == null) {
        EmptyState(Icons.Outlined.PendingActions, "Select an approval", "Choose a generated message to inspect its complete processing record.", modifier)
        return
    }
    BoxWithConstraints(modifier) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.large),
        ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to approvals") }
                }
                Column(Modifier.weight(1f)) {
                    Text(item.sourceConversation, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Updated ${formatEpochMillisForDisplay(item.updatedAtEpochMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            StatusBadge(approvalStatusLabel(item), statusTone(item.status))
        }
        item {
            SectionHeader("Extracted data")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < RateFlowBreakpoints.compact) {
                    Column(verticalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                        LabeledValue("Transaction", item.transactionType.name)
                        LabeledValue("FTS", item.ftsValue ?: "Missing")
                        LabeledValue("G/S Rate", item.gsRateValue ?: "Missing")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.large)) {
                        LabeledValue("Transaction", item.transactionType.name, Modifier.weight(1f))
                        LabeledValue("FTS", item.ftsValue ?: "Missing", Modifier.weight(1f))
                        LabeledValue("G/S Rate", item.gsRateValue ?: "Missing", Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            SectionHeader("Calculation")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            LabeledValue("Rule", item.ruleName)
            Spacer(Modifier.height(RateFlowSpacing.small))
            LabeledValue("Formula", "${item.calculationInputValue} × ${item.calculationFactor}")
            Spacer(Modifier.height(RateFlowSpacing.small))
            LabeledValue("Calculated rate", item.calculatedValue)
            Spacer(Modifier.height(RateFlowSpacing.small))
            LabeledValue("Rounding", "${item.roundingMode} (${item.decimalPrecision} decimals)")
            Spacer(Modifier.height(RateFlowSpacing.small))
            LabeledValue("Destination", item.destinationLabel ?: "Unresolved destination")
            Spacer(Modifier.height(RateFlowSpacing.small))
            Text("Select destination", style = MaterialTheme.typography.labelLarge)
            WrappingRow {
                FilterChip(
                    selected = item.destinationConversationId == null,
                    onClick = { onSelectDestination(null) },
                    label = { Text("Unresolved") },
                )
                state.destinations.filter { it.isActive }.forEach { destination ->
                    FilterChip(
                        selected = item.destinationConversationId == destination.id,
                        onClick = { onSelectDestination(destination.id) },
                        label = { Text(destination.label) },
                    )
                }
            }
        }
        item {
            SectionHeader("Generated message", "Template: ${item.templateName} v${item.templateVersion}")
            Spacer(Modifier.height(RateFlowSpacing.medium))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(item.generatedMessage, Modifier.padding(RateFlowSpacing.medium), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(RateFlowSpacing.small))
            OutlinedButton(
                onClick = { showEditDialog = true },
                enabled = item.status !in setOf(ApprovalStatus.OPENED_IN_WHATSAPP, ApprovalStatus.USER_CONFIRMED_SENT),
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = null)
                Text("Edit generated message")
            }
        }
        if (item.validationMessages.isNotBlank()) {
            item {
                Surface(color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(RateFlowSpacing.medium)) {
                        Text("Validation warnings", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.height(RateFlowSpacing.small))
                        Text(item.validationMessages, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }
        item {
            WrappingRow {
                Button(
                    onClick = onApprove,
                    enabled = state.destinations.any {
                        it.id == item.destinationConversationId && it.isActive
                    } &&
                        item.status in setOf(ApprovalStatus.PENDING_APPROVAL, ApprovalStatus.NEEDS_MANUAL_REVIEW),
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null)
                    Text("Approve")
                }
                OutlinedButton(
                    onClick = { showRejectDialog = true },
                    enabled = item.status in setOf(
                        ApprovalStatus.PENDING_APPROVAL,
                        ApprovalStatus.NEEDS_MANUAL_REVIEW,
                        ApprovalStatus.APPROVED,
                    ),
                ) { Text("Reject") }
                Button(
                    onClick = onPrepare,
                    enabled = item.status == ApprovalStatus.APPROVED &&
                        state.destinations.any {
                            it.id == item.destinationConversationId && it.isActive
                        } &&
                        state.platformCapabilities.supportsWhatsAppPreparation,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    Text("Open in WhatsApp")
                }
                OutlinedButton(
                    onClick = onConfirmSent,
                    enabled = item.status == ApprovalStatus.OPENED_IN_WHATSAPP || item.status == ApprovalStatus.PREPARED_IN_WHATSAPP,
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null)
                    Text("Confirm sent")
                }
            }
            if (!state.platformCapabilities.supportsWhatsAppPreparation) {
                Spacer(Modifier.height(RateFlowSpacing.small))
                Text(state.platformCapabilities.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        }
    }
    if (showRejectDialog) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Reject generated message") },
            text = {
                ScrollableDialogContent {
                    OutlinedTextField(
                        reason,
                        { reason = it },
                        label = { Text("Reason") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = { onReject(reason); showRejectDialog = false }, enabled = reason.isNotBlank()) { Text("Reject") }
            },
            dismissButton = { TextButton(onClick = { showRejectDialog = false }) { Text("Cancel") } },
        )
    }
    if (showEditDialog) {
        var editedContent by remember(item.generatedMessageId, item.generatedMessage) { mutableStateOf(item.generatedMessage) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit generated message") },
            text = {
                ScrollableDialogContent {
                    Text("Saving requires approval again.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = editedContent,
                        onValueChange = { editedContent = it },
                        label = { Text("Generated message") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onEditGeneratedMessage(editedContent); showEditDialog = false },
                    enabled = editedContent.isNotBlank() && editedContent != item.generatedMessage,
                ) { Text("Save changes") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
        )
    }
}

private fun approvalFilterLabel(status: ApprovalStatus): String =
    if (status == ApprovalStatus.NEEDS_MANUAL_REVIEW) "Needs review" else userFacingStatus(status.name)

private fun approvalStatusLabel(item: ApprovalQueueItem): String =
    if (
        item.status == ApprovalStatus.NEEDS_MANUAL_REVIEW &&
        item.destinationConversationId == null &&
        item.isValidationValid &&
        item.validationMessages.isBlank()
    ) {
        "Destination required"
    } else {
        userFacingStatus(item.status.name)
    }

private fun statusTone(status: ApprovalStatus): StatusTone = when (status) {
    ApprovalStatus.APPROVED, ApprovalStatus.USER_CONFIRMED_SENT -> StatusTone.SUCCESS
    ApprovalStatus.PENDING_APPROVAL,
    ApprovalStatus.NEEDS_MANUAL_REVIEW,
    ApprovalStatus.OPENED_IN_WHATSAPP,
    ApprovalStatus.PREPARED_IN_WHATSAPP
    -> StatusTone.WARNING
    ApprovalStatus.REJECTED, ApprovalStatus.PROCESSING_FAILED -> StatusTone.ERROR
    ApprovalStatus.INCOMPLETE -> StatusTone.NEUTRAL
}