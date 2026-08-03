package com.sainion.callvault.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallMade
import androidx.compose.material.icons.filled.CallReceived
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sainion.callvault.data.CallDirection
import com.sainion.callvault.data.Recording
import com.sainion.callvault.ui.RecordingsViewModel
import com.sainion.callvault.ui.rememberPlayerController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsScreen(vm: RecordingsViewModel, modifier: Modifier = Modifier) {
    val recordings by vm.recordings.collectAsState()
    val query by vm.query.collectAsState()
    val autoSpeaker by vm.autoSpeaker.collectAsState()
    val player = rememberPlayerController()
    // Simple recomposition trigger for the player state.
    var playbackTick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }

    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("CallVault") }) }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            AutoSpeakerRow(
                enabled = autoSpeaker,
                onToggle = vm::setAutoSpeaker
            )

            OutlinedTextField(
                value = query,
                onValueChange = vm::onQueryChange,
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Search contact, tag or transcript") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )

            if (recordings.isEmpty()) {
                EmptyState()
            } else {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(recordings, key = { it.id }) { rec ->
                        // Reading playbackTick here ties this row's recomposition to play/stop events.
                        val isPlaying = playbackTick.let { player.nowPlayingPath == rec.filePath }
                        RecordingRow(
                            rec = rec,
                            isPlaying = isPlaying,
                            onPlayToggle = { player.toggle(rec.filePath) { playbackTick++ } },
                            onStar = { vm.toggleStar(rec) },
                            onDelete = { vm.delete(rec) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSpeakerRow(enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("Auto-speakerphone", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Turns speaker on while recording so both sides are captured — " +
                        "works for WhatsApp & other app calls too.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("No recordings yet", style = MaterialTheme.typography.titleMedium)
        Text(
            "Recordings from your cellular calls will appear here. " +
                "See the in-app notice about what this device can capture.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun RecordingRow(
    rec: Recording,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onStar: () -> Unit,
    onDelete: () -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPlayToggle) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Play")
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        when (rec.direction) {
                            CallDirection.INCOMING -> Icons.Default.CallReceived
                            else -> Icons.Default.CallMade
                        },
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        rec.contact ?: "Unknown number",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "${formatDate(rec.startedAt)} · ${formatDuration(rec.durationMs)}",
                    style = MaterialTheme.typography.bodySmall
                )
                if (rec.tags.isNotBlank()) {
                    Text(rec.tags, style = MaterialTheme.typography.labelSmall)
                }
            }
            IconButton(onClick = onStar) {
                Icon(
                    if (rec.isStarred) Icons.Default.Star else Icons.Default.StarBorder,
                    "Star"
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, "Delete")
            }
        }
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(millis))

private fun formatDuration(ms: Long): String {
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return "%d:%02d".format(m, s)
}
