package com.rateflow.domain

import com.rateflow.domain.workflow.AuthorizationBindingPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthorizationBindingPolicyTest {
    private val policy = AuthorizationBindingPolicy()

    @Test
    fun bindsFirstObservedDeviceAndWhatsAppProfile() {
        val result = policy.evaluate(
            runtimeDeviceId = "android:device-01",
            incomingWhatsAppPackage = "com.whatsapp",
            storedDeviceId = null,
            storedWhatsAppPackage = null,
        )

        assertTrue(result.isAllowed)
        assertEquals("android:device-01", result.bindings?.deviceId)
        assertEquals("com.whatsapp", result.bindings?.whatsAppPackage)
    }

    @Test
    fun rejectsDeviceMismatchAfterBinding() {
        val result = policy.evaluate(
            runtimeDeviceId = "android:device-02",
            incomingWhatsAppPackage = "com.whatsapp",
            storedDeviceId = "android:device-01",
            storedWhatsAppPackage = "com.whatsapp",
        )

        assertFalse(result.isAllowed)
        assertEquals("DEVICE_AUTHORIZATION_MISMATCH", result.issue?.code)
    }

    @Test
    fun rejectsDifferentWhatsAppProfilePackageAfterBinding() {
        val result = policy.evaluate(
            runtimeDeviceId = "android:device-01",
            incomingWhatsAppPackage = "com.whatsapp.w4b",
            storedDeviceId = "android:device-01",
            storedWhatsAppPackage = "com.whatsapp",
        )

        assertFalse(result.isAllowed)
        assertEquals("WHATSAPP_PROFILE_MISMATCH", result.issue?.code)
    }

    @Test
    fun rejectsUnavailableDeviceAndTreatsBlankBindingsAsUnbound() {
        val unavailable = policy.evaluate(null, "com.whatsapp", null, null)
        val blankBindings = policy.evaluate(" android:device-01 ", "com.whatsapp", " ", " ")

        assertFalse(unavailable.isAllowed)
        assertEquals("DEVICE_ID_UNAVAILABLE", unavailable.issue?.code)
        assertTrue(blankBindings.isAllowed)
        assertEquals("android:device-01", blankBindings.bindings?.deviceId)
        assertEquals("com.whatsapp", blankBindings.bindings?.whatsAppPackage)
    }
}
