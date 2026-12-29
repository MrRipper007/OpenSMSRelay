package io.github.opensmsrelay.feature.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsentScreen(
    onAccept: () -> Unit,
    onExit: () -> Unit
) {
    var confirmed by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Before you start") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Open SMS Relay sends copies of SMS messages from this phone to the email " +
                    "addresses and phone numbers set in its rules.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "Forwarded messages can include private conversations, banking alerts and " +
                    "login codes. Only forward to destinations you control.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "Do not use this app to read someone else's messages without their knowledge " +
                    "and permission. Doing so may be illegal.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "A notification is shown while forwarding is on, so anyone using this phone " +
                    "can see it.",
                style = MaterialTheme.typography.bodyLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = confirmed,
                        role = Role.Checkbox,
                        onValueChange = { confirmed = it }
                    )
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = confirmed, onCheckedChange = null)
                Spacer(Modifier.width(12.dp))
                Text(
                    "This is my phone, or its owner knows about this app and has given me " +
                        "permission to forward its messages.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Button(
                onClick = onAccept,
                enabled = confirmed,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Agree and continue")
            }
            OutlinedButton(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                Text("Close app")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
