package com.rateflow.app.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.rateflow.app.RateFlowApplication
import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.CalculationInputField
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.workflow.AuthorizationBindingPolicy
import com.rateflow.domain.workflow.WorkflowInput
import com.rateflow.platform.NotificationListenerConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class RateFlowNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val authorizationBindingPolicy = AuthorizationBindingPolicy()

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationListenerConnectionState.isConnected = true
        applicationRuntime().component.store.refresh()
    }

    override fun onListenerDisconnected() {
        NotificationListenerConnectionState.isConnected = false
        applicationRuntime().component.store.refresh()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(statusBarNotification: StatusBarNotification?) {
        val posted = statusBarNotification ?: return
        if (posted.packageName !in supportedPackages) return
        if (posted.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val content = extractContent(posted)
        serviceScope.launch {
            val runtime = applicationRuntime()
            if (runtime.repository.getSetting("monitoring_enabled") == "false") return@launch
            val calculationInputField = runtime.repository.getSetting("calculation_input_field")
                ?.let { value -> CalculationInputField.entries.firstOrNull { it.name == value } }
                ?: CalculationInputField.FTS
            val ftsLabels = runtime.repository.getSetting("fts_labels").toLabelList(default = listOf("FTS"))
            val gsRateLabels = runtime.repository.getSetting("gs_rate_labels").toLabelList(default = listOf("G/S Rate"))
            val now = runtime.platformServices.nowEpochMillis()
            val bindingDecision = authorizationBindingPolicy.evaluate(
                runtimeDeviceId = runtime.platformServices.deviceBindingId(),
                incomingWhatsAppPackage = posted.packageName,
                storedDeviceId = runtime.repository.getSetting("authorized_device_id"),
                storedWhatsAppPackage = runtime.repository.getSetting("authorized_whatsapp_package"),
            )
            if (!bindingDecision.isAllowed || bindingDecision.bindings == null) {
                runtime.repository.putSetting(
                    "authorization_error",
                    bindingDecision.issue?.message ?: "Authorization failed.",
                    now,
                )
                runtime.component.store.refresh()
                return@launch
            }

            runtime.repository.putSetting("authorized_device_id", bindingDecision.bindings.deviceId, now)
            runtime.repository.putSetting("authorized_whatsapp_package", bindingDecision.bindings.whatsAppPackage, now)
            runtime.repository.putSetting("authorization_error", "", now)

            val existing = runtime.repository.getConversations().firstOrNull { it.id == content.conversationId }
            runtime.repository.upsertConversation(
                MonitoredConversation(
                    id = content.conversationId,
                    displayName = content.conversationDisplayName,
                    type = content.conversationType,
                    isEnabled = existing?.isEnabled ?: false,
                    defaultTransactionType = existing?.defaultTransactionType,
                    lastObservedAtEpochMillis = posted.postTime,
                ),
            )
            if (existing?.isEnabled != true) {
                runtime.component.store.refresh()
                return@launch
            }

            runtime.component.workflow.process(
                WorkflowInput(
                    packageName = posted.packageName,
                    conversationId = content.conversationId,
                    conversationDisplayName = content.conversationDisplayName,
                    content = content.messageText,
                    receivedAtEpochMillis = posted.postTime,
                    isDemonstration = false,
                    isManualInput = false,
                    sourceDefaultTransactionType = existing?.defaultTransactionType,
                    calculationInputField = calculationInputField,
                    ftsLabels = ftsLabels,
                    gsRateLabels = gsRateLabels,
                    useGroupingSeparators = runtime.repository.getSetting("use_grouping_separators") != "false",
                    retainRawContent = runtime.repository.getSetting("retain_raw_notifications") != "false",
                    sourceNotificationKey = posted.key,
                ),
            )
            runtime.component.store.refresh()
        }
    }

    override fun onDestroy() {
        NotificationListenerConnectionState.isConnected = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun extractContent(posted: StatusBarNotification): NotificationContent {
        val notification = posted.notification
        val extras = notification.extras
        val messagingStyle = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        val latestMessage = messagingStyle?.messages?.maxByOrNull { it.timestamp }
        val conversationTitle = messagingStyle?.conversationTitle?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            ?: "Unknown WhatsApp conversation"
        val shortcutId = notification.shortcutId?.takeIf { it.isNotBlank() }
        val conversationId = shortcutId?.let { "${posted.packageName}:shortcut:$it" }
            ?: "${posted.packageName}:title:${conversationTitle.toConversationKey()}"
        val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        return NotificationContent(
            conversationId = conversationId,
            conversationDisplayName = conversationTitle,
            conversationType = if (isGroup) ConversationType.GROUP else ConversationType.INDIVIDUAL,
            messageText = latestMessage?.text?.toString()
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
        )
    }

    private fun String.toConversationKey(): String = lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .ifEmpty { "unknown" }

    private fun String?.toLabelList(default: List<String>): List<String> = this
        ?.split(',')
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() }
        ?.ifEmpty { default }
        ?: default

    private fun applicationRuntime() = (application as RateFlowApplication).runtime

    private data class NotificationContent(
        val conversationId: String,
        val conversationDisplayName: String,
        val conversationType: ConversationType,
        val messageText: String,
    )

    companion object {
        private val supportedPackages = setOf("com.whatsapp", "com.whatsapp.w4b")
    }
}