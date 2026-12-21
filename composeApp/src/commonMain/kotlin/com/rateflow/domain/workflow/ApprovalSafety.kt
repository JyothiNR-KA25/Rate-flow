package com.rateflow.domain.workflow

import com.rateflow.domain.model.ApprovalEvent
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.model.ProcessingIssue

data class TransitionResult(
    val status: ApprovalStatus,
    val isAllowed: Boolean,
    val reason: String? = null,
)

class ApprovalStateMachine {
    fun transition(
        current: ApprovalStatus,
        event: ApprovalEvent,
    ): TransitionResult {
        val next = when (event) {
            ApprovalEvent.APPROVE -> if (current in setOf(ApprovalStatus.PENDING_APPROVAL, ApprovalStatus.NEEDS_MANUAL_REVIEW)) {
                ApprovalStatus.APPROVED
            } else {
                null
            }
            ApprovalEvent.REJECT -> if (
                current in setOf(
                    ApprovalStatus.PENDING_APPROVAL,
                    ApprovalStatus.NEEDS_MANUAL_REVIEW,
                    ApprovalStatus.APPROVED,
                )
            ) {
                ApprovalStatus.REJECTED
            } else {
                null
            }
            ApprovalEvent.CONTENT_CHANGED -> if (
                current in setOf(
                    ApprovalStatus.PENDING_APPROVAL,
                    ApprovalStatus.NEEDS_MANUAL_REVIEW,
                    ApprovalStatus.APPROVED,
                    ApprovalStatus.REJECTED,
                    ApprovalStatus.OPENED_IN_WHATSAPP,
                    ApprovalStatus.PREPARED_IN_WHATSAPP,
                )
            ) {
                ApprovalStatus.PENDING_APPROVAL
            } else {
                null
            }
            ApprovalEvent.PREPARE_IN_WHATSAPP -> if (current == ApprovalStatus.APPROVED) {
                ApprovalStatus.OPENED_IN_WHATSAPP
            } else {
                null
            }
            ApprovalEvent.CONFIRM_SENT -> if (
                current == ApprovalStatus.OPENED_IN_WHATSAPP ||
                current == ApprovalStatus.PREPARED_IN_WHATSAPP
            ) {
                ApprovalStatus.USER_CONFIRMED_SENT
            } else {
                null
            }
        }
        return if (next == null) {
            TransitionResult(current, false, "Transition $event is not allowed from $current.")
        } else {
            TransitionResult(next, true)
        }
    }
}

data class HandoffRequest(
    val approvalStatus: ApprovalStatus,
    val isDemonstration: Boolean,
    val isValidationValid: Boolean,
    val generatedMessage: String,
    val originalMessage: String?,
)

data class EligibilityResult(
    val issues: List<ProcessingIssue>,
) {
    val isEligible: Boolean = issues.isEmpty()
}

class SendingEligibilityPolicy {
    fun evaluate(request: HandoffRequest): EligibilityResult {
        val issues = mutableListOf<ProcessingIssue>()
        if (request.approvalStatus != ApprovalStatus.APPROVED) {
            issues += ProcessingIssue("NOT_APPROVED", "The generated message requires explicit approval.")
        }
        if (!request.isValidationValid) {
            issues += ProcessingIssue("INVALID_MESSAGE", "The generated message did not pass validation.")
        }
        if (request.generatedMessage.isBlank()) {
            issues += ProcessingIssue("EMPTY_MESSAGE", "The generated message is empty.")
        }
        if (
            request.originalMessage != null &&
            canonicalMessage(request.generatedMessage) == canonicalMessage(request.originalMessage)
        ) {
            issues += ProcessingIssue("ORIGINAL_MESSAGE_BLOCKED", "The original message cannot be forwarded.")
        }
        return EligibilityResult(issues)
    }

    private fun canonicalMessage(value: String): String =
        value.lowercase().filter(Char::isLetterOrDigit)
}