package com.rateflow.desktop

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopPlatformServicesTest {
    @Test
    fun reportsAndroidOnlyCapabilitiesAsUnsupported() {
        val services = DesktopPlatformServices()
        val capabilities = services.capabilities()

        assertFalse(capabilities.supportsNotificationAccess)
        assertFalse(capabilities.notificationAccessGranted)
        assertFalse(capabilities.supportsWhatsAppPreparation)
        assertFalse(capabilities.whatsAppInstalled)
        assertFalse(services.openNotificationAccessSettings().succeeded)
        assertFalse(services.prepareGeneratedMessageInWhatsApp("Generated rate message").succeeded)
        assertTrue(capabilities.detail.contains("unavailable", ignoreCase = true))
    }
}