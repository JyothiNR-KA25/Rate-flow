package com.rateflow.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SqlDelightRateFlowRepositoryTest {
    @Test
    fun persistsConversationsTemplatesAndNotificationFingerprints() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))

        repository.upsertConversation(
            MonitoredConversation(
                id = "rates-team",
                displayName = "Rates Team",
                type = ConversationType.GROUP,
                isEnabled = true,
                lastObservedAtEpochMillis = 1_700_000_000_000,
            ),
        )
        repository.saveTemplate(
            MessageTemplate(
                id = "buy-template",
                name = "BUY update",
                transactionType = TransactionType.BUY,
                content = "Updated BUY rate: {{adjusted_rate}}",
                isActive = true,
                version = 1,
                isDemonstration = true,
            ),
        )

        val notification = IncomingNotificationRecord(
            id = "notification-1",
            fingerprint = "fingerprint-1",
            conversationId = "rates-team",
            packageName = "com.whatsapp",
            receivedAtEpochMillis = 1_700_000_000_000,
            contentRetained = null,
            isDemonstration = false,
        )

        assertTrue(repository.insertIncomingNotification(notification))
        assertFalse(repository.insertIncomingNotification(notification.copy(id = "notification-2")))
        assertTrue(repository.isDuplicate("fingerprint-1"))
        assertEquals("Rates Team", repository.getConversations().single().displayName)
        assertEquals("BUY update", repository.getTemplates().single().name)

        driver.close()
    }

    @Test
    fun deletesNotificationRecordsOlderThanRetentionCutoff() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        val old = IncomingNotificationRecord(
            id = "old",
            fingerprint = "old-fingerprint",
            conversationId = null,
            packageName = "rateflow.manual",
            receivedAtEpochMillis = 1_000,
            contentRetained = null,
            isDemonstration = true,
        )
        val recent = old.copy(
            id = "recent",
            fingerprint = "recent-fingerprint",
            receivedAtEpochMillis = 2_000,
        )
        repository.insertIncomingNotification(old)
        repository.insertIncomingNotification(recent)

        repository.deleteNotificationsBefore(1_500)

        assertFalse(repository.isDuplicate("old-fingerprint"))
        assertTrue(repository.isDuplicate("recent-fingerprint"))
        assertEquals(1, repository.getDashboardSummary().totalProcessed)
        driver.close()
    }
}