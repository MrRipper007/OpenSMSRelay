package io.github.opensmsrelay.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.opensmsrelay.core.common.Constants
// Aliased: inside a worker, plain "Result" resolves to ListenableWorker.Result.
import io.github.opensmsrelay.core.common.Result as ForwardResult
import io.github.opensmsrelay.domain.model.ForwardingStatus
import io.github.opensmsrelay.domain.model.Rule
import io.github.opensmsrelay.domain.model.SenderMatchType
import io.github.opensmsrelay.domain.model.SmsMessage
import io.github.opensmsrelay.domain.repository.EmailSettingsRepository
import io.github.opensmsrelay.domain.repository.LogRepository
import io.github.opensmsrelay.forwarding.EmailForwarder

@HiltWorker
class EmailRetryWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val logRepository: LogRepository,
    private val emailForwarder: EmailForwarder,
    private val emailSettingsRepository: EmailSettingsRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        val logId = inputData.getLong(KEY_LOG_ID, -1L)
        if (logId == -1L) return failure()

        val log = logRepository.getById(logId) ?: return androidx.work.ListenableWorker.Result.success()
        val validationError = when {
            log.body == Constants.PRIVATE_BODY_PLACEHOLDER ->
                "Original message is unavailable for retry"
            log.emailRecipients.isEmpty() ->
                "Original email recipients are unavailable for retry"
            else -> null
        }
        if (validationError != null) return failure(log, validationError)

        val emailSettings = emailSettingsRepository.get()
        if (!emailSettings.isEnabled) return failure(log, "Email forwarding is disabled")

        logRepository.update(
            log.copy(emailStatus = ForwardingStatus.RETRYING, errorMessage = null)
        )

        val rule = Rule(
            id = log.matchedRuleId ?: 0L,
            name = log.matchedRuleName ?: "Deleted Rule",
            matchType = SenderMatchType.EXACT,
            senderValue = log.sender,
            emailDestinations = log.emailRecipients
        )
        val message = SmsMessage(
            sender = log.sender,
            body = log.body,
            receivedAt = log.timestamp
        )
        val retryCount = log.retryCount + 1
        val attemptInChain = runAttemptCount + 1

        return when (
            val result = emailForwarder.send(
                message,
                rule,
                emailSettings.copy(recipients = log.emailRecipients),
                log.body
            )
        ) {
            is ForwardResult.Success -> {
                logRepository.update(
                    log.copy(
                        emailStatus = ForwardingStatus.SUCCESS,
                        retryCount = retryCount,
                        errorMessage = null
                    )
                )
                androidx.work.ListenableWorker.Result.success()
            }
            is ForwardResult.Error -> {
                val isFinalAttempt = attemptInChain >= Constants.MAX_EMAIL_RETRY_ATTEMPTS
                logRepository.update(
                    log.copy(
                        emailStatus = if (isFinalAttempt) {
                            ForwardingStatus.FAILED
                        } else {
                            ForwardingStatus.RETRYING
                        },
                        retryCount = retryCount,
                        errorMessage = result.message
                    )
                )
                if (isFinalAttempt) {
                    androidx.work.ListenableWorker.Result.failure()
                } else {
                    androidx.work.ListenableWorker.Result.retry()
                }
            }
            ForwardResult.Loading -> androidx.work.ListenableWorker.Result.retry()
        }
    }

    private suspend fun failure(
        log: io.github.opensmsrelay.domain.model.ForwardingLog? = null,
        message: String? = null
    ): androidx.work.ListenableWorker.Result {
        if (log != null && message != null) {
            logRepository.update(
                log.copy(emailStatus = ForwardingStatus.FAILED, errorMessage = message)
            )
        }
        return androidx.work.ListenableWorker.Result.failure()
    }

    companion object {
        const val KEY_LOG_ID = "log_id"
    }
}
