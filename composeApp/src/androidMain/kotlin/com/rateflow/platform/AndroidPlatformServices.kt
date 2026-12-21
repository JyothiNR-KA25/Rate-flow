package com.rateflow.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.rateflow.app.notification.RateFlowNotificationListenerService

object NotificationListenerConnectionState {
    @Volatile
    var isConnected: Boolean = false
}

class AndroidPlatformServices(
    private val context: Context,
) : PlatformServices {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()

    override fun deviceBindingId(): String? = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ANDROID_ID,
    )?.takeIf { it.isNotBlank() }?.let { "android:$it" }

    override fun capabilities(): PlatformCapabilities {
        val accessGranted = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        return PlatformCapabilities(
            platformName = "Android",
            applicationVersion = installedApplicationVersion(),
            supportsNotificationAccess = true,
            notificationAccessGranted = accessGranted,
            notificationListenerConnected = accessGranted && NotificationListenerConnectionState.isConnected,
            supportsWhatsAppPreparation = true,
            whatsAppInstalled = installedWhatsAppPackage() != null,
            detail = when {
                !accessGranted -> "Notification access is not granted. Monitoring cannot start."
                !NotificationListenerConnectionState.isConnected -> "Notification access is granted; the listener is waiting to connect."
                else -> "The local notification listener is connected. Only explicitly monitored conversations are processed."
            },
        )
    }

    override fun openNotificationAccessSettings(): PlatformActionResult = runCatching {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
            putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, RateFlowNotificationListenerService::class.java).flattenToString(),
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        PlatformActionResult(true, "Review RateFlow notification access in Android settings, then return and refresh status.")
    }.getOrElse {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            PlatformActionResult(true, "Review RateFlow notification access in Android settings, then return and refresh status.")
        }.getOrElse { error ->
            PlatformActionResult(false, error.message ?: "Android notification access settings could not be opened.")
        }
    }

    override fun prepareGeneratedMessageInWhatsApp(
        message: String,
        preferredWhatsAppPackage: String?,
    ): PlatformActionResult {
        val whatsAppPackage = resolveWhatsAppPackage(preferredWhatsAppPackage)
            ?: return PlatformActionResult(false, "The authorized WhatsApp profile is unavailable on this device.")
        return runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(whatsAppPackage)
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(sendIntent)
            PlatformActionResult(
                true,
                "Generated text was prepared in WhatsApp. Verify the recipient and press Send manually.",
            )
        }.getOrElse { error ->
            PlatformActionResult(false, error.message ?: "WhatsApp could not open the generated message.")
        }
    }

    override suspend fun saveEncryptedBackup(suggestedFileName: String, content: String): PlatformActionResult =
        BackupTransferCoordinator.export(context, suggestedFileName, content)

    override suspend fun openEncryptedBackup(): PlatformTextResult =
        BackupTransferCoordinator.import(context)

    private fun installedWhatsAppPackage(): String? =
        listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { packageName ->
            context.packageManager.getLaunchIntentForPackage(packageName) != null
        }

    private fun resolveWhatsAppPackage(preferredWhatsAppPackage: String?): String? {
        val preferred = preferredWhatsAppPackage?.trim().takeUnless { it.isNullOrEmpty() }
        if (preferred != null) {
            return preferred.takeIf { packageName ->
                context.packageManager.getLaunchIntentForPackage(packageName) != null
            }
        }
        return installedWhatsAppPackage()
    }

    @Suppress("DEPRECATION")
    private fun installedApplicationVersion(): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
}