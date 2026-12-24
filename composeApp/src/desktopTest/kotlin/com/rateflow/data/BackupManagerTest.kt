package com.rateflow.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.backup.RateFlowBackupManager
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class BackupManagerTest {
    @Test
    fun encryptedBackupRestoresConfigurationIntoIndependentDatabase() = runTest {
        val sourceDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(sourceDriver)
        val sourceRepository = SqlDelightRateFlowRepository(RateFlowDatabase(sourceDriver))
        sourceRepository.seedDefaultConfiguration(1_700_000_000_000)
        sourceRepository.putSetting("retention_days", "120", 1_700_000_000_000)
        sourceRepository.upsertConversation(
            MonitoredConversation("source", "Rates Source", ConversationType.GROUP, true, null, null),
        )
        sourceRepository.upsertDestinationConversation(
            DestinationConversation("destination", "Client", "Client Group", ConversationType.GROUP, true, null),
        )
        val sourceManager = RateFlowBackupManager(sourceRepository)

        val encrypted = sourceManager.createEncryptedBackup("correct horse battery staple", 1_700_000_000_500)

        assertTrue(encrypted.startsWith("RFBACKUP1:"))
        assertTrue(!encrypted.contains("Rates Source"))

        val targetDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(targetDriver)
        val targetRepository = SqlDelightRateFlowRepository(RateFlowDatabase(targetDriver))
        val targetManager = RateFlowBackupManager(targetRepository)
        targetManager.restoreEncryptedBackup(encrypted, "correct horse battery staple", 1_700_000_001_000)

        assertEquals("120", targetRepository.getSetting("retention_days"))
        assertEquals("Rates Source", targetRepository.getConversations().single().displayName)
        assertEquals("Client", targetRepository.getDestinationConversations().single().label)
        assertEquals(2, targetRepository.getCalculationRules().size)
        assertEquals(2, targetRepository.getTemplates().size)
        assertFails { targetManager.restoreEncryptedBackup(encrypted, "wrong password", 1_700_000_001_100) }
        sourceDriver.close()
        targetDriver.close()
    }

    @Test
    fun rejectsBackupContainingLegacyFlaggedConfiguration() = runTest {
        val sourceDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(sourceDriver)
        val sourceRepository = SqlDelightRateFlowRepository(RateFlowDatabase(sourceDriver))
        sourceRepository.saveTemplate(
            MessageTemplate(
                id = "legacy-template",
                name = "Legacy template",
                transactionType = TransactionType.BUY,
                content = "{{adjusted_rate}}",
                isActive = true,
                version = 1,
                isDemonstration = true,
            ),
        )
        val encrypted = RateFlowBackupManager(sourceRepository)
            .createEncryptedBackup("correct horse battery staple", 1_000)
        val targetDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(targetDriver)

        assertFails {
            RateFlowBackupManager(SqlDelightRateFlowRepository(RateFlowDatabase(targetDriver)))
                .restoreEncryptedBackup(encrypted, "correct horse battery staple", 2_000)
        }

        sourceDriver.close()
        targetDriver.close()
    }

    @Test
    fun rejectsShortPassphrasesMalformedPayloadsAndCorruptedCiphertext() = runTest {
        val sourceDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(sourceDriver)
        val sourceManager = RateFlowBackupManager(
            SqlDelightRateFlowRepository(RateFlowDatabase(sourceDriver)),
        )
        val encrypted = sourceManager.createEncryptedBackup("valid passphrase", 1_000)
        val targetDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(targetDriver)
        val targetManager = RateFlowBackupManager(
            SqlDelightRateFlowRepository(RateFlowDatabase(targetDriver)),
        )
        val corrupted = encrypted.dropLast(4) + "AAAA"

        assertFails { sourceManager.createEncryptedBackup("short", 1_000) }
        assertFails { targetManager.restoreEncryptedBackup("not-a-rateflow-backup", "valid passphrase", 2_000) }
        assertFails { targetManager.restoreEncryptedBackup("RFBACKUP1:%%%%", "valid passphrase", 2_000) }
        assertFails { targetManager.restoreEncryptedBackup(corrupted, "valid passphrase", 2_000) }
        sourceDriver.close()
        targetDriver.close()
    }
}