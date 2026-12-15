package com.rateflow.domain

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.MonitoredConversation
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
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null),
        )
        repository.seedDemonstrationConfiguration(1_700_000_000_000)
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
        assertEquals("95.50", result.calculationResult?.value?.toPlainString())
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
        repository.seedDemonstrationConfiguration(1_700_000_000_000)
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
        assertEquals(WorkflowDisposition.PRODUCTION_RULES_DISABLED, production.disposition)
        assertTrue(production.issues.any { it.code == "PRODUCTION_RULES_DISABLED" })

        driver.close()
    }
}