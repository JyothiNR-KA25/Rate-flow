package com.rateflow.presentation

import com.rateflow.data.repository.ApprovalQueueItem
import com.rateflow.data.repository.DashboardSummary
import com.rateflow.data.repository.HistoryItem
import com.rateflow.data.repository.ProcessingActivityItem
import com.rateflow.data.repository.RateFlowRepository
import com.rateflow.domain.model.ApprovalEvent
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.workflow.ApprovalStateMachine
import com.rateflow.domain.workflow.HandoffRequest
import com.rateflow.domain.workflow.IdGenerator
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SendingEligibilityPolicy
import com.rateflow.domain.workflow.WorkflowInput
import com.rateflow.domain.workflow.WorkflowResult
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.platform.PlatformServices
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    DASHBOARD("Dashboard"),
    CONVERSATIONS("Conversations"),
    APPROVALS("Approval queue"),
    RULES("Calculation rules"),
    TEMPLATES("Message templates"),
    HISTORY("Message history"),
    TEST_CONSOLE("Test console"),
    SETTINGS("Settings"),
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

data class RateFlowUiState(
    val destination: AppDestination = AppDestination.DASHBOARD,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val showOnboarding: Boolean = true,
    val platformCapabilities: PlatformCapabilities = PlatformCapabilities(
        platformName = "Unknown",
        applicationVersion = "Loading",
        supportsNotificationAccess = false,
        notificationAccessGranted = false,
        notificationListenerConnected = false,
        supportsWhatsAppPreparation = false,
        whatsAppInstalled = false,
        detail = "Platform capabilities are loading.",
    ),
    val monitoringEnabled: Boolean = true,
    val retentionDays: Int = 90,
    val retainRawNotifications: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val dashboard: DashboardSummary = DashboardSummary(0, 0, 0, 0, 0),
    val conversations: List<MonitoredConversation> = emptyList(),
    val approvalQueue: List<ApprovalQueueItem> = emptyList(),
    val selectedApprovalId: String? = null,
    val calculationRules: List<CalculationRuleDefinition> = emptyList(),
    val templates: List<MessageTemplate> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val recentActivity: List<ProcessingActivityItem> = emptyList(),
    val testInput: String = "FTS: 2650\nG/S Rate: 85.50\nBUY",
    val lastTestResult: WorkflowResult? = null,
    val noticeMessage: String? = null,
    val errorMessage: String? = null,
)

