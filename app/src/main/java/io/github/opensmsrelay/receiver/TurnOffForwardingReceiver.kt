package io.github.opensmsrelay.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import io.github.opensmsrelay.domain.repository.AppSettingsRepository
import io.github.opensmsrelay.notification.ForwardingStatusNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Handles the "Turn off" button on the forwarding notification. */
@AndroidEntryPoint
class TurnOffForwardingReceiver : BroadcastReceiver() {

    @Inject
    lateinit var appSettingsRepository: AppSettingsRepository

    @Inject
    lateinit var statusNotifier: ForwardingStatusNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val current = appSettingsRepository.get()
                appSettingsRepository.save(current.copy(forwardingEnabled = false))
                statusNotifier.refresh()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
