package io.github.opensmsrelay

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import io.github.opensmsrelay.core.designsystem.OpenSmsRelayTheme
import io.github.opensmsrelay.core.navigation.AppNavGraph
import io.github.opensmsrelay.core.navigation.Routes
import io.github.opensmsrelay.feature.consent.ConsentScreen
import io.github.opensmsrelay.feature.consent.ConsentViewModel

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val consentViewModel: ConsentViewModel by viewModels()
    private var showLogsRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not on recreation, or rotating the screen would reopen the logs.
        if (savedInstanceState == null) handleIntent(intent)
        enableEdgeToEdge()
        setContent {
            OpenSmsRelayTheme {
                val consentAccepted by consentViewModel.consentAccepted.collectAsState()
                when (consentAccepted) {
                    null -> Surface(Modifier.fillMaxSize()) {}
                    false -> ConsentScreen(
                        onAccept = consentViewModel::accept,
                        onExit = ::finish
                    )
                    true -> {
                        val navController = rememberNavController()
                        AppNavGraph(navController = navController)
                        LaunchedEffect(showLogsRequested) {
                            if (showLogsRequested) {
                                navController.navigate(Routes.Logs.route) { launchSingleTop = true }
                                showLogsRequested = false
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_SHOW_LOGS, false)) showLogsRequested = true
    }

    companion object {
        const val EXTRA_SHOW_LOGS = "show_logs"
    }
}
