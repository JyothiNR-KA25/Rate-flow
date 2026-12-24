package com.rateflow.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.IncomingNotificationRecord
import com.rateflow.data.repository.SensitiveValueProtector
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.model.AutomationRuleDefinition
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.CalculationRuleDefinition
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.DestinationConversation
import com.rateflow.domain.model.FixedDecimal
import com.rateflow.domain.model.KeywordMatchMode
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.TransactionIdentificationMethod
import com.rateflow.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.Path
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
                defaultTransactionType = null,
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
        repository.upsertDestinationConversation(
            DestinationConversation(
                id = "dest-ops",
                label = "Ops group",
                displayName = "Ops WhatsApp",
                type = ConversationType.GROUP,
                isActive = true,
                lastSelectedAtEpochMillis = 1_700_000_000_050,
            ),
        )

        val notification = IncomingNotificationRecord(
            id = "notification-1",
            fingerprint = "fingerprint-1",
            conversationId = "rates-team",
            packageName = "com.whatsapp",
            receivedAtEpochMillis = 1_700_000_000_000,
            contentRetained = "FTS: 10000\nG/S Rate: 10000\nBUY",
            isDemonstration = false,
        )

        assertTrue(repository.insertIncomingNotification(notification))
        assertFalse(repository.insertIncomingNotification(notification.copy(id = "notification-2")))
        assertTrue(repository.isDuplicate("fingerprint-1"))
        assertEquals("Rates Team", repository.getConversations().single().displayName)
        assertEquals("Ops group", repository.getDestinationConversations().single().label)
        assertEquals("BUY update", repository.getTemplates().single().name)
        val context = repository.getNotificationReprocessContext("notification-1")
        val history = repository.getHistory().single { it.notificationId == "notification-1" }
        assertEquals("FTS: 10000\nG/S Rate: 10000\nBUY", context?.contentRetained)
        assertEquals("com.whatsapp", context?.packageName)
        assertEquals("rates-team", history.conversationId)
        assertEquals("com.whatsapp", history.packageName)
        assertEquals("FTS: 10000\nG/S Rate: 10000\nBUY", history.contentRetained)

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
        val atCutoff = old.copy(
            id = "at-cutoff",
            fingerprint = "cutoff-fingerprint",
            receivedAtEpochMillis = 1_500,
        )
        repository.insertIncomingNotification(old)
        repository.insertIncomingNotification(atCutoff)
        repository.insertIncomingNotification(recent)

        repository.deleteNotificationsBefore(1_500)

        assertFalse(repository.isDuplicate("old-fingerprint"))
        assertTrue(repository.isDuplicate("cutoff-fingerprint"))
        assertTrue(repository.isDuplicate("recent-fingerprint"))
        assertEquals(2, repository.getDashboardSummary().totalProcessed)
        driver.close()
    }

    @Test
    fun deletesLegacyConversationAndItsProcessingRecords() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.upsertConversation(
            MonitoredConversation("manual-test", "Manual test console", ConversationType.UNKNOWN, true, null, null),
        )
        repository.insertIncomingNotification(
            IncomingNotificationRecord(
                id = "manual-notification",
                fingerprint = "manual-fingerprint",
                conversationId = "manual-test",
                packageName = "rateflow.manual",
                receivedAtEpochMillis = 1_000,
                contentRetained = "FTS: 1000 BUY",
                isDemonstration = true,
            ),
        )

        repository.deleteConversationAndRecords("manual-test")

        assertTrue(repository.getConversations().isEmpty())
        assertFalse(repository.isDuplicate("manual-fingerprint"))
        assertTrue(repository.getHistory().isEmpty())
        driver.close()
    }

    @Test
    fun deactivatesLegacyFlaggedRulesAndTemplates() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.saveCalculationRule(
            CalculationRuleDefinition(
                id = "legacy-rule",
                name = "Legacy rule",
                transactionType = TransactionType.BUY,
                adjustment = FixedDecimal.parse("0.99"),
                decimalPrecision = 2,
                roundingMode = "HALF_UP",
                version = 1,
                isActive = true,
                isDemonstration = true,
            ),
            1_000,
        )
        repository.saveTemplate(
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

        repository.deactivateLegacyConfiguration()

        assertFalse(repository.getCalculationRules().single().isActive)
        assertFalse(repository.getTemplates().single().isActive)
        driver.close()
    }

    @Test
    fun persistsCompleteAutomationRuleConfiguration() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
        repository.seedDefaultConfiguration(1_700_000_000_000)
        repository.upsertConversation(
            MonitoredConversation("source-one", "Source", ConversationType.GROUP, true, null, null),
        )
        repository.upsertDestinationConversation(
            DestinationConversation("destination-one", "Destination", "Target", ConversationType.GROUP, true, null),
        )
        val expected = AutomationRuleDefinition(
            id = "automation-one",
            name = "Primary rates rule",
            isActive = true,
            sourceConversationId = "source-one",
            includeKeywords = listOf("FTS", "urgent"),
            excludeKeywords = listOf("ignore"),
            keywordMatchMode = KeywordMatchMode.ALL,
            contentRegex = "FTS\\s*:\\s*[0-9,]+",
            ftsLabels = listOf("FTS", "Final Trade Settlement"),
            gsRateLabels = listOf("G/S Rate"),
            calculationInputField = CalculationInputField.FTS,
            transactionIdentificationMethod = TransactionIdentificationMethod.KEYWORD_THEN_SOURCE_DEFAULT,
            calculationRuleId = "default-buy-rule-v1",
            templateId = "default-buy-template-v1",
            destinationConversationId = "destination-one",
            priority = 100,
            version = 3,
        )

        repository.saveAutomationRule(expected, 1_700_000_000_100)

        assertEquals(expected, repository.getAutomationRules().single())
        driver.close()
    }

    @Test
    fun protectsSensitiveValuesBeforeWritingAndRevealsThemOnRead() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val database = RateFlowDatabase(driver)
        val protector = object : SensitiveValueProtector {
            override fun protect(value: String): String = "protected:$value"
            override fun reveal(value: String): String = value.removePrefix("protected:")
        }
        val repository = SqlDelightRateFlowRepository(database, protector)
        val template = MessageTemplate(
            id = "protected-template",
            name = "Private template",
            transactionType = TransactionType.BUY,
            content = "Private generated {{adjusted_rate}}",
            isActive = true,
            version = 1,
            isDemonstration = false,
        )

        repository.saveTemplate(template)
        repository.putSetting("private-setting", "private-value", 1_700_000_000_000)

        val storedTemplate = database.rateFlowQueries.selectTemplates().executeAsOne()
        assertTrue(storedTemplate.template_name.startsWith("protected:"))
        assertTrue(storedTemplate.template_content.startsWith("protected:"))
        assertTrue(database.rateFlowQueries.selectSetting("private-setting").executeAsOne().startsWith("protected:"))
        assertEquals(template, repository.getTemplates().single())
        assertEquals("private-value", repository.getSetting("private-setting"))
        driver.close()
    }

    @Test
    fun migratesExistingPlaintextSensitiveValuesInPlace() = runTest {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(driver)
        val database = RateFlowDatabase(driver)
        database.rateFlowQueries.upsertSetting("legacy-setting", "legacy-value", 1L)
        database.rateFlowQueries.insertTemplate(
            id = "legacy-template",
            template_name = "Legacy template",
            transaction_type = TransactionType.BUY.name,
            template_content = "Legacy {{adjusted_rate}}",
            is_active = 1,
            template_version = 1,
            is_demonstration = 0,
            updated_at = 1,
        )
        val protector = object : SensitiveValueProtector {
            override fun protect(value: String): String = if (value.startsWith("protected:")) value else "protected:$value"
            override fun reveal(value: String): String = value.removePrefix("protected:")
        }
        val repository = SqlDelightRateFlowRepository(database, protector)

        repository.protectExistingSensitiveData()

        assertTrue(database.rateFlowQueries.selectSetting("legacy-setting").executeAsOne().startsWith("protected:"))
        assertTrue(database.rateFlowQueries.selectTemplates().executeAsOne().template_content.startsWith("protected:"))
        assertEquals("legacy-value", repository.getSetting("legacy-setting"))
        assertEquals("Legacy {{adjusted_rate}}", repository.getTemplates().single().content)
        driver.close()
    }

    @Test
    fun migratesVersionOneSnapshotToCurrentSchema() {
        val workspace = Path.of(System.getProperty("user.dir"))
        val snapshot = listOf(
            workspace.resolve("composeApp/src/commonMain/sqldelight/databases/1.db"),
            workspace.resolve("src/commonMain/sqldelight/databases/1.db"),
        ).firstOrNull(Files::exists) ?: error("Version-one schema snapshot is unavailable.")
        val migratedFile = Files.createTempFile("rateflow-migration-", ".db")
        Files.copy(snapshot, migratedFile, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        val driver = JdbcSqliteDriver("jdbc:sqlite:${migratedFile.toAbsolutePath().toString().replace('\\', '/')}")

        RateFlowDatabase.Schema.migrate(driver, 1, RateFlowDatabase.Schema.version)

        val database = RateFlowDatabase(driver)
        assertTrue(RateFlowDatabase.Schema.version >= 3)
        assertTrue(database.rateFlowQueries.selectDestinationConversations().executeAsList().isEmpty())
        assertTrue(database.rateFlowQueries.selectAutomationRules().executeAsList().isEmpty())
        driver.close()
        Files.deleteIfExists(migratedFile)
    }
}