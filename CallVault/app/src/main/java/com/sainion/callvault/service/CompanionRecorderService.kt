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
import com.sainion.callvault.util.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service for the Companion Recorder ("dual recording") mode.
 *
 * This is the SECOND phone in the two-phone setup: it simply records the room with its
 * microphone while the FIRST phone runs the call on speaker. Because it only listens to the
 * air, it captures both sides of ANY call — cellular or WhatsApp/VoIP — with zero OS
 * restrictions. Recording is user-driven (tap to start/stop), not tied to call state.
 */
class CompanionRecorderService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var recorder: AudioRecorder
    private lateinit var repo: RecordingRepository

    private var startedAt: Long = 0
    private var label: String? = null

    override fun onCreate() {
        super.onCreate()
        recorder = AudioRecorder(this)
        repo = RecordingRepository.get(this)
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

        val target = Storage.newRecordingFile(this, label ?: "companion")
        val ok = recorder.start(target, micOnly = true)
        if (!ok) {
            Log.e(TAG, "Companion recording failed to start")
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
        val file = recorder.outputFile
        val duration = System.currentTimeMillis() - startedAt
        persist(file, duration)
        CompanionState.onStopped()
        stopSelfSafely()
    }

    private fun persist(file: File?, durationMs: Long) {
        if (file == null || !file.exists() || file.length() == 0L) {
            Log.w(TAG, "No usable companion audio to persist")
            return
        }
        val rec = Recording(
            filePath = file.absolutePath,
            contact = label,
            direction = CallDirection.UNKNOWN,
            startedAt = startedAt,
            durationMs = durationMs,
            sizeBytes = file.length(),
            tags = "companion"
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
