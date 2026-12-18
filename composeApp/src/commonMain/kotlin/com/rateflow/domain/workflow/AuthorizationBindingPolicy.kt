package com.rateflow.domain.workflow

import com.rateflow.domain.model.ProcessingIssue

data class AuthorizationBindings(
    val deviceId: String,
    val whatsAppPackage: String,
)

data class AuthorizationDecision(
    val isAllowed: Boolean,
    val bindings: AuthorizationBindings?,
    val issue: ProcessingIssue? = null,
)

class AuthorizationBindingPolicy {
    fun evaluate(
        runtimeDeviceId: String?,
        incomingWhatsAppPackage: String,
        storedDeviceId: String?,
        storedWhatsAppPackage: String?,
    ): AuthorizationDecision {
        val normalizedDeviceId = runtimeDeviceId?.trim().takeUnless { it.isNullOrEmpty() }
            ?: return AuthorizationDecision(
                isAllowed = false,
                bindings = null,
                issue = ProcessingIssue(
                    code = "DEVICE_ID_UNAVAILABLE",
                    message = "This device cannot be verified for single-device authorization.",
                ),
            )

        val authorizedDeviceId = storedDeviceId?.trim().takeUnless { it.isNullOrEmpty() } ?: normalizedDeviceId
        if (authorizedDeviceId != normalizedDeviceId) {
            return AuthorizationDecision(
                isAllowed = false,
                bindings = null,
                issue = ProcessingIssue(
                    code = "DEVICE_AUTHORIZATION_MISMATCH",
                    message = "This installation is not the authorized device for RateFlow processing.",
                ),
            )
        }

        val authorizedPackage = storedWhatsAppPackage?.trim().takeUnless { it.isNullOrEmpty() } ?: incomingWhatsAppPackage
        if (authorizedPackage != incomingWhatsAppPackage) {
            return AuthorizationDecision(
                isAllowed = false,
                bindings = null,
                issue = ProcessingIssue(
                    code = "WHATSAPP_PROFILE_MISMATCH",
                    message = "Incoming notification is from an unapproved WhatsApp profile package.",
                ),
            )
        }

        return AuthorizationDecision(
            isAllowed = true,
            bindings = AuthorizationBindings(
                deviceId = authorizedDeviceId,
                whatsAppPackage = authorizedPackage,
            ),
        )
    }
}
