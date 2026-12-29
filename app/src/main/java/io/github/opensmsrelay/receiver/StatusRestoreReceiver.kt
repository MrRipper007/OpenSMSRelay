package io.github.opensmsrelay.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import io.github.opensmsrelay.notification.ForwardingStatusNotifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Restores the forwarding notification, which Android clears on reboot and app update. */
@AndroidEntryPoint
class StatusRestoreReceiver : BroadcastReceiver() {

    @Inject
    lateinit var statusNotifier: ForwardingStatusNotifier

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                statusNotifier.refresh()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
