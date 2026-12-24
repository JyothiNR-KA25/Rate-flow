package com.rateflow.domain

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SequenceIdGenerator
import com.rateflow.domain.workflow.WorkflowDisposition
import com.rateflow.domain.workflow.WorkflowInput
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProcessingWorkflowTest {
    @Test
    fun processesFlexibleWhatsAppNotificationToApproval() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "client-destination",
                label = "Client Broadcast",
                displayName = "Client Broadcast",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = null,
            ),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "Rates 🔹 FTS👉1,000. G/S    Rate = 85.50; BUY!",
                receivedAtEpochMillis = 1_700_000_000_000,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(ApprovalStatus.PENDING_APPROVAL, result.approvalStatus)
        assertEquals("990.00", result.calculationResult?.value?.toPlainString())
        assertTrue(result.issues.isEmpty())
        assertNotNull(result.generatedMessage)

        driver.close()
    }

    @Test
    fun processesDemoInputPersistsApprovalAndStopsDuplicates() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "client-destination",
                label = "Client Broadcast",
                displayName = "Client Broadcast",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = null,
            ),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())
        val input = WorkflowInput(
            packageName = "rateflow.manual",
            conversationId = "rates-team",
            conversationDisplayName = "Rates Team",
            content = "FTS: 2650\nG/S Rate: 85.50\nBUY",
            receivedAtEpochMillis = 1_700_000_000_000,
            isDemonstration = true,
            isManualInput = true,
        )

        val result = workflow.process(input)

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(ApprovalStatus.PENDING_APPROVAL, result.approvalStatus)
        assertEquals("2623.50", result.calculationResult?.value?.toPlainString())
        assertNotNull(result.generatedMessage)
        assertFalse(result.generatedMessage.contains(input.content))
        assertTrue(result.stages.all { it.succeeded })

        val queue = repository.getApprovalQueue()
        assertEquals(1, queue.size)
        assertTrue(queue.single().isDemonstration)
        assertEquals("Rates Team", queue.single().sourceConversation)

        repository.updateApprovalStatus(
            generatedMessageId = queue.single().generatedMessageId,
            status = ApprovalStatus.APPROVED,
            rejectionReason = null,
            updatedAtEpochMillis = 1_700_000_000_500,
        )
        assertEquals(ApprovalStatus.APPROVED, repository.getApprovalQueue().single().status)

        repository.updateGeneratedMessageContent(
            generatedMessageId = queue.single().generatedMessageId,
            generatedContent = "Edited generated rate message",
            auditEventId = "audit-content-edit",
            updatedAtEpochMillis = 1_700_000_000_600,
        )
        val contentEdited = repository.getApprovalQueue().single()
        assertEquals(ApprovalStatus.PENDING_APPROVAL, contentEdited.status)
        assertEquals("Edited generated rate message", contentEdited.generatedMessage)

        repository.updateApprovalStatus(
            generatedMessageId = queue.single().generatedMessageId,
            status = ApprovalStatus.APPROVED,
            rejectionReason = null,
            updatedAtEpochMillis = 1_700_000_000_700,
        )
        repository.updateGeneratedMessageDestination(
            generatedMessageId = queue.single().generatedMessageId,
            destinationConversationId = "client-destination",
            auditEventId = "audit-destination-edit",
            updatedAtEpochMillis = 1_700_000_000_800,
        )
        assertEquals(ApprovalStatus.PENDING_APPROVAL, repository.getApprovalQueue().single().status)
        assertTrue(repository.getRecentActivity().any { it.stage == "MANUAL_EDIT" })

        val duplicate = workflow.process(input)
        assertEquals(WorkflowDisposition.DUPLICATE, duplicate.disposition)
        assertNull(duplicate.generatedMessage)

        driver.close()
    }

    @Test
    fun doesNotCalculateIncompleteOrUnconfiguredProductionInput() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val incomplete = workflow.process(
            WorkflowInput(
                packageName = "rateflow.manual",
                conversationId = null,
                conversationDisplayName = "Manual test",
                content = "G/S Rate: 85.50\nSELL",
                receivedAtEpochMillis = 1_700_000_001_000,
                isDemonstration = true,
                isManualInput = true,
            ),
        )
        assertEquals(WorkflowDisposition.INCOMPLETE, incomplete.disposition)
        assertNull(incomplete.calculationResult)
        assertNull(incomplete.generatedMessage)

        val unselected = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "not-enabled",
                conversationDisplayName = "Not Enabled",
                content = "FTS: 2650\nG/S Rate: 85.50\nBUY",
                receivedAtEpochMillis = 1_700_000_001_500,
                isDemonstration = true,
                isManualInput = false,
            ),
        )
        assertEquals(WorkflowDisposition.IGNORED, unselected.disposition)
        assertTrue(unselected.issues.any { it.code == "CONVERSATION_NOT_MONITORED" })

        val production = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 2650\nG/S Rate: 85.50\nBUY",
                receivedAtEpochMillis = 1_700_000_002_000,
                isDemonstration = false,
                isManualInput = false,
            ),
        )
        assertEquals(WorkflowDisposition.INCOMPLETE, production.disposition)
        assertTrue(production.issues.any { it.code == "DESTINATION_NOT_CONFIGURED" })

        driver.close()
    }

    @Test
    fun queuesMultipleActiveDestinationsForSelectionDuringReview() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation("destination-g1", "G1", "Trader Group 1", ConversationType.GROUP, true, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("destination-g2", "G2", "Trader Group 2", ConversationType.GROUP, true, null),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                receivedAtEpochMillis = 1_700_000_002_500,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, result.approvalStatus)
        assertEquals("9900.00", result.calculationResult?.value?.toPlainString())
        assertNotNull(result.generatedMessage)
        val queued = repository.getApprovalQueue().single()
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, queued.status)
        assertNull(queued.destinationConversationId)
        driver.close()
    }

    @Test
    fun allowsProductionInputWithNonDemonstrationConfiguration() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "client-destination",
                label = "Client Broadcast",
                displayName = "Client Broadcast",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = null,
            ),
        )
        repository.saveCalculationRule(
            CalculationRuleDefinition(
                id = "prod-buy-rule-v3",
                name = "BUY x0.99 production",
                transactionType = TransactionType.BUY,
                adjustment = FixedDecimal.parse("0.99"),
                decimalPrecision = 2,
                roundingMode = "HALF_UP",
                version = 3,
                isActive = true,
                isDemonstration = false,
            ),
            updatedAtEpochMillis = 1_700_000_000_100,
        )
        repository.saveTemplate(
            MessageTemplate(
                id = "prod-buy-template-v3",
                name = "BUY production",
                transactionType = TransactionType.BUY,
                content = "Today's updated {{transaction_type}} rate is {{adjusted_rate}}.\n\nThank you.",
                isActive = true,
                version = 3,
                isDemonstration = false,
            ),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 2650\nG/S Rate: 85.50\nBUY",
                receivedAtEpochMillis = 1_700_000_000_200,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertNotNull(result.generatedMessage)
        assertFalse(repository.getApprovalQueue().single().isDemonstration)

        driver.close()
    }

    @Test
    fun usesSourceDefaultSideWhenKeywordIsMissing() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, TransactionType.BUY, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "client-destination",
                label = "Client Broadcast",
                displayName = "Client Broadcast",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = null,
            ),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000\nG/S Rate: 10000",
                receivedAtEpochMillis = 1_700_000_000_300,
                isDemonstration = true,
                isManualInput = false,
                sourceDefaultTransactionType = TransactionType.BUY,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(TransactionType.BUY, result.parseResult?.transactionType)
        assertEquals("9900.00", result.calculationResult?.value?.toPlainString())
        driver.close()
    }

    @Test
    fun flagsConflictWhenKeywordAndSourceDefaultDisagree() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, TransactionType.SELL, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                receivedAtEpochMillis = 1_700_000_000_400,
                isDemonstration = true,
                isManualInput = false,
                sourceDefaultTransactionType = TransactionType.SELL,
            ),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, result.disposition)
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, result.approvalStatus)
        assertTrue(result.issues.any { it.code == "TRANSACTION_SIDE_CONFLICT" })
        driver.close()
    }

    @Test
    fun manualOverrideResolvesConflictAndContinuesProcessing() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, TransactionType.SELL, null),
        )
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "client-destination",
                label = "Client Broadcast",
                displayName = "Client Broadcast",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = null,
            ),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                receivedAtEpochMillis = 1_700_000_000_500,
                isDemonstration = true,
                isManualInput = false,
                sourceDefaultTransactionType = TransactionType.SELL,
                manualTransactionOverride = TransactionType.BUY,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(TransactionType.BUY, result.parseResult?.transactionType)
        assertTrue(result.issues.isEmpty())
        driver.close()
    }

    @Test
    fun automationRuleDrivesExtractionCalculationTemplateAndDestination() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("client", "Client", "Client", ConversationType.GROUP, true, null),
        )
        repository.saveAutomationRule(
            automationRule(
                ftsLabels = listOf("Final Trade Settlement"),
                includeKeywords = listOf("urgent"),
                contentRegex = "Final Trade Settlement\\s*:\\s*[0-9,]+",
                stripTokens = listOf("USD"),
                minimumInputValue = FixedDecimal.parse("1000"),
                maximumInputValue = FixedDecimal.parse("20000"),
            ),
            1_700_000_000_100,
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "URGENT Final Trade Settlement: 10,000 USD BUY",
                receivedAtEpochMillis = 1_700_000_000_200,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals("9900.00", result.calculationResult?.value?.toPlainString())
        assertEquals("client", repository.getApprovalQueue().single().destinationConversationId)
        driver.close()
    }

    @Test
    fun automationRuleRejectsInputOutsideConfiguredBounds() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertConversation(MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null))
        repository.upsertDestinationConversation(DestinationConversation("client", "Client", "Client", ConversationType.GROUP, true, null))
        repository.saveAutomationRule(
            automationRule(minimumInputValue = FixedDecimal.parse("1000"), maximumInputValue = FixedDecimal.parse("20000")),
            1_700_000_000_100,
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 500 BUY",
                receivedAtEpochMillis = 1_700_000_000_250,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, result.disposition)
        assertTrue(result.issues.any { it.code == "CALCULATION_INPUT_OUT_OF_BOUNDS" })
        driver.close()
    }

    @Test
    fun conflictingAutomationRulesRequireManualReview() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("client", "Client", "Client", ConversationType.GROUP, true, null),
        )
        repository.saveAutomationRule(automationRule(id = "one"), 1_700_000_000_100)
        repository.saveAutomationRule(
            automationRule(id = "two", templateId = "default-sell-template-v1"),
            1_700_000_000_101,
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000 BUY",
                receivedAtEpochMillis = 1_700_000_000_300,
                isDemonstration = false,
                isManualInput = false,
            ),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, result.disposition)
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, result.approvalStatus)
        assertTrue(result.issues.any { it.code == "AUTOMATION_RULE_CONFLICT" })
        assertNull(result.generatedMessage)
        driver.close()
    }

    @Test
    fun manualFieldCorrectionReprocessesWithoutRetainedNotificationText() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertDestinationConversation(
            DestinationConversation("client", "Client", "Client", ConversationType.GROUP, true, null),
        )
        val workflow = ProcessingWorkflow(repository, SequenceIdGenerator())

        val result = workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = null,
                conversationDisplayName = "Manual correction",
                content = "",
                receivedAtEpochMillis = 1_700_000_000_400,
                isDemonstration = false,
                isManualInput = true,
                manualTransactionOverride = TransactionType.BUY,
                manualFtsOverride = FixedDecimal.parse("10000"),
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals("9900.00", result.calculationResult?.value?.toPlainString())
        assertTrue(result.stages.any { it.stage.name == "MANUAL_CORRECTION" && it.succeeded })
        driver.close()
    }

    @Test
    fun automationRuleUsesGsRateAsCalculationInput() = runTest {
        val fixture = workflowFixture(
            automationRule(calculationInputField = CalculationInputField.GS_RATE),
        )

        val result = fixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 100\nBUY"),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals(CalculationInputField.GS_RATE, result.calculationResult?.inputField)
        assertEquals("99.00", result.calculationResult?.value?.toPlainString())
        fixture.driver.close()
    }

    @Test
    fun automationRulesCoverKeywordAndSourceDefaultIdentificationMethods() = runTest {
        val keywordFixture = workflowFixture(
            automationRule(transactionIdentificationMethod = TransactionIdentificationMethod.KEYWORD),
            sourceDefault = TransactionType.SELL,
        )
        val keywordResult = keywordFixture.workflow.process(
            workflowInput(
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                sourceDefault = TransactionType.SELL,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, keywordResult.disposition)
        assertEquals(TransactionType.BUY, keywordResult.parseResult?.transactionType)
        keywordFixture.driver.close()

        val sourceFixture = workflowFixture(
            automationRule(transactionIdentificationMethod = TransactionIdentificationMethod.SOURCE_DEFAULT),
            sourceDefault = TransactionType.BUY,
        )
        val sourceResult = sourceFixture.workflow.process(
            workflowInput(
                content = "FTS: 10000\nG/S Rate: 10000",
                sourceDefault = TransactionType.BUY,
            ),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, sourceResult.disposition)
        assertEquals(TransactionType.BUY, sourceResult.parseResult?.transactionType)
        sourceFixture.driver.close()
    }

    @Test
    fun manualRequiredStopsUntilManualSideIsProvided() = runTest {
        val fixture = workflowFixture(
            automationRule(transactionIdentificationMethod = TransactionIdentificationMethod.MANUAL_REQUIRED),
        )

        val unresolved = fixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 10000\nBUY"),
        )
        val resolved = fixture.workflow.process(
            workflowInput(
                content = "FTS: 10001\nG/S Rate: 10000\nBUY",
                manualOverride = TransactionType.BUY,
                timestamp = 1_700_000_001_000,
            ),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, unresolved.disposition)
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, unresolved.approvalStatus)
        assertTrue(unresolved.issues.any { it.code == "MANUAL_TRANSACTION_REQUIRED" })
        assertNull(unresolved.calculationResult)
        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, resolved.disposition)
        assertEquals(TransactionType.BUY, resolved.parseResult?.transactionType)
        assertEquals("9900.99", resolved.calculationResult?.value?.toPlainString())
        fixture.driver.close()
    }

    @Test
    fun inactiveAutomationRuleAndInactiveBoundDestinationStopProcessing() = runTest {
        val inactiveRuleFixture = workflowFixture(automationRule(isActive = false))
        val inactiveRule = inactiveRuleFixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 10000\nBUY"),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, inactiveRule.disposition)
        assertTrue(inactiveRule.issues.any { it.code == "AUTOMATION_RULE_NOT_MATCHED" })
        inactiveRuleFixture.driver.close()

        val inactiveDestinationFixture = workflowFixture(automationRule(), destinationActive = false)
        val inactiveDestination = inactiveDestinationFixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 10000\nBUY"),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, inactiveDestination.disposition)
        assertTrue(inactiveDestination.issues.any { it.code == "DESTINATION_NOT_CONFIGURED" })
        inactiveDestinationFixture.driver.close()
    }

    @Test
    fun automationBoundsAreInclusiveAtBothLimits() = runTest {
        val fixture = workflowFixture(
            automationRule(
                minimumInputValue = FixedDecimal.parse("1000"),
                maximumInputValue = FixedDecimal.parse("20000"),
            ),
        )

        val minimum = fixture.workflow.process(workflowInput("FTS: 1000\nG/S Rate: 10\nBUY"))
        val maximum = fixture.workflow.process(
            workflowInput("FTS: 20000\nG/S Rate: 10\nBUY", timestamp = 1_700_000_001_000),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, minimum.disposition)
        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, maximum.disposition)
        fixture.driver.close()
    }

    @Test
    fun individualSourceAndDestinationProcessLikeGroups() = runTest {
        val fixture = workflowFixture(
            automationRule(),
            sourceType = ConversationType.INDIVIDUAL,
            destinationType = ConversationType.INDIVIDUAL,
        )

        val result = fixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 10000\nBUY"),
        )

        assertEquals(WorkflowDisposition.QUEUED_FOR_APPROVAL, result.disposition)
        assertEquals("client", fixture.repository.getApprovalQueue().single().destinationConversationId)
        fixture.driver.close()
    }

    @Test
    fun mismatchedBoundCalculationAndTemplateStopProcessing() = runTest {
        val fixture = workflowFixture(
            automationRule(
                calculationRuleId = "default-sell-rule-v1",
                templateId = "default-sell-template-v1",
            ),
        )

        val result = fixture.workflow.process(
            workflowInput("FTS: 10000\nG/S Rate: 10000\nBUY"),
        )

        assertEquals(WorkflowDisposition.INCOMPLETE, result.disposition)
        assertTrue(result.issues.any { it.code == "CALCULATION_RULE_CONFLICT" })
        assertTrue(result.issues.any { it.code == "TEMPLATE_CONFLICT" })
        fixture.driver.close()
    }

    private data class WorkflowFixture(
        val driver: JdbcSqliteDriver,
        val repository: SqlDelightRateFlowRepository,
        val workflow: ProcessingWorkflow,
    )

    private suspend fun workflowFixture(
        rule: AutomationRuleDefinition,
        sourceDefault: TransactionType? = null,
        sourceType: ConversationType = ConversationType.GROUP,
        destinationType: ConversationType = ConversationType.GROUP,
        destinationActive: Boolean = true,
    ): WorkflowFixture {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", sourceType, true, sourceDefault, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("client", "Client", "Client", destinationType, destinationActive, null),
        )
        repository.saveAutomationRule(rule, 1_700_000_000_100)
        return WorkflowFixture(driver, repository, ProcessingWorkflow(repository, SequenceIdGenerator()))
    }

    private fun workflowInput(
        content: String,
        sourceDefault: TransactionType? = null,
        manualOverride: TransactionType? = null,
        timestamp: Long = 1_700_000_000_500,
    ) = WorkflowInput(
        packageName = "com.whatsapp",
        conversationId = "rates-team",
        conversationDisplayName = "Rates Team",
        content = content,
        receivedAtEpochMillis = timestamp,
        isDemonstration = false,
        isManualInput = false,
        sourceDefaultTransactionType = sourceDefault,
        manualTransactionOverride = manualOverride,
    )

    private fun automationRule(
        id: String = "automation-one",
        templateId: String = "default-buy-template-v1",
        ftsLabels: List<String> = listOf("FTS"),
        includeKeywords: List<String> = emptyList(),
        contentRegex: String? = null,
        stripTokens: List<String> = emptyList(),
        minimumInputValue: FixedDecimal? = null,
        maximumInputValue: FixedDecimal? = null,
        calculationInputField: CalculationInputField = CalculationInputField.FTS,
        transactionIdentificationMethod: TransactionIdentificationMethod = TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT,
        calculationRuleId: String = "default-buy-rule-v1",
        destinationConversationId: String? = "client",
        isActive: Boolean = true,
    ) = AutomationRuleDefinition(
        id = id,
        name = id,
        isActive = isActive,
        sourceConversationId = "rates-team",
        includeKeywords = includeKeywords,
        excludeKeywords = emptyList(),
        keywordMatchMode = KeywordMatchMode.ANY,
        contentRegex = contentRegex,
        ftsLabels = ftsLabels,
        gsRateLabels = listOf("G/S Rate"),
        calculationInputField = calculationInputField,
        transactionIdentificationMethod = transactionIdentificationMethod,
        calculationRuleId = calculationRuleId,
        templateId = templateId,
        destinationConversationId = destinationConversationId,
        priority = 100,
        version = 1,
        stripTokens = stripTokens,
        minimumInputValue = minimumInputValue,
        maximumInputValue = maximumInputValue,
    )
}