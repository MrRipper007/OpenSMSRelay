package io.github.opensmsrelay.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.opensmsrelay.MainActivity
import io.github.opensmsrelay.R
import io.github.opensmsrelay.domain.model.ForwardingLog
import io.github.opensmsrelay.domain.model.ForwardingOutcome
import io.github.opensmsrelay.domain.model.outcome
import io.github.opensmsrelay.domain.repository.AppSettingsRepository
import io.github.opensmsrelay.domain.repository.LogRepository
import io.github.opensmsrelay.domain.repository.RuleRepository
import io.github.opensmsrelay.receiver.TurnOffForwardingReceiver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps a notification with the current status visible for as long as forwarding is on. */
@Singleton
class ForwardingStatusNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appSettingsRepository: AppSettingsRepository,
    // Lazy so that the encrypted database is not set up on the main thread at app start.
    private val ruleRepository: Lazy<RuleRepository>,
    private val logRepository: Lazy<LogRepository>
) {
    private data class Status(val activeRuleCount: Int, val lastMatch: ForwardingLog?)

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.status_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.status_channel_description)
                setShowBadge(false)
            }
        )
    }

    /** False if the user has blocked the app's notifications or this channel. */
    fun canShow(): Boolean = manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE

    /** Updates the notification whenever the settings, rules or last result change. */
    suspend fun observe() = statusFlow().collect(::show)

    /** Shows or removes the notification once, to match the stored state. */
    suspend fun refresh() = show(statusFlow().first())

    /** Null while forwarding is off. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun statusFlow(): Flow<Status?> = appSettingsRepository.getFlow()
        .map { it.isForwardingActive }
        .distinctUntilChanged()
        .flatMapLatest { isActive ->
            if (!isActive) {
                flowOf(null)
            } else {
                combine(
                    ruleRepository.get().getAllFlow(),
                    logRepository.get().getLatestMatchedFlow()
                ) { rules, lastMatch -> Status(rules.count { it.isEnabled }, lastMatch) }
            }
        }
        .distinctUntilChanged()

    private fun show(status: Status?) {
        if (status == null) {
            manager.cancel(NOTIFICATION_ID)
            return
        }
        // No senders or message text: this is also visible on the lock screen.
        val text = describe(status)
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(context.getString(R.string.status_notification_title))
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setSmallIcon(R.drawable.ic_notification_sms)
                .setContentIntent(openApp(showLogs = false))
                .addAction(0, context.getString(R.string.status_action_logs), openApp(showLogs = true))
                .addAction(
                    NotificationCompat.Action.Builder(
                        0, context.getString(R.string.status_action_turn_off), turnOff()
                    ).setAuthenticationRequired(true).build()
                )
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
        )
    }

    private fun describe(status: Status): String {
        if (status.activeRuleCount == 0) return context.getString(R.string.status_no_rules)
        val rules = context.resources.getQuantityString(
            R.plurals.status_active_rules, status.activeRuleCount, status.activeRuleCount
        )
        val last = status.lastMatch?.let {
            val time = formatTime(it.timestamp)
            when (it.outcome) {
                ForwardingOutcome.FORWARDED -> context.getString(R.string.status_last_forwarded, time)
                ForwardingOutcome.IN_PROGRESS -> context.getString(R.string.status_in_progress, time)
                ForwardingOutcome.FAILED -> context.getString(R.string.status_last_failed, time)
                ForwardingOutcome.NOT_SENT -> context.getString(R.string.status_not_sent, time)
            }
        } ?: context.getString(R.string.status_waiting)
        return "$rules\n$last"
    }

    /** Time only for today, date and time otherwise. */
    private fun formatTime(timestamp: Long): String = DateUtils.formatDateTime(
        context,
        timestamp,
        if (DateUtils.isToday(timestamp)) DateUtils.FORMAT_SHOW_TIME
        else DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH
    )

    private fun openApp(showLogs: Boolean): PendingIntent = PendingIntent.getActivity(
        context,
        if (showLogs) 1 else 0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_SHOW_LOGS, showLogs),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun turnOff(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, TurnOffForwardingReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    companion object {
        const val CHANNEL_ID = "forwarding_status_channel"
        private const val NOTIFICATION_ID = 1002
    }
}
