package com.rateflow.domain

import com.rateflow.domain.model.ApprovalEvent
import com.rateflow.domain.model.ApprovalStatus
import com.rateflow.domain.workflow.ApprovalStateMachine
import com.rateflow.domain.workflow.HandoffRequest
import com.rateflow.domain.workflow.SendingEligibilityPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApprovalSafetyTest {
    private val stateMachine = ApprovalStateMachine()

    @Test
    fun supportsApprovalRejectionAndContentInvalidation() {
        assertEquals(
            ApprovalStatus.APPROVED,
            stateMachine.transition(ApprovalStatus.PENDING_APPROVAL, ApprovalEvent.APPROVE).status,
        )
        assertEquals(
            ApprovalStatus.APPROVED,
            stateMachine.transition(ApprovalStatus.NEEDS_MANUAL_REVIEW, ApprovalEvent.APPROVE).status,
        )
        assertEquals(
            ApprovalStatus.REJECTED,
            stateMachine.transition(ApprovalStatus.PENDING_APPROVAL, ApprovalEvent.REJECT).status,
        )
        assertEquals(
            ApprovalStatus.PENDING_APPROVAL,
            stateMachine.transition(ApprovalStatus.APPROVED, ApprovalEvent.CONTENT_CHANGED).status,
        )
    }

    @Test
    fun rejectsInvalidStateTransitions() {
        val result = stateMachine.transition(ApprovalStatus.REJECTED, ApprovalEvent.PREPARE_IN_WHATSAPP)

        assertFalse(result.isAllowed)
        assertEquals(ApprovalStatus.REJECTED, result.status)
    }

    @Test
    fun usesOpenedInWhatsAppBeforeUserConfirmation() {
        val opened = stateMachine.transition(ApprovalStatus.APPROVED, ApprovalEvent.PREPARE_IN_WHATSAPP)
        val confirmed = stateMachine.transition(ApprovalStatus.OPENED_IN_WHATSAPP, ApprovalEvent.CONFIRM_SENT)

        assertTrue(opened.isAllowed)
        assertEquals(ApprovalStatus.OPENED_IN_WHATSAPP, opened.status)
        assertTrue(confirmed.isAllowed)
        assertEquals(ApprovalStatus.USER_CONFIRMED_SENT, confirmed.status)
    }

    @Test
    fun supportsLegacyPreparedConfirmationAndInvalidatesEveryEditableState() {
        val preparedConfirmation = stateMachine.transition(
            ApprovalStatus.PREPARED_IN_WHATSAPP,
            ApprovalEvent.CONFIRM_SENT,
        )
        assertTrue(preparedConfirmation.isAllowed)
        assertEquals(ApprovalStatus.USER_CONFIRMED_SENT, preparedConfirmation.status)

        listOf(
            ApprovalStatus.PENDING_APPROVAL,
            ApprovalStatus.NEEDS_MANUAL_REVIEW,
            ApprovalStatus.APPROVED,
            ApprovalStatus.REJECTED,
            ApprovalStatus.OPENED_IN_WHATSAPP,
            ApprovalStatus.PREPARED_IN_WHATSAPP,
        ).forEach { status ->
            val invalidated = stateMachine.transition(status, ApprovalEvent.CONTENT_CHANGED)
            assertTrue(invalidated.isAllowed, status.name)
            assertEquals(ApprovalStatus.PENDING_APPROVAL, invalidated.status, status.name)
        }
    }

    @Test
    fun blocksUnapprovedIncompleteAndOriginalMessages() {
        val policy = SendingEligibilityPolicy()
        val base = HandoffRequest(
            approvalStatus = ApprovalStatus.APPROVED,
            isDemonstration = false,
            isValidationValid = true,
            generatedMessage = "Today's updated BUY rate is 95.50.",
            originalMessage = "FTS: 2650\nG/S Rate: 85.50\nBUY",
        )

        assertTrue(policy.evaluate(base).isEligible)
        assertFalse(policy.evaluate(base.copy(approvalStatus = ApprovalStatus.PENDING_APPROVAL)).isEligible)
        assertFalse(policy.evaluate(base.copy(isValidationValid = false)).isEligible)
        assertFalse(policy.evaluate(base.copy(generatedMessage = checkNotNull(base.originalMessage))).isEligible)
        assertFalse(policy.evaluate(base.copy(generatedMessage = "fts 2650 | g/s rate 85.50 | buy")).isEligible)
        assertFalse(policy.evaluate(base.copy(generatedMessage = "")).isEligible)
        assertFalse(policy.evaluate(base.copy(approvalStatus = ApprovalStatus.REJECTED)).isEligible)
        assertFalse(policy.evaluate(base.copy(approvalStatus = ApprovalStatus.OPENED_IN_WHATSAPP)).isEligible)
    }
}