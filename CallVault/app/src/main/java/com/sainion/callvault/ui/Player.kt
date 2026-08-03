package com.sainion.callvault.ui

import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Minimal single-file player used by the list rows. Keeps one MediaPlayer alive across
 * recompositions and releases it when the composable leaves the tree.
 */
class PlayerController {
    private var player: MediaPlayer? = null
    var nowPlayingPath: String? = null
        private set

    fun toggle(path: String, onStateChange: () -> Unit) {
        if (nowPlayingPath == path && player?.isPlaying == true) {
            stop(); onStateChange(); return
        }
        stop()
        player = MediaPlayer().apply {
            setDataSource(path)
            setOnCompletionListener { stop(); onStateChange() }
            prepare()
            start()
        }
        nowPlayingPath = path
        onStateChange()
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        nowPlayingPath = null
    }
}

@Composable
fun rememberPlayerController(): PlayerController {
    val controller = remember { PlayerController() }
    DisposableEffect(Unit) { onDispose { controller.stop() } }
    return controller
}
