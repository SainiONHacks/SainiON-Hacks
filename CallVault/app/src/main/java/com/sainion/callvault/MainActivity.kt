package com.sainion.callvault

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sainion.callvault.ui.RecordingsViewModel
import com.sainion.callvault.ui.screens.HomeScreen
import com.sainion.callvault.ui.theme.CallVaultTheme

class MainActivity : ComponentActivity() {

    private val vm: RecordingsViewModel by viewModels()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { /* re-render */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CallVaultTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var acknowledged by remember { mutableStateOf(false) }
                    if (!acknowledged) {
                        ConsentNotice(
                            onAccept = {
                                requestPermissions()
                                acknowledged = true
                            }
                        )
                    } else {
                        HomeScreen(vm)
                    }
                }
            }
        }
    }

    private fun requestPermissions() {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_CALL_LOG)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }
}

@androidx.compose.runtime.Composable
private fun ConsentNotice(onAccept: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Before you start", style = MaterialTheme.typography.headlineSmall)
        Text(
            "CallVault records your own cellular calls so you can keep a personal archive. " +
                "Please read this — it is not the usual fine print:",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "• Consent & the law: Recording laws vary by country and state. Many places require " +
                "that all parties are told a call is being recorded. You are responsible for " +
                "complying with the law where you and the other person are located.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "• What this app CAN do: Record standard cellular calls (both sides where your device " +
                "permits). With Auto-speakerphone ON, it can also capture BOTH sides of WhatsApp, " +
                "Signal and other app calls — by turning on the loudspeaker so the microphone hears " +
                "the other person. The call will play out loud while recording.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "• What it CANNOT do: Silently tap the encrypted audio stream of an app call. There is " +
                "no way for any app to read WhatsApp/Signal call audio directly — the speaker method " +
                "above is the only software approach, and it needs the loudspeaker on. If speaker " +
                "can't be enabled and your device blocks direct call capture, only YOUR side is " +
                "recorded — you'll see a warning in the notification when that happens.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "• Dual recording: Open the “Dual Rec” tab and tap record — the app turns the " +
                "loudspeaker on so this phone captures BOTH sides of the call in one recording. " +
                "This is how you record a WhatsApp or other app call on this phone: tap record, " +
                "then place/answer the call.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "• Privacy: Recordings stay on this device in private app storage and are deleted if " +
                "you uninstall the app. Nothing is uploaded.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = onAccept) { Text("I understand — continue") }
    }
}
