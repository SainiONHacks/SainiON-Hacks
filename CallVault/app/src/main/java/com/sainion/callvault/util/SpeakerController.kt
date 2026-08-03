package com.sainion.callvault.util

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log

/**
 * Forces the call audio out of the loudspeaker while recording, so the microphone can pick
 * up BOTH sides of the conversation acoustically — the only software-only way to capture the
 * remote party on a VoIP call (WhatsApp/Signal/etc.) or a locked-down cellular ROM.
 *
 * Remembers the prior routing and restores it on [restore] so the user's phone goes back to
 * normal when the call/recording ends.
 */
class SpeakerController(context: Context) {

    private val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var engaged = false

    // Legacy-path bookkeeping (pre-Android 12).
    private var previousSpeakerOn = false
    private var previousMode = AudioManager.MODE_NORMAL

    /** Route audio to the built-in loudspeaker. Returns true if it engaged speaker. */
    fun enable(): Boolean {
        if (engaged) return true
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val speaker = am.availableCommunicationDevices
                    .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                if (speaker != null && am.setCommunicationDevice(speaker)) {
                    engaged = true
                }
            } else {
                previousMode = am.mode
                previousSpeakerOn = @Suppress("DEPRECATION") am.isSpeakerphoneOn
                // MODE_IN_COMMUNICATION makes speakerphone routing take effect for VoIP calls;
                // cellular calls are already in an in-call mode managed by telephony.
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = true
                engaged = true
            }
            Log.i(TAG, "Speaker engaged=$engaged")
            engaged
        }.getOrElse {
            Log.w(TAG, "Failed to engage speaker: ${it.message}")
            false
        }
    }

    /** Restore whatever routing the user had before we forced speaker on. */
    fun restore() {
        if (!engaged) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = previousSpeakerOn
                am.mode = previousMode
            }
        }.onFailure { Log.w(TAG, "Failed to restore audio routing: ${it.message}") }
        engaged = false
    }

    companion object {
        private const val TAG = "SpeakerController"
    }
}
