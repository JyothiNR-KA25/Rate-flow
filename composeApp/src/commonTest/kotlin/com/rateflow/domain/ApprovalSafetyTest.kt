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
            stateMachine.transition(ApprovalStatus.PENDING_APPROVAL, ApprovalEvent.APPROVE, false).status,
        )
        assertEquals(
            ApprovalStatus.REJECTED,
            stateMachine.transition(ApprovalStatus.PENDING_APPROVAL, ApprovalEvent.REJECT, false).status,
        )
        assertEquals(
            ApprovalStatus.PENDING_APPROVAL,
            stateMachine.transition(ApprovalStatus.APPROVED, ApprovalEvent.CONTENT_CHANGED, false).status,
        )
    }

    @Test
    fun rejectsInvalidStateTransitions() {
        val result = stateMachine.transition(ApprovalStatus.REJECTED, ApprovalEvent.PREPARE_IN_WHATSAPP, false)

        assertFalse(result.isAllowed)
        assertEquals(ApprovalStatus.REJECTED, result.status)
    }

    @Test
    fun blocksDemoUnapprovedIncompleteAndOriginalMessages() {
        val policy = SendingEligibilityPolicy()
        val base = HandoffRequest(
            approvalStatus = ApprovalStatus.APPROVED,
            isDemonstration = false,
            isValidationValid = true,
            generatedMessage = "Today's updated BUY rate is 95.50.",
            originalMessage = "FTS: 2650\nG/S Rate: 85.50\nBUY",
        )

        assertTrue(policy.evaluate(base).isEligible)
        assertFalse(policy.evaluate(base.copy(isDemonstration = true)).isEligible)
        assertFalse(policy.evaluate(base.copy(approvalStatus = ApprovalStatus.PENDING_APPROVAL)).isEligible)
        assertFalse(policy.evaluate(base.copy(isValidationValid = false)).isEligible)
        assertFalse(policy.evaluate(base.copy(generatedMessage = checkNotNull(base.originalMessage))).isEligible)
    }
}