package com.rateflow.app

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rateflow.data.repository.AndroidKeystoreSensitiveValueProtector
import com.rateflow.domain.model.MessageTemplate
import com.rateflow.domain.model.TransactionType
import com.rateflow.domain.parser.DemonstrationRateParser
import com.rateflow.domain.template.DeterministicTemplateEngine
import com.rateflow.platform.AndroidPlatformServices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidStartupTest {
    @Test
    fun mainActivityReachesResumedState() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
        }
    }

    @Test
    fun templatePatternCompilesAndRendersOnAndroid() {
        val result = DeterministicTemplateEngine().render(
            template = MessageTemplate(
                id = "android-regression",
                name = "Android regression",
                transactionType = TransactionType.BUY,
                content = "Updated {{transaction_type}} rate: {{adjusted_rate}}",
                isActive = true,
                version = 1,
                isDemonstration = true,
            ),
            values = mapOf(
                "transaction_type" to "BUY",
                "adjusted_rate" to "95.50",
            ),
        )

        assertTrue(result.isValid)
        assertEquals("Updated BUY rate: 95.50", result.content)
    }

    @Test
    fun flattenedWhatsAppContentParsesOnAndroid() {
        val result = DemonstrationRateParser().parse(
            "Rates Desk: FTS: 2650, G/S Rate: 86.50, BUY",
        )

        assertTrue(result.issues.isEmpty())
        assertEquals("2650", result.fts?.toPlainString())
        assertEquals("86.50", result.gsRate?.toPlainString())
        assertEquals(TransactionType.BUY, result.transactionType)
    }

    @Test
    fun flexibleNotificationFormattingParsesOnAndroid() {
        val messages = listOf(
            "FTS:1000 G/S Rate:85.50 BUY.",
            "FTS = 1,000; G/S Rate = 85.50; BUY!",
            "FTS - 1000 | G/S Rate - 85.50 | BUY",
            "FTS\n1000\nG/S    Rate\n85.50\nBUY",
        )

        messages.forEach { message ->
            val result = DemonstrationRateParser().parse(message)
            assertTrue("$message: ${result.issues}", result.issues.isEmpty())
            assertEquals("1000", result.fts?.toPlainString())
            assertEquals("85.50", result.gsRate?.toPlainString())
            assertEquals(TransactionType.BUY, result.transactionType)
        }
    }

    @Test
    fun displayedVersionMatchesInstalledPackage() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        @Suppress("DEPRECATION")
        val installedVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName

        assertEquals(installedVersion, AndroidPlatformServices(context).capabilities().applicationVersion)
    }

    @Test
    fun sensitiveValuesUseAndroidKeystoreEncryption() {
        val protector = AndroidKeystoreSensitiveValueProtector()
        val plaintext = "Private WhatsApp notification content"

        val protected = protector.protect(plaintext)

        assertTrue(protected.startsWith("rfenc:v1:"))
        assertTrue(!protected.contains(plaintext))
        assertEquals(plaintext, protector.reveal(protected))
    }
}