package com.sainion.callvault.recorder

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

/**
 * Thin wrapper around [MediaRecorder] that tries the audio sources most likely to capture
 * *both sides* of a cellular call, falling back gracefully.
 *
 * IMPORTANT — this is where the OS reality lives:
 *   - VOICE_CALL         : both sides, but blocked on most non-rooted Android 10+ ROMs.
 *   - VOICE_COMMUNICATION : tuned for VoIP; on some devices captures the call, on many
 *                           only captures the local mic.
 *   - MIC                : always works, but on a normal (non-speakerphone) call you only
 *                          get the user's own voice.
 *
 * We attempt them in order and report which one actually started, so the UI can warn the
 * user honestly ("only your side may be captured on this device").
 */
class AudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    var activeSource: Int = -1
        private set
    var outputFile: File? = null
        private set

    /** Sources ordered from "best effort at both sides" to "guaranteed to at least start". */
    private val sourcePreference = intArrayOf(
        MediaRecorder.AudioSource.VOICE_CALL,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        MediaRecorder.AudioSource.MIC
    )

    /**
     * Starts recording into [target]. Returns true if any source started successfully.
     *
     * @param micOnly when true, skips the call-audio sources and captures the microphone
     *   directly. Used by the Companion Recorder (second-phone / "dual recording") mode, where
     *   there is no call on this device — the phone is just listening to the room.
     */
    fun start(target: File, micOnly: Boolean = false): Boolean {
        stop() // ensure clean state
        val sources = if (micOnly) intArrayOf(MediaRecorder.AudioSource.MIC) else sourcePreference
        for (source in sources) {
            if (tryStart(source, target)) {
                activeSource = source
                outputFile = target
                Log.i(TAG, "Recording started with source=${sourceName(source)} -> ${target.name}")
                return true
            }
        }
        Log.e(TAG, "No audio source could start a recording")
        return false
    }

    private fun tryStart(source: Int, target: File): Boolean = runCatching {
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(source)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioEncodingBitRate(128_000)
        mr.setAudioSamplingRate(44_100)
        mr.setOutputFile(target.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        true
    }.getOrElse { e ->
        Log.w(TAG, "Source ${sourceName(source)} failed: ${e.message}")
        runCatching { recorder?.release() }
        recorder = null
        false
    }

    /** Stops and releases. Safe to call multiple times. */
    fun stop() {
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.release() }
        }
        recorder = null
    }

    val isRecording: Boolean get() = recorder != null

    /** True when only the local microphone is being captured (partial recording). */
    val isLocalOnly: Boolean get() = activeSource == MediaRecorder.AudioSource.MIC

    private fun sourceName(source: Int) = when (source) {
        MediaRecorder.AudioSource.VOICE_CALL -> "VOICE_CALL"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        MediaRecorder.AudioSource.MIC -> "MIC"
        else -> "UNKNOWN($source)"
    }

    companion object {
        private const val TAG = "AudioRecorder"
    }
}
