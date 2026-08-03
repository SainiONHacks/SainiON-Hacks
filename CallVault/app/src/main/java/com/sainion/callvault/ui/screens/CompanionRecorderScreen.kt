package com.sainion.callvault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sainion.callvault.service.CompanionRecorderService
import com.sainion.callvault.service.CompanionState
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * "Dual recording" / second-phone mode. Run this on Phone B while Phone A takes the call on
 * speaker: Phone B's mic captures both sides from the air, working for any app incl. WhatsApp.
 */
@Composable
fun CompanionRecorderScreen() {
    val context = LocalContext.current
    val isRecording by CompanionState.isRecording.collectAsState()
    val startedAt by CompanionState.startedAt.collectAsState()
    var label by remember { mutableStateOf("") }

    // Live elapsed timer while recording.
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isRecording, startedAt) {
        while (isRecording) {
            elapsed = System.currentTimeMillis() - startedAt
            delay(500)
        }
        elapsed = 0L
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Dual recording (second phone)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Put the OTHER phone's call on speaker, keep both phones close, then start " +
                        "recording here. This phone captures both sides from the air — works for " +
                        "cellular and WhatsApp/VoIP calls alike.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        OutlinedTextField(
            value = label,
            onValueChange = { label = it },
            label = { Text("Label (name / number, optional)") },
            singleLine = true,
            enabled = !isRecording,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            formatElapsed(elapsed),
            style = MaterialTheme.typography.displaySmall
        )

        RecordButton(
            isRecording = isRecording,
            onClick = {
                if (isRecording) CompanionRecorderService.stop(context)
                else CompanionRecorderService.start(context, label)
            }
        )

        Text(
            if (isRecording) "Recording… tap to stop" else "Tap to start recording",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun RecordButton(isRecording: Boolean, onClick: () -> Unit) {
    val bg = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        color = bg,
        shape = CircleShape,
        modifier = Modifier
            .size(120.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isRecording) "Stop" else "Record",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%02d:%02d".format(m, s)
}
