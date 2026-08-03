package com.sainion.callvault.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.sainion.callvault.MainActivity
import com.sainion.callvault.R
import com.sainion.callvault.data.CallDirection
import com.sainion.callvault.data.Recording
import com.sainion.callvault.data.RecordingRepository
import com.sainion.callvault.recorder.AudioRecorder
import com.sainion.callvault.util.SpeakerController
import com.sainion.callvault.util.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service for single-phone **Dual Recording**.
 *
 * "Dual" = both sides of the conversation on ONE phone. The service forces the loudspeaker on
 * and records the microphone, so the mic picks up both your voice AND the other party's voice
 * coming out of the speaker — merged into one recording. This is the only software way on a
 * single device to capture the remote party of a VoIP/WhatsApp call (whose audio stream the OS
 * never exposes to any app).
 *
 * Recording is user-driven (tap to start/stop) because the app cannot auto-detect VoIP calls:
 * open this, tap record, then make/answer your WhatsApp (or any) call on speaker.
 */
class CompanionRecorderService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var recorder: AudioRecorder
    private lateinit var repo: RecordingRepository
    private lateinit var speaker: SpeakerController

    private var startedAt: Long = 0
    private var label: String? = null

    override fun onCreate() {
        super.onCreate()
        recorder = AudioRecorder(this)
        repo = RecordingRepository.get(this)
        speaker = SpeakerController(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_STOP -> handleStop()
            else -> Log.w(TAG, "Unknown action: ${intent?.action}")
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (recorder.isRecording) return
        label = intent.getStringExtra(EXTRA_LABEL)?.ifBlank { null }

        startForeground(NOTIF_ID, buildNotification())

        // Force speaker on so the single mic captures BOTH sides of the call.
        speaker.enable()

        val target = Storage.newRecordingFile(this, label ?: "dual")
        val ok = recorder.start(target, micOnly = true)
        if (!ok) {
            Log.e(TAG, "Dual recording failed to start")
            speaker.restore()
            stopSelfSafely()
            return
        }
        startedAt = System.currentTimeMillis()
        CompanionState.onStarted(startedAt)
    }

    private fun handleStop() {
        if (!recorder.isRecording) {
            stopSelfSafely()
            return
        }
        recorder.stop()
        speaker.restore()
        val file = recorder.outputFile
        val duration = System.currentTimeMillis() - startedAt
        persist(file, duration)
        CompanionState.onStopped()
        stopSelfSafely()
    }

    private fun persist(file: File?, durationMs: Long) {
        if (file == null || !file.exists() || file.length() == 0L) {
            Log.w(TAG, "No usable dual-recording audio to persist")
            return
        }
        val rec = Recording(
            filePath = file.absolutePath,
            contact = label,
            direction = CallDirection.UNKNOWN,
            startedAt = startedAt,
            durationMs = durationMs,
            sizeBytes = file.length(),
            tags = "dual"
        )
        scope.launch { repo.add(rec) }
    }

    private fun stopSelfSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION") stopForeground(true)
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val pi = android.app.PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notif_companion))
            .setSmallIcon(R.drawable.ic_record)
            .setOngoing(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startForeground(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(id, notification)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        if (recorder.isRecording) {
            recorder.stop()
            speaker.restore()
            CompanionState.onStopped()
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "CompanionRecorder"
        const val ACTION_START = "com.sainion.callvault.action.COMPANION_START"
        const val ACTION_STOP = "com.sainion.callvault.action.COMPANION_STOP"
        const val EXTRA_LABEL = "extra_label"

        private const val CHANNEL_ID = "call_recording"
        private const val NOTIF_ID = 1002

        fun start(context: Context, label: String?) {
            val i = Intent(context, CompanionRecorderService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LABEL, label)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            val i = Intent(context, CompanionRecorderService::class.java).apply {
                action = ACTION_STOP
            }
            androidx.core.content.ContextCompat.startForegroundService(context, i)
        }
    }
}
