package com.rateflow.presentation

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.desktop.DesktopPlatformServices
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SequenceIdGenerator
import com.rateflow.domain.workflow.WorkflowInput
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RateFlowStoreDestinationReviewTest {
    @Test
    fun unresolvedDestinationMustBeSelectedBeforeApproval() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(NOW)
        repository.upsertConversation(
            MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("destination-g1", "G1", "Trader Group 1", ConversationType.GROUP, true, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("destination-g2", "G2", "Trader Group 2", ConversationType.GROUP, true, null),
        )
        val idGenerator = SequenceIdGenerator()
        val workflow = ProcessingWorkflow(repository, idGenerator)
        workflow.process(
            WorkflowInput(
                packageName = "com.whatsapp",
                conversationId = "rates-team",
                conversationDisplayName = "Rates Team",
                content = "FTS: 10000\nG/S Rate: 10000\nBUY",
                receivedAtEpochMillis = NOW,
                isDemonstration = false,
                isManualInput = false,
            ),
        )
        val store = RateFlowStore(
            repository = repository,
            workflow = workflow,
            idGenerator = idGenerator,
            platformServices = DesktopPlatformServices(),
            scope = this,
        )

        suspend fun runStoreAction(action: () -> Unit) {
            val completed = async {
                store.state.first { it.isBusy }
                store.state.first { !it.isBusy }
            }
            action()
            completed.await()
        }

        runStoreAction(store::refresh)
        val approvalBlocked = async {
            store.state.first {
                !it.isBusy && it.errorMessage == "Select one active destination before approval."
            }
        }
        store.approveSelected()
        approvalBlocked.await()

        val unresolved = repository.getApprovalQueue().single()
        assertEquals(ApprovalStatus.NEEDS_MANUAL_REVIEW, unresolved.status)
        assertNull(unresolved.destinationConversationId)
        assertEquals("Select one active destination before approval.", store.state.value.errorMessage)

        runStoreAction { store.setSelectedApprovalDestination("destination-g2") }
        val selected = repository.getApprovalQueue().single()
        assertEquals(ApprovalStatus.PENDING_APPROVAL, selected.status)
        assertEquals("destination-g2", selected.destinationConversationId)

        repository.setDestinationConversationEnabled("destination-g2", false)
        runStoreAction(store::approveSelected)
        assertEquals(ApprovalStatus.PENDING_APPROVAL, repository.getApprovalQueue().single().status)
        assertEquals("Select one active destination before approval.", store.state.value.errorMessage)

        repository.setDestinationConversationEnabled("destination-g2", true)
        runStoreAction(store::approveSelected)
        assertEquals(ApprovalStatus.APPROVED, repository.getApprovalQueue().single().status)
        driver.close()
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}