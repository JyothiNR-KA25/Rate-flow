package com.rateflow.desktop

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.di.RateFlowComponent
import com.rateflow.domain.workflow.IdGenerator
import com.rateflow.platform.PlatformActionResult
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.platform.PlatformServices
import com.rateflow.platform.PlatformTextResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileNameExtensionFilter

class DesktopRuntime private constructor(
    val component: RateFlowComponent,
    private val driver: JdbcSqliteDriver,
) {
    fun close() {
        driver.close()
    }

    companion object {
        fun create(scope: CoroutineScope): DesktopRuntime {
            val appData = System.getenv("APPDATA")?.let(Path::of)
                ?: Path.of(System.getProperty("user.home"), ".rateflow")
            val dataDirectory = appData.resolve("RateFlow")
            Files.createDirectories(dataDirectory)
            val databasePath = dataDirectory.resolve("rateflow.db")
            val isNewDatabase = Files.notExists(databasePath)
            val jdbcPath = databasePath.toAbsolutePath().toString().replace('\\', '/')
            val jdbcUrl = "jdbc:sqlite:$jdbcPath"
            val driver = JdbcSqliteDriver(jdbcUrl)
            if (isNewDatabase) {
                RateFlowDatabase.Schema.create(driver)
            } else {
                val oldVersion = readSchemaVersion(jdbcUrl).coerceAtLeast(1L)
                val newVersion = RateFlowDatabase.Schema.version
                if (oldVersion < newVersion) {
                    RateFlowDatabase.Schema.migrate(driver, oldVersion, newVersion)
                }
            }
            val repository = SqlDelightRateFlowRepository(RateFlowDatabase(driver))
            return DesktopRuntime(
                component = RateFlowComponent(
                    repository = repository,
                    idGenerator = DesktopIdGenerator(),
                    platformServices = DesktopPlatformServices(),
                    scope = scope,
                ),
                driver = driver,
            )
        }

        private fun readSchemaVersion(jdbcUrl: String): Long {
            DriverManager.getConnection(jdbcUrl).use { connection ->
                connection.createStatement().use { statement ->
                    statement.executeQuery("PRAGMA user_version").use { resultSet ->
                        if (resultSet.next()) {
                            return resultSet.getLong(1)
                        }
                    }
                }
            }
            return 0L
        }
    }
}

private class DesktopIdGenerator : IdGenerator {
    override fun create(prefix: String): String = "$prefix-${UUID.randomUUID()}"
}

internal class DesktopPlatformServices : PlatformServices {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()

    override fun deviceBindingId(): String? = null

    override fun capabilities(): PlatformCapabilities = PlatformCapabilities(
        platformName = "Windows desktop",
        applicationVersion = "0.3.1",
        supportsNotificationAccess = false,
        notificationAccessGranted = false,
        notificationListenerConnected = false,
        supportsWhatsAppPreparation = false,
        whatsAppInstalled = false,
        detail = "Desktop manages local rules, templates, history, and approvals. Android notification monitoring and WhatsApp handoff are unavailable here.",
    )

    override fun openNotificationAccessSettings(): PlatformActionResult = PlatformActionResult(
        succeeded = false,
        message = "Notification access is an Android-only capability.",
    )

    override fun prepareGeneratedMessageInWhatsApp(message: String, preferredWhatsAppPackage: String?): PlatformActionResult = PlatformActionResult(
        succeeded = false,
        message = "WhatsApp message preparation is disabled on Windows.",
    )

    override suspend fun saveEncryptedBackup(suggestedFileName: String, content: String): PlatformActionResult =
        withContext(Dispatchers.IO) {
            val chooser = JFileChooser().apply {
                dialogTitle = "Export encrypted RateFlow backup"
                selectedFile = java.io.File(suggestedFileName)
                fileFilter = FileNameExtensionFilter("RateFlow encrypted backup (*.rfbackup)", "rfbackup")
            }
            if (showOnEdt { chooser.showSaveDialog(null) } != JFileChooser.APPROVE_OPTION) {
                return@withContext PlatformActionResult(false, "Backup export cancelled.")
            }
            val selected = chooser.selectedFile
            val target = if (selected.name.endsWith(".rfbackup", true)) selected else java.io.File(selected.parentFile, "${selected.name}.rfbackup")
            target.writeText(content)
            PlatformActionResult(true, "Encrypted backup exported to ${target.absolutePath}.")
        }

    override suspend fun openEncryptedBackup(): PlatformTextResult = withContext(Dispatchers.IO) {
        val chooser = JFileChooser().apply {
            dialogTitle = "Restore encrypted RateFlow backup"
            fileFilter = FileNameExtensionFilter("RateFlow encrypted backup (*.rfbackup)", "rfbackup")
        }
        if (showOnEdt { chooser.showOpenDialog(null) } != JFileChooser.APPROVE_OPTION) {
            return@withContext PlatformTextResult(false, "Backup restore cancelled.")
        }
        val selected = chooser.selectedFile
        require(selected.length() <= 10L * 1024L * 1024L) { "Backup exceeds the 10 MB safety limit." }
        PlatformTextResult(true, "Encrypted backup selected.", selected.readText())
    }

    private fun <T> showOnEdt(action: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return action()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }
}