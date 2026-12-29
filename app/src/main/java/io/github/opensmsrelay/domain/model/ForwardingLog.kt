package io.github.opensmsrelay.domain.model

data class ForwardingLog(
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val sender: String,
    val body: String,
    val emailRecipients: List<String> = emptyList(),
    val isBodyPrivate: Boolean = false,
    val matchedRuleId: Long? = null,
    val matchedRuleName: String? = null,
    val isMatched: Boolean = false,
    val emailStatus: ForwardingStatus = ForwardingStatus.NOT_ATTEMPTED,
    val smsStatus: ForwardingStatus = ForwardingStatus.NOT_ATTEMPTED,
    val retryCount: Int = 0,
    val errorMessage: String? = null
)

/** Why an unmatched message was not forwarded, or null if a rule matched. */
val ForwardingLog.notForwardedReason: String?
    get() = when {
        isMatched -> null
        emailStatus == ForwardingStatus.DISABLED -> "Not forwarded: forwarding was off"
        else -> "Not forwarded: no rule matched"
    }

enum class ForwardingOutcome { FORWARDED, IN_PROGRESS, FAILED, NOT_SENT }

/** Overall result of a matched message across email and SMS. */
val ForwardingLog.outcome: ForwardingOutcome
    get() {
        val statuses = listOf(emailStatus, smsStatus)
        return when {
            ForwardingStatus.FAILED in statuses -> ForwardingOutcome.FAILED
            ForwardingStatus.RETRYING in statuses || ForwardingStatus.PENDING in statuses ->
                ForwardingOutcome.IN_PROGRESS
            ForwardingStatus.SUCCESS in statuses -> ForwardingOutcome.FORWARDED
            else -> ForwardingOutcome.NOT_SENT
        }
    }
