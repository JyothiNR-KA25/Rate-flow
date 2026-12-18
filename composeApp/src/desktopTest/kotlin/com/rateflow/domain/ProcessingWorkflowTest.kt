package com.rateflow.domain

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionType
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
}