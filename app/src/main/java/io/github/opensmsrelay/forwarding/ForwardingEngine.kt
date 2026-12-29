package io.github.opensmsrelay.forwarding

import io.github.opensmsrelay.core.common.Result
import io.github.opensmsrelay.core.security.OtpMasker
import io.github.opensmsrelay.domain.model.ForwardingLog
import io.github.opensmsrelay.domain.model.ForwardingStatus
import io.github.opensmsrelay.domain.model.Rule
import io.github.opensmsrelay.domain.model.SmsMessage
import io.github.opensmsrelay.domain.repository.AppSettingsRepository
import io.github.opensmsrelay.domain.repository.EmailSettingsRepository
import io.github.opensmsrelay.domain.repository.LogRepository
import io.github.opensmsrelay.domain.repository.SmsSettingsRepository
import io.github.opensmsrelay.domain.usecase.MatchRulesUseCase
import io.github.opensmsrelay.worker.EmailRetryScheduler
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ForwardingEngine @Inject constructor(
    private val matchRulesUseCase: MatchRulesUseCase,
    private val logRepository: LogRepository,
    private val emailForwarder: EmailForwarder,
    private val smsForwarder: SmsForwarder,
    private val emailSettingsRepository: EmailSettingsRepository,
    private val smsSettingsRepository: SmsSettingsRepository,
    private val appSettingsRepository: AppSettingsRepository,
    private val emailRetryScheduler: EmailRetryScheduler
) {
    suspend fun process(smsMessage: SmsMessage) {
        val appSettings = appSettingsRepository.get()
        val storedBody = OtpMasker.maskIfEnabled(smsMessage.body, appSettings.otpMasking)

        if (!appSettings.isForwardingActive) {
            logRepository.insert(
                ForwardingLog(
                    sender = smsMessage.sender,
                    body = storedBody,
                    isBodyPrivate = appSettings.privacyMode,
                    timestamp = smsMessage.receivedAt,
                    isMatched = false,
                    emailStatus = ForwardingStatus.DISABLED,
                    smsStatus = ForwardingStatus.DISABLED
                )
            )
            return
        }

        val matchedRules = matchRulesUseCase(smsMessage)

        if (matchedRules.isEmpty()) {
            logRepository.insert(
                ForwardingLog(
                    sender = smsMessage.sender,
                    body = storedBody,
                    isBodyPrivate = appSettings.privacyMode,
                    timestamp = smsMessage.receivedAt,
                    isMatched = false,
                    emailStatus = ForwardingStatus.NOT_ATTEMPTED,
                    smsStatus = ForwardingStatus.NOT_ATTEMPTED
                )
            )
            return
        }

        for (rule in matchedRules) {
            processRule(
                smsMessage = smsMessage,
                rule = rule,
                forwardedBody = storedBody,
                isBodyPrivate = appSettings.privacyMode
            )
        }
    }

    private suspend fun processRule(
        smsMessage: SmsMessage,
        rule: Rule,
        forwardedBody: String,
        isBodyPrivate: Boolean
    ) {
        val emailSettings = emailSettingsRepository.get()
        val smsSettings = smsSettingsRepository.get()
        val emailRecipients = rule.emailDestinations
        val effectiveSmsDestinations = rule.smsDestinations.ifEmpty { smsSettings.destinations }

        var emailStatus = ForwardingStatus.NOT_ATTEMPTED
        var smsStatus = ForwardingStatus.NOT_ATTEMPTED
        var errorMessage: String? = null

        if (rule.forwardEmail) {
            if (!emailSettings.isEnabled || emailRecipients.isEmpty()) {
                emailStatus = ForwardingStatus.DISABLED
            } else {
                emailStatus = ForwardingStatus.PENDING
                when (
                    val result = emailForwarder.send(
                        smsMessage,
                        rule,
                        emailSettings.copy(recipients = emailRecipients),
                        forwardedBody
                    )
                ) {
                    is Result.Success -> emailStatus = ForwardingStatus.SUCCESS
                    is Result.Error -> {
                        emailStatus = ForwardingStatus.FAILED
                        errorMessage = result.message
                    }
                    else -> Unit
                }
            }
        }

        if (rule.forwardSms) {
            if (!smsSettings.isEnabled || effectiveSmsDestinations.isEmpty()) {
                smsStatus = ForwardingStatus.DISABLED
            } else {
                smsStatus = ForwardingStatus.PENDING
                when (val result = smsForwarder.send(smsMessage, effectiveSmsDestinations, forwardedBody)) {
                    is Result.Success -> smsStatus = ForwardingStatus.SUCCESS
                    is Result.Error -> {
                        smsStatus = ForwardingStatus.FAILED
                        if (errorMessage == null) errorMessage = result.message
                    }
                    else -> Unit
                }
            }
        }

        val logId = logRepository.insert(
            ForwardingLog(
                sender = smsMessage.sender,
                body = forwardedBody,
                emailRecipients = emailRecipients,
                isBodyPrivate = isBodyPrivate,
                timestamp = smsMessage.receivedAt,
                matchedRuleId = rule.id,
                matchedRuleName = rule.name,
                isMatched = true,
                emailStatus = emailStatus,
                smsStatus = smsStatus,
                errorMessage = errorMessage
            )
        )

        if (emailStatus == ForwardingStatus.FAILED) {
            emailRetryScheduler.enqueue(logId)
        }
    }
}
