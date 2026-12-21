package com.rateflow.platform

data class PlatformCapabilities(
    val platformName: String,
    val applicationVersion: String,
    val supportsNotificationAccess: Boolean,
    val notificationAccessGranted: Boolean,
    val notificationListenerConnected: Boolean,
    val supportsWhatsAppPreparation: Boolean,
    val whatsAppInstalled: Boolean,
    val detail: String,
)

data class PlatformActionResult(
    val succeeded: Boolean,
    val message: String,
)

data class PlatformTextResult(
    val succeeded: Boolean,
    val message: String,
    val content: String? = null,
)

interface PlatformServices {
    fun nowEpochMillis(): Long
    fun deviceBindingId(): String?
    fun capabilities(): PlatformCapabilities
    fun openNotificationAccessSettings(): PlatformActionResult
    fun prepareGeneratedMessageInWhatsApp(message: String, preferredWhatsAppPackage: String?): PlatformActionResult
        suspend fun saveEncryptedBackup(suggestedFileName: String, content: String): PlatformActionResult
        suspend fun openEncryptedBackup(): PlatformTextResult
}