class RateFlowStore(
    private val repository: RateFlowRepository,
    private val workflow: ProcessingWorkflow,
    private val idGenerator: IdGenerator,
    private val platformServices: PlatformServices,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RateFlowUiState())
    val state: StateFlow<RateFlowUiState> = _state.asStateFlow()

    private val approvalStateMachine = ApprovalStateMachine()
    private val sendingPolicy = SendingEligibilityPolicy()

    fun initialize() = launchAction {
        val now = platformServices.nowEpochMillis()
        repository.seedDemonstrationConfiguration(now)
        if (repository.getConversations().none { it.id == "manual-test" }) {
            repository.upsertConversation(
                MonitoredConversation(
                    id = "manual-test",
                    displayName = "Manual test console",
                    type = ConversationType.UNKNOWN,
                    isEnabled = true,
                    lastObservedAtEpochMillis = null,
                ),
            )
        }
        val theme = repository.getSetting("theme")
            ?.let { stored -> ThemePreference.entries.firstOrNull { it.name == stored } }
            ?: ThemePreference.SYSTEM
        val retentionDays = repository.getSetting("retention_days")?.toIntOrNull()?.coerceIn(1, 3_650) ?: 90
        val retainRawNotifications = repository.getSetting("retain_raw_notifications") == "true"
        repository.deleteNotificationsBefore(now - retentionDays * 86_400_000L)
        _state.update {
            it.copy(
                showOnboarding = repository.getSetting("onboarding_complete") != "true",
                monitoringEnabled = repository.getSetting("monitoring_enabled") != "false",
                retentionDays = retentionDays,
                retainRawNotifications = retainRawNotifications,
                themePreference = theme,
                platformCapabilities = platformServices.capabilities(),
            )
        }
        refreshData()
    }

    fun navigate(destination: AppDestination) {
        _state.update { it.copy(destination = destination, noticeMessage = null, errorMessage = null) }
    }

    fun completeOnboarding() = launchAction {
        repository.putSetting("onboarding_complete", "true", platformServices.nowEpochMillis())
        _state.update { it.copy(showOnboarding = false) }
    }

    fun openNotificationAccessSettings() {
        val result = platformServices.openNotificationAccessSettings()
        _state.update {
            if (result.succeeded) it.copy(noticeMessage = result.message) else it.copy(errorMessage = result.message)
        }
    }

    fun refreshCapabilities() {
        _state.update { it.copy(platformCapabilities = platformServices.capabilities()) }
    }

    fun refresh() = launchAction { refreshData() }

    fun updateTestInput(value: String) {
        _state.update { it.copy(testInput = value) }
    }

    fun useTestPreset(value: String) {
        _state.update { it.copy(testInput = value, lastTestResult = null) }
    }

    fun runTestPipeline() = launchAction {
        val current = _state.value
        val result = workflow.process(
            WorkflowInput(
                packageName = "rateflow.manual",
                conversationId = "manual-test",
                conversationDisplayName = "Manual test console",
                content = current.testInput,
                receivedAtEpochMillis = platformServices.nowEpochMillis(),
                isDemonstration = true,
                isManualInput = true,
            ),
        )
        _state.update {
            it.copy(
                lastTestResult = result,
                selectedApprovalId = result.generatedMessageId,
                noticeMessage = if (result.generatedMessage != null) "Demonstration result added to approval queue." else null,
            )
        }
        refreshData()
    }

    fun selectApproval(generatedMessageId: String) {
        _state.update { it.copy(selectedApprovalId = generatedMessageId) }
    }

    fun approveSelected() = transitionSelected(ApprovalEvent.APPROVE)

    fun rejectSelected(reason: String) = transitionSelected(ApprovalEvent.REJECT, reason)

    fun prepareSelectedInWhatsApp() = launchAction {
        val item = selectedApproval() ?: return@launchAction
        val eligibility = sendingPolicy.evaluate(
            HandoffRequest(
                approvalStatus = item.status,
                isDemonstration = item.isDemonstration,
                isValidationValid = item.isValidationValid,
                generatedMessage = item.generatedMessage,
                originalMessage = null,
            ),
        )
        if (!eligibility.isEligible) {
            _state.update { it.copy(errorMessage = eligibility.issues.joinToString(" ") { issue -> issue.message }) }
            return@launchAction
        }
        val handoff = platformServices.prepareGeneratedMessageInWhatsApp(item.generatedMessage)
        if (!handoff.succeeded) {
            _state.update { it.copy(errorMessage = handoff.message) }
            return@launchAction
        }
        val transition = approvalStateMachine.transition(item.status, ApprovalEvent.PREPARE_IN_WHATSAPP, false)
        if (transition.isAllowed) {
            repository.updateApprovalStatus(
                item.generatedMessageId,
                transition.status,
                null,
                platformServices.nowEpochMillis(),
            )
            refreshData()
            _state.update { it.copy(noticeMessage = handoff.message) }
        }
    }

    fun confirmSelectedSent() = transitionSelected(ApprovalEvent.CONFIRM_SENT)

    fun toggleConversation(id: String, enabled: Boolean) = launchAction {
        repository.setConversationEnabled(id, enabled)
        refreshData()
    }

    fun addConversation(displayName: String, type: ConversationType) = launchAction {
        val normalizedName = displayName.trim()
        if (normalizedName.isEmpty()) {
            _state.update { it.copy(errorMessage = "Conversation name is required.") }
            return@launchAction
        }
        repository.upsertConversation(
            MonitoredConversation(
                id = idGenerator.create("conversation"),
                displayName = normalizedName,
                type = type,
                isEnabled = false,
                lastObservedAtEpochMillis = null,
            ),
        )
        refreshData()
        _state.update { it.copy(noticeMessage = "Conversation configuration added. Enable it when its identity is verified.") }
    }

    fun saveTemplate(template: MessageTemplate) = launchAction {
        repository.saveTemplate(template)
        refreshData()
        _state.update { it.copy(noticeMessage = "Template saved locally.") }
    }

    fun createTemplate(name: String, transactionType: TransactionType) {
        val normalizedName = name.trim()
        if (normalizedName.isEmpty()) {
            _state.update { it.copy(errorMessage = "Template name is required.") }
            return
        }
        saveTemplate(
            MessageTemplate(
                id = idGenerator.create("template"),
                name = normalizedName,
                transactionType = transactionType,
                content = "Today's updated {{transaction_type}} rate is {{adjusted_rate}}.",
                isActive = false,
                version = 1,
                isDemonstration = true,
            ),
        )
    }

    fun duplicateTemplate(template: MessageTemplate) {
        saveTemplate(
            template.copy(
                id = idGenerator.create("template"),
                name = "${template.name} copy",
                version = 1,
                isActive = false,
            ),
        )
    }

    fun saveRule(rule: CalculationRuleDefinition, adjustmentText: String, precision: Int) = launchAction {
        val adjustment = runCatching { FixedDecimal.parse(adjustmentText) }.getOrElse {
            _state.update { state -> state.copy(errorMessage = "Enter a valid decimal adjustment.") }
            return@launchAction
        }
        repository.saveCalculationRule(
            rule.copy(
                adjustment = adjustment,
                decimalPrecision = precision.coerceIn(0, 6),
                version = rule.version + 1,
                isDemonstration = true,
            ),
            platformServices.nowEpochMillis(),
        )
        refreshData()
        _state.update { it.copy(noticeMessage = "Demonstration rule saved. Production remains disabled.") }
    }

    fun setMonitoringEnabled(enabled: Boolean) = launchAction {
        repository.putSetting("monitoring_enabled", enabled.toString(), platformServices.nowEpochMillis())
        _state.update { it.copy(monitoringEnabled = enabled) }
    }

    fun setThemePreference(preference: ThemePreference) = launchAction {
        repository.putSetting("theme", preference.name, platformServices.nowEpochMillis())
        _state.update { it.copy(themePreference = preference) }
    }

    fun setRetentionDays(days: Int) = launchAction {
        val normalized = days.coerceIn(1, 3_650)
        val now = platformServices.nowEpochMillis()
        repository.putSetting("retention_days", normalized.toString(), now)
        repository.deleteNotificationsBefore(now - normalized * 86_400_000L)
        refreshData()
        _state.update { it.copy(retentionDays = normalized, noticeMessage = "Retention policy applied locally.") }
    }

    fun setRetainRawNotifications(enabled: Boolean) = launchAction {
        repository.putSetting("retain_raw_notifications", enabled.toString(), platformServices.nowEpochMillis())
        _state.update { it.copy(retainRawNotifications = enabled) }
    }

    fun clearLocalData() = launchAction {
        repository.clearLocalData()
        _state.update {
            RateFlowUiState(
                showOnboarding = false,
                platformCapabilities = platformServices.capabilities(),
                noticeMessage = "Local RateFlow data was deleted.",
            )
        }
    }

    fun restoreDemonstrationConfiguration() = launchAction {
        repository.seedDemonstrationConfiguration(platformServices.nowEpochMillis())
        refreshData()
        _state.update { it.copy(noticeMessage = "Demonstration rules and templates restored.") }
    }

    fun clearFeedback() {
        _state.update { it.copy(noticeMessage = null, errorMessage = null) }
    }

    private fun transitionSelected(event: ApprovalEvent, rejectionReason: String? = null) = launchAction {
        val item = selectedApproval() ?: return@launchAction
        val transition = approvalStateMachine.transition(item.status, event, item.isDemonstration)
        if (!transition.isAllowed) {
            _state.update { it.copy(errorMessage = transition.reason) }
            return@launchAction
        }
        repository.updateApprovalStatus(
            item.generatedMessageId,
            transition.status,
            rejectionReason,
            platformServices.nowEpochMillis(),
        )
        refreshData()
        _state.update { it.copy(noticeMessage = "Approval status updated to ${transition.status.name}.") }
    }

    private fun selectedApproval(): ApprovalQueueItem? {
        val selectedId = _state.value.selectedApprovalId
        return _state.value.approvalQueue.firstOrNull { it.generatedMessageId == selectedId }
    }

    private suspend fun refreshData() {
        val queue = repository.getApprovalQueue()
        _state.update { current ->
            current.copy(
                isLoading = false,
                dashboard = repository.getDashboardSummary(),
                conversations = repository.getConversations(),
                approvalQueue = queue,
                selectedApprovalId = current.selectedApprovalId
                    ?.takeIf { id -> queue.any { it.generatedMessageId == id } }
                    ?: queue.firstOrNull()?.generatedMessageId,
                calculationRules = repository.getCalculationRules(),
                templates = repository.getTemplates(),
                history = repository.getHistory(),
                recentActivity = repository.getRecentActivity(),
                platformCapabilities = platformServices.capabilities(),
            )
        }
    }

    private fun launchAction(action: suspend () -> Unit) {
        scope.launch {
            _state.update { it.copy(isBusy = true, errorMessage = null) }
            runCatching { action() }
                .onFailure { error -> _state.update { it.copy(errorMessage = error.message ?: "Operation failed.") } }
            _state.update { it.copy(isBusy = false, isLoading = false) }
        }
    }
}