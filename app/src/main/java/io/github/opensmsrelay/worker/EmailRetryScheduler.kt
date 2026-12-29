package io.github.opensmsrelay.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EmailRetryScheduler @Inject constructor(
    @ApplicationContext context: Context
) {
    private val workManager = WorkManager.getInstance(context)

    fun enqueue(logId: Long, replaceExisting: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<EmailRetryWorker>()
            .setInputData(workDataOf(EmailRetryWorker.KEY_LOG_ID to logId))
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .addTag(TAG_EMAIL_RETRY)
            .addTag(workName(logId))
            .build()

        workManager.enqueueUniqueWork(
            workName(logId),
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG_EMAIL_RETRY)
    }

    private fun workName(logId: Long) = "email_retry_$logId"

    companion object {
        private const val TAG_EMAIL_RETRY = "email_retry"
    }
}
