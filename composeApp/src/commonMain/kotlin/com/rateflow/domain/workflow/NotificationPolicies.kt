package com.rateflow.domain.workflow

import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.NormalizedNotification
import com.rateflow.domain.model.ProcessingIssue
import com.rateflow.domain.model.RawNotification

class NotificationNormalizer(
    private val supportedPackages: Set<String> = setOf("com.whatsapp", "com.whatsapp.w4b"),
) {
    fun normalize(raw: RawNotification): NormalizedNotification {
        val displayName = raw.conversationTitle?.trim().takeUnless { it.isNullOrEmpty() }
            ?: raw.title?.trim().takeUnless { it.isNullOrEmpty() }
        val content = raw.text.orEmpty().replace("\r\n", "\n").trim()
        val supported = raw.packageName in supportedPackages
        val issues = buildList {
            if (!supported) add(ProcessingIssue("UNSUPPORTED_SOURCE", "Notification source is not supported."))
            if (displayName == null) add(ProcessingIssue("AMBIGUOUS_CONVERSATION", "Conversation identity is unavailable."))
            if (content.isEmpty()) add(ProcessingIssue("MISSING_CONTENT", "Notification content is unavailable."))
        }
        return NormalizedNotification(
            packageName = raw.packageName,
            notificationKey = raw.notificationKey,
            conversationKey = displayName?.toConversationKey(),
            conversationDisplayName = displayName,
            content = content,
            timestampEpochMillis = raw.timestampEpochMillis,
            isSupportedSource = supported,
            isIdentityReliable = displayName != null,
            issues = issues,
        )
    }

    private fun String.toConversationKey(): String = lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .takeIf { it.isNotEmpty() }
        ?: "unknown"
}

class ConversationAllowlist(conversations: List<MonitoredConversation>) {
    private val enabledIds = conversations.filter { it.isEnabled }.mapTo(mutableSetOf()) { it.id }

    fun isAllowed(conversationId: String?): Boolean = conversationId != null && conversationId in enabledIds
}

object NotificationFingerprint {
    fun create(
        packageName: String,
        conversationKey: String,
        content: String,
        timestampEpochMillis: Long,
    ): String {
        val normalizedContent = content.trim().replace(Regex("\\s+"), " ")
        val timestampBucket = timestampEpochMillis / 1_000L
        val input = "$packageName|$conversationKey|$normalizedContent|$timestampBucket"
        var hash = -3750763034362895579L
        input.forEach { character ->
            hash = hash xor character.code.toLong()
            hash *= 1099511628211L
        }
        return hash.toULong().toString(16).padStart(16, '0')
    }
}