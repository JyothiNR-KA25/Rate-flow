package com.rateflow.domain

import com.rateflow.domain.model.ConversationType
import com.rateflow.domain.model.MonitoredConversation
import com.rateflow.domain.model.RawNotification
import com.rateflow.domain.workflow.ConversationAllowlist
import com.rateflow.domain.workflow.NotificationFingerprint
import com.rateflow.domain.workflow.NotificationNormalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationPolicyTest {
    @Test
    fun normalizesSupportedWhatsAppNotificationsConservatively() {
        val normalized = NotificationNormalizer().normalize(
            RawNotification(
                packageName = "com.whatsapp",
                notificationKey = "key-1",
                title = "Rates Team",
                text = "  FTS: 2650\nG/S Rate: 85.50\nBUY  ",
                conversationTitle = "Rates Team",
                timestampEpochMillis = 1_700_000_000_000,
            ),
        )

        assertTrue(normalized.isSupportedSource)
        assertEquals("Rates Team", normalized.conversationDisplayName)
        assertEquals("FTS: 2650\nG/S Rate: 85.50\nBUY", normalized.content)
    }

    @Test
    fun defaultsToIgnoringUnknownAndUnselectedConversations() {
        val allowlist = ConversationAllowlist(
            listOf(
                MonitoredConversation("rates-team", "Rates Team", ConversationType.GROUP, true, null, null),
                MonitoredConversation("disabled", "Disabled", ConversationType.INDIVIDUAL, false, null, null),
            ),
        )

        assertTrue(allowlist.isAllowed("rates-team"))
        assertFalse(allowlist.isAllowed("disabled"))
        assertFalse(allowlist.isAllowed("unknown"))
    }

    @Test
    fun createsStableButContentSensitiveFingerprints() {
        val first = NotificationFingerprint.create("com.whatsapp", "rates-team", "BUY 85.50", 1_700_000_000_123)
        val update = NotificationFingerprint.create("com.whatsapp", "rates-team", "BUY 85.50", 1_700_000_000_999)
        val changed = NotificationFingerprint.create("com.whatsapp", "rates-team", "BUY 86.00", 1_700_000_000_999)

        assertEquals(first, update)
        assertFalse(first == changed)
    }
}