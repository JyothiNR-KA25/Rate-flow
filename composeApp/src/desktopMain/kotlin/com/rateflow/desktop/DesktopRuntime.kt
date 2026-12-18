package com.rateflow.desktop

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.rateflow.data.database.RateFlowDatabase
import com.rateflow.data.repository.SqlDelightRateFlowRepository
import com.rateflow.di.RateFlowComponent
import com.rateflow.domain.workflow.IdGenerator
import com.rateflow.platform.PlatformActionResult
import com.rateflow.platform.PlatformCapabilities
import com.rateflow.platform.PlatformServices
import kotlinx.coroutines.CoroutineScope
import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID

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
        applicationVersion = "0.1.3",
        supportsNotificationAccess = false,
        notificationAccessGranted = false,
        notificationListenerConnected = false,
        supportsWhatsAppPreparation = false,
        whatsAppInstalled = false,
        detail = "Desktop manages local rules, templates, tests, and approvals. Android notification monitoring and WhatsApp handoff are unavailable here.",
    )

    override fun openNotificationAccessSettings(): PlatformActionResult = PlatformActionResult(
        succeeded = false,
        message = "Notification access is an Android-only capability.",
    )

    override fun prepareGeneratedMessageInWhatsApp(message: String, preferredWhatsAppPackage: String?): PlatformActionResult = PlatformActionResult(
        succeeded = false,
        message = "WhatsApp message preparation is disabled on Windows.",
    )
}