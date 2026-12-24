package com.rateflow.presentation

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SequenceIdGenerator
import com.rateflow.domain.workflow.WorkflowInput
import com.rateflow.platform.PlatformActionResult
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.platform.PlatformServices
import com.rateflow.platform.PlatformTextResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RateFlowStoreActionsTest {
    @Test
    fun navigationFiltersOnboardingAndPlatformFeedbackUpdateState() = runTest {
        val fixture = fixture(this, seedDefaults = false)
        val store = fixture.store

        store.navigate(AppDestination.SETTINGS)
        assertEquals(AppDestination.SETTINGS, store.state.value.destination)
        store.openHistoryWithStatusFilter("INCOMPLETE")
        assertEquals(AppDestination.HISTORY, store.state.value.destination)
        assertEquals("INCOMPLETE", store.state.value.historyStatusFilter)
        store.setHistoryStatusFilter(null)
        assertNull(store.state.value.historyStatusFilter)
        store.openApprovalsWithStatusFilter(ApprovalStatus.NEEDS_MANUAL_REVIEW)
        assertEquals(AppDestination.APPROVALS, store.state.value.destination)
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, store.state.value.approvalStatusFilter)
        store.setApprovalStatusFilter(null)
        assertNull(store.state.value.approvalStatusFilter)

        awaitState(store, { !it.showOnboarding }) { store.completeOnboarding() }
        assertEquals("true", fixture.repository.getSetting("onboarding_complete"))

        store.openNotificationAccessSettings()
        assertEquals("Notification settings opened.", store.state.value.noticeMessage)
        fixture.platform.notificationSettingsResult = PlatformActionResult(false, "Notification settings unavailable.")
        store.openNotificationAccessSettings()
        assertEquals("Notification settings unavailable.", store.state.value.errorMessage)

        fixture.platform.capabilitiesValue = fixture.platform.capabilitiesValue.copy(applicationVersion = "changed")
        store.refreshCapabilities()
        assertEquals("changed", store.state.value.platformCapabilities.applicationVersion)
        store.clearFeedback()
        assertNull(store.state.value.noticeMessage)
        assertNull(store.state.value.errorMessage)
        fixture.driver.close()
    }

    @Test
    fun sourceDestinationAndEveryProcessingSettingPersist() = runTest {
        val fixture = fixture(this)
        fixture.repository.upsertConversation(
            MonitoredConversation("mounika", "Mounika Reddy", ConversationType.INDIVIDUAL, true, null, null),
        )
        val store = fixture.store
        awaitState(store, { it.conversations.size == 1 }) { store.refresh() }

        awaitState(store, { !it.conversations.single().isEnabled }) {
            store.toggleConversation("mounika", false)
        }
        awaitState(store, { it.conversations.single().isEnabled }) {
            store.toggleConversation("mounika", true)
        }
        awaitState(store, { it.conversations.single().defaultTransactionType == TransactionType.SELL }) {
            store.setConversationDefaultSide("mounika", TransactionType.SELL)
        }
        awaitState(store, { it.conversations.single().defaultTransactionType == null }) {
            store.setConversationDefaultSide("mounika", null)
        }

        awaitState(store, { it.errorMessage == "Destination label is required." }) {
            store.addDestination(" ", "Trader Group 1", ConversationType.GROUP)
        }
        awaitState(store, { it.errorMessage == "Destination conversation name is required." }) {
            store.addDestination("G1", " ", ConversationType.GROUP)
        }
        awaitState(store, { it.destinations.size == 1 }) {
            store.addDestination(" G1 ", " Trader Group 1 ", ConversationType.GROUP)
        }
        val destination = store.state.value.destinations.single()
        assertEquals("G1", destination.label)
        assertEquals("Trader Group 1", destination.displayName)
        assertFalse(destination.isActive)
        awaitState(store, { it.destinations.single().isActive }) {
            store.toggleDestination(destination.id, true)
        }

        awaitState(store, { !it.monitoringEnabled }) { store.setMonitoringEnabled(false) }
        awaitState(store, { it.calculationInputField == CalculationInputField.GS_RATE }) {
            store.setCalculationInputField(CalculationInputField.GS_RATE)
        }
        awaitState(store, { it.errorMessage == "At least one FTS label is required." }) {
            store.setExtractionLabels(" ", "G/S Rate")
        }
        awaitState(store, { it.errorMessage == "At least one G/S Rate label is required." }) {
            store.setExtractionLabels("FTS", " ")
        }
        awaitState(store, { it.ftsLabels == "FTS,Final Trade Settlement" }) {
            store.setExtractionLabels(" FTS, Final Trade Settlement ", " G/S Rate, GS Rate ")
        }
        assertEquals("G/S Rate,GS Rate", store.state.value.gsRateLabels)
        awaitState(store, { !it.useGroupingSeparators }) { store.setUseGroupingSeparators(false) }
        awaitState(store, { !it.retainRawNotifications }) { store.setRetainRawNotifications(false) }
        awaitState(store, { it.retentionDays == 1 }) { store.setRetentionDays(0) }
        awaitState(store, { it.retentionDays == 3_650 }) { store.setRetentionDays(4_000) }

        assertEquals("false", fixture.repository.getSetting("monitoring_enabled"))
        assertEquals("GS_RATE", fixture.repository.getSetting("calculation_input_field"))
        assertEquals("FTS,Final Trade Settlement", fixture.repository.getSetting("fts_labels"))
        assertEquals("G/S Rate,GS Rate", fixture.repository.getSetting("gs_rate_labels"))
        assertEquals("false", fixture.repository.getSetting("use_grouping_separators"))
        assertEquals("false", fixture.repository.getSetting("retain_raw_notifications"))
        assertEquals("3650", fixture.repository.getSetting("retention_days"))
        fixture.driver.close()
    }

    @Test
    fun templateCalculationAndAutomationCrudValidateEveryBranch() = runTest {
        val fixture = fixture(this)
        val store = fixture.store
        awaitState(store, { it.calculationRules.size == 2 && it.templates.size == 2 }) { store.refresh() }

        store.createTemplate(" ", TransactionType.BUY)
        assertEquals("Template name is required.", store.state.value.errorMessage)
        store.clearFeedback()
        awaitState(store, { it.templates.size == 3 }) {
            store.createTemplate(" Client BUY ", TransactionType.BUY)
        }
        val createdTemplate = store.state.value.templates.first { it.name == "Client BUY" }
        assertFalse(createdTemplate.isActive)
        awaitState(store, { it.templates.first { template -> template.id == createdTemplate.id }.version == 2 }) {
            store.saveTemplate(createdTemplate.copy(content = "BUY {BUY_RATE}", isActive = true, version = 2))
        }

        val buyRule = store.state.value.calculationRules.first { it.transactionType == TransactionType.BUY }
        awaitState(store, { it.errorMessage == "Enter a valid decimal factor." }) {
            store.saveRule(buyRule, "not-a-number", 2, "HALF_UP")
        }
        awaitState(store, {
            it.calculationRules.first { rule -> rule.id == buyRule.id }.version == buyRule.version + 1
        }) {
            store.saveRule(buyRule, "0.98", 99, "CEILING")
        }
        val savedCalculation = store.state.value.calculationRules.first { it.id == buyRule.id }
        assertEquals("0.98", savedCalculation.adjustment.toPlainString())
        assertEquals(6, savedCalculation.decimalPrecision)
        assertEquals("CEILING", savedCalculation.roundingMode)

        awaitState(store, { it.automationRules.size == 1 }) { store.createAutomationRule() }
        val createdRule = store.state.value.automationRules.single()
        assertFalse(createdRule.isActive)
        assertEquals(KeywordMatchMode.ANY, createdRule.keywordMatchMode)
        assertEquals(TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT, createdRule.transactionIdentificationMethod)
        assertEquals(100, createdRule.priority)

        awaitState(store, { it.errorMessage?.contains("regex", ignoreCase = true) == true }) {
            store.saveAutomationRule(createdRule.copy(contentRegex = "(a+)+$"))
        }
        awaitState(store, { it.errorMessage == "Rule name and at least one FTS label are required." }) {
            store.saveAutomationRule(createdRule.copy(name = ""))
        }
        awaitState(store, { it.automationRules.single().version == 2 }) {
            store.saveAutomationRule(
                createdRule.copy(
                    name = "Mounika to review",
                    isActive = true,
                    destinationConversationId = null,
                    version = 2,
                ),
            )
        }
        assertTrue(store.state.value.automationRules.single().isActive)
        awaitState(store, { it.automationRules.isEmpty() }) {
            store.deleteAutomationRule(createdRule.id)
        }
        fixture.driver.close()
    }

    @Test
    fun approvalLifecycleCoversRejectEditApproveHandoffAndConfirmation() = runTest {
        val fixture = fixture(this)
        fixture.repository.upsertConversation(
            MonitoredConversation("source", "Mounika Reddy", ConversationType.INDIVIDUAL, true, null, null),
        )
        fixture.repository.upsertDestinationConversation(
            DestinationConversation("g1", "G1", "Trader Group 1", ConversationType.GROUP, true, null),
        )
        fixture.workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "source",
                conversationDisplayName = "Mounika Reddy",
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                receivedAtEpochMillis = fixture.platform.nowEpochMillis(),
                isDemonstration = false,
                isManualInput = false,
                retainRawContent = true,
            ),
        )
        val store = fixture.store
        awaitState(store, { it.approvalQueue.size == 1 }) { store.refresh() }

        awaitState(store, { it.errorMessage?.contains("requires explicit approval") == true }) {
            store.prepareSelectedInWhatsApp()
        }
        awaitState(store, { it.approvalQueue.single().status == ApprovalStatus.REJECTED }) {
            store.rejectSelected("Incorrect quote")
        }
        assertTrue(fixture.repository.getRecentActivity().any {
            it.stage == "APPROVAL_REJECTED" && it.detail == "Incorrect quote"
        })

        awaitState(store, { it.errorMessage == "Generated message cannot be empty." }) {
            store.editSelectedGeneratedMessage(" ")
        }
        awaitState(store, {
            it.approvalQueue.single().generatedMessage == "Edited BUY rate 9,900.00" &&
                it.approvalQueue.single().status == ApprovalStatus.PENDING_APPROVAL
        }) {
            store.editSelectedGeneratedMessage(" Edited BUY rate 9,900.00 ")
        }
        awaitState(store, { it.approvalQueue.single().status == ApprovalStatus.APPROVED }) {
            store.approveSelected()
        }

        fixture.platform.handoffResult = PlatformActionResult(false, "WhatsApp unavailable.")
        awaitState(store, { it.errorMessage == "WhatsApp unavailable." }) {
            store.prepareSelectedInWhatsApp()
        }
        assertEquals(ApprovalStatus.APPROVED, store.state.value.approvalQueue.single().status)

        fixture.platform.handoffResult = PlatformActionResult(true, "Prepared in WhatsApp.")
        awaitState(store, { it.approvalQueue.single().status == ApprovalStatus.OPENED_IN_WHATSAPP }) {
            store.prepareSelectedInWhatsApp()
        }
        assertEquals(listOf("Edited BUY rate 9,900.00", "Edited BUY rate 9,900.00"), fixture.platform.handoffMessages)
        awaitState(store, { it.errorMessage?.contains("cannot be edited") == true }) {
            store.editSelectedGeneratedMessage("Too late")
        }
        awaitState(store, { it.errorMessage?.contains("cannot change") == true }) {
            store.setSelectedApprovalDestination(null)
        }
        awaitState(store, { it.approvalQueue.single().status == ApprovalStatus.USER_CONFIRMED_SENT }) {
            store.confirmSelectedSent()
        }
        awaitState(store, { it.errorMessage?.contains("not allowed") == true }) {
            store.confirmSelectedSent()
        }
        fixture.driver.close()
    }

    @Test
    fun historyReprocessAndBackupRecoveryCoverSuccessAndFailures() = runTest {
        val fixture = fixture(this)
        fixture.repository.upsertConversation(
            MonitoredConversation("source", "Mounika Reddy", ConversationType.INDIVIDUAL, true, null, null),
        )
        fixture.repository.upsertDestinationConversation(
            DestinationConversation("g1", "G1", "Trader Group 1", ConversationType.GROUP, true, null),
        )
        fixture.repository.insertIncomingNotification(
            IncomingNotificationRecord(
                id = "missing-content",
                fingerprint = "missing-content-fingerprint",
                conversationId = "source",
                packageName = "com.whatsapp",
                receivedAtEpochMillis = fixture.platform.nowEpochMillis(),
                contentRetained = null,
                isDemonstration = false,
            ),
        )
        val store = fixture.store
        awaitState(store, { it.history.size == 1 }) { store.refresh() }

        awaitState(store, { it.errorMessage?.contains("unavailable") == true }) {
            store.reprocessHistoryItem("unknown", TransactionType.BUY, "10000", "")
        }
        awaitState(store, { it.errorMessage?.contains("Enter corrected") == true }) {
            store.reprocessHistoryItem("missing-content", TransactionType.BUY, "", "")
        }
        awaitState(store, { it.errorMessage == "Manual FTS must be a valid number." }) {
            store.reprocessHistoryItem("missing-content", TransactionType.BUY, "bad", "")
        }
        awaitState(store, { it.errorMessage == "Manual G/S Rate must be a valid number." }) {
            store.reprocessHistoryItem("missing-content", TransactionType.BUY, "10000", "bad")
        }
        awaitState(store, {
            it.destination == AppDestination.APPROVALS && it.approvalQueue.isNotEmpty()
        }) {
            store.reprocessHistoryItem("missing-content", TransactionType.BUY, "10,000", "100")
        }
        assertEquals("9900.00", store.state.value.approvalQueue.single().calculatedValue)

        awaitState(store, { it.errorMessage?.contains("at least 8") == true }) {
            store.exportEncryptedBackup("short")
        }
        awaitState(store, { it.backupStatusMessage == "Backup exported." }) {
            store.exportEncryptedBackup("valid passphrase")
        }
        val exported = assertNotNull(fixture.platform.exportedContent)
        fixture.platform.importResult = PlatformTextResult(false, "Backup selection cancelled.")
        awaitState(store, { it.backupStatusMessage == "Backup selection cancelled." }) {
            store.restoreEncryptedBackup("valid passphrase")
        }

        awaitState(store, { it.conversations.isEmpty() && it.destinations.isEmpty() }) {
            store.clearLocalData()
        }
        fixture.platform.importResult = PlatformTextResult(true, "Selected.", exported)
        awaitState(store, { it.backupStatusMessage?.startsWith("Encrypted configuration restored") == true }) {
            store.restoreEncryptedBackup("valid passphrase")
        }
        assertTrue(store.state.value.conversations.all { !it.isEnabled })
        assertTrue(store.state.value.destinations.all { !it.isActive })
        fixture.driver.close()
    }

    private suspend fun fixture(
        scope: CoroutineScope,
        seedDefaults: Boolean = true,
    ): Fixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        if (seedDefaults) repository.seedDefaultConfiguration(1_700_000_000_000)
        val idGenerator = SequenceIdGenerator()
        val workflow = ProcessingWorkflow(repository, idGenerator)
        val platform = FakePlatformServices()
        val store = RateFlowStore(repository, workflow, idGenerator, platform, scope)
        return Fixture(driver, repository, workflow, platform, store)
    }

    private suspend fun CoroutineScope.awaitState(
        store: RateFlowStore,
        predicate: (RateFlowUiState) -> Boolean,
        action: () -> Unit,
    ): RateFlowUiState {
        val result = async { store.state.first { state -> !state.isBusy && predicate(state) } }
        action()
        return result.await()
    }

    private data class Fixture(
        val driver: JdbcSqliteDriver,
        val repository: SqlDelightRateFlowRepository,
        val workflow: ProcessingWorkflow,
        val platform: FakePlatformServices,
        val store: RateFlowStore,
    )

    private class FakePlatformServices : PlatformServices {
        private var now = 1_700_000_100_000L
        var capabilitiesValue = PlatformCapabilities(
            platformName = "Test",
            applicationVersion = "test",
            supportsNotificationAccess = true,
            notificationAccessGranted = true,
            notificationListenerConnected = true,
            supportsWhatsAppPreparation = true,
            whatsAppInstalled = true,
            detail = "Test capabilities",
        )
        var notificationSettingsResult = PlatformActionResult(true, "Notification settings opened.")
        var handoffResult = PlatformActionResult(true, "Prepared in WhatsApp.")
        val handoffMessages = mutableListOf<String>()
        var exportedContent: String? = null
        var importResult = PlatformTextResult(false, "Backup selection cancelled.")

        override fun nowEpochMillis(): Long = now++
        override fun deviceBindingId(): String = "android:test-device"
        override fun capabilities(): PlatformCapabilities = capabilitiesValue
        override fun openNotificationAccessSettings(): PlatformActionResult = notificationSettingsResult

        override fun prepareGeneratedMessageInWhatsApp(
            message: String,
            preferredWhatsAppPackage: String?,
        ): PlatformActionResult {
            handoffMessages += message
            return handoffResult
        }

        override suspend fun saveEncryptedBackup(
            suggestedFileName: String,
            content: String,
        ): PlatformActionResult {
            exportedContent = content
            return PlatformActionResult(true, "Backup exported.")
        }

        override suspend fun openEncryptedBackup(): PlatformTextResult = importResult
    }
}
