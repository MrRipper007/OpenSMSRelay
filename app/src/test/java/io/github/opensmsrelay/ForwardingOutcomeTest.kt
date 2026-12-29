package io.github.opensmsrelay

import io.github.opensmsrelay.domain.model.ForwardingLog
import io.github.opensmsrelay.domain.model.ForwardingOutcome
import io.github.opensmsrelay.domain.model.ForwardingStatus
import io.github.opensmsrelay.domain.model.outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class ForwardingOutcomeTest {

    private fun outcomeOf(email: ForwardingStatus, sms: ForwardingStatus) =
        ForwardingLog(sender = "BANK", body = "", emailStatus = email, smsStatus = sms).outcome

    @Test
    fun `one successful channel counts as forwarded`() {
        assertEquals(
            ForwardingOutcome.FORWARDED,
            outcomeOf(ForwardingStatus.SUCCESS, ForwardingStatus.NOT_ATTEMPTED)
        )
    }

    @Test
    fun `a failure is never hidden by the other channel`() {
        assertEquals(
            ForwardingOutcome.FAILED,
            outcomeOf(ForwardingStatus.FAILED, ForwardingStatus.SUCCESS)
        )
        assertEquals(
            ForwardingOutcome.FAILED,
            outcomeOf(ForwardingStatus.SUCCESS, ForwardingStatus.FAILED)
        )
    }

    @Test
    fun `retrying email is in progress`() {
        assertEquals(
            ForwardingOutcome.IN_PROGRESS,
            outcomeOf(ForwardingStatus.RETRYING, ForwardingStatus.SUCCESS)
        )
    }

    @Test
    fun `matched message with every channel off is not sent`() {
        assertEquals(
            ForwardingOutcome.NOT_SENT,
            outcomeOf(ForwardingStatus.DISABLED, ForwardingStatus.NOT_ATTEMPTED)
        )
    }
}
