package com.rateflow.presentation

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.backup.RateFlowBackupManager
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.domain.workflow.ProcessingWorkflow
import com.rateflow.domain.workflow.SequenceIdGenerator
import com.rateflow.platform.PlatformActionResult
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.platform.PlatformServices
import com.rateflow.platform.PlatformTextResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalCoroutinesApi::class)
class RateFlowStoreBackupTest {
    @Test
    fun wrongPassphraseLeavesPersistentReadableRestoreError() = runTest {
        val sourceDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(sourceDriver)
        val sourceRepository = SqlDelightRateFlowRepository(RateFlowDatabase(sourceDriver))
        sourceRepository.seedDefaultConfiguration(NOW)
        val encryptedBackup = RateFlowBackupManager(sourceRepository)
            .createEncryptedBackup("correct passphrase", NOW)

        val targetDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RateFlowDatabase.Schema.create(targetDriver)
        val targetRepository = SqlDelightRateFlowRepository(RateFlowDatabase(targetDriver))
        val idGenerator = SequenceIdGenerator()
        val store = RateFlowStore(
            repository = targetRepository,
            workflow = ProcessingWorkflow(targetRepository, idGenerator),
            idGenerator = idGenerator,
            platformServices = BackupPlatformServices(encryptedBackup),
            scope = this,
        )

        store.restoreEncryptedBackup("wrong passphrase")
        advanceUntilIdle()

        val expected = "Backup could not be restored. Check the passphrase and selected file."
        assertEquals(expected, store.state.value.backupStatusMessage)
        assertEquals(expected, store.state.value.errorMessage)
        assertFalse(store.state.value.isBusy)
        sourceDriver.close()
        targetDriver.close()
    }

    private class BackupPlatformServices(
        private val encryptedBackup: String,
    ) : PlatformServices {
        override fun nowEpochMillis(): Long = NOW

        override fun deviceBindingId(): String? = null

        override fun capabilities(): PlatformCapabilities = PlatformCapabilities(
            platformName = "Test",
            applicationVersion = "Test",
            supportsNotificationAccess = false,
            notificationAccessGranted = false,
            notificationListenerConnected = false,
            supportsWhatsAppPreparation = false,
            whatsAppInstalled = false,
            detail = "Test",
        )

        override fun openNotificationAccessSettings(): PlatformActionResult =
            PlatformActionResult(false, "Unavailable")

        override fun prepareGeneratedMessageInWhatsApp(
            message: String,
            preferredWhatsAppPackage: String?,
        ): PlatformActionResult = PlatformActionResult(false, "Unavailable")

        override suspend fun saveEncryptedBackup(
            suggestedFileName: String,
            content: String,
        ): PlatformActionResult = PlatformActionResult(false, "Unavailable")

        override suspend fun openEncryptedBackup(): PlatformTextResult =
            PlatformTextResult(true, "Selected", encryptedBackup)
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}