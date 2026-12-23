package com.rateflow.presentation

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.desktop.DesktopPlatformServices
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SequenceIdGenerator
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RateFlowStoreDataResetTest {
    @Test
    fun clearLocalDataReseedsRequiredDefaultsAndRemovesUserConfiguration() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(NOW)
        repository.upsertConversation(
            MonitoredConversation("source", "Source", ConversationType.GROUP, true, null, NOW),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("destination", "Client", "Client", ConversationType.GROUP, true, NOW),
        )
        val idGenerator = SequenceIdGenerator()
        val store = RateFlowStore(
            repository = repository,
            workflow = ProcessingWorkflow(repository, idGenerator),
            idGenerator = idGenerator,
            platformServices = DesktopPlatformServices(),
            scope = this,
        )

        val actionCompleted = async {
            store.state.first { it.isBusy }
            store.state.first { !it.isBusy }
        }
        store.clearLocalData()
        actionCompleted.await()

        assertTrue(repository.getConversations().isEmpty())
        assertTrue(repository.getDestinationConversations().isEmpty())
        assertEquals(2, repository.getCalculationRules().size)
        assertEquals(2, repository.getTemplates().size)
        assertEquals(2, store.state.value.calculationRules.size)
        assertEquals(2, store.state.value.templates.size)
        driver.close()
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}