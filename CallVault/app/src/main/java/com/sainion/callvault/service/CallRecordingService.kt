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
import com.sainion.callvault.util.Prefs
import com.sainion.callvault.util.SpeakerController
import com.sainion.callvault.util.Storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service that owns the recorder for the lifetime of a call.
 *
 * A persistent, non-dismissable notification is shown the entire time — this is both an
 * Android requirement for microphone foreground services AND an intentional transparency
 * choice: the user (and, on speakerphone, the other party) can always see recording is on.
 */
class CallRecordingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var recorder: AudioRecorder
    private lateinit var repo: RecordingRepository
    private lateinit var speaker: SpeakerController
    private lateinit var prefs: Prefs
    private var speakerEngaged = false

    private var startedAt: Long = 0
    private var contact: String? = null
    private var direction: CallDirection = CallDirection.UNKNOWN

    override fun onCreate() {
        super.onCreate()
        recorder = AudioRecorder(this)
        repo = RecordingRepository.get(this)
        speaker = SpeakerController(this)
        prefs = Prefs(this)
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
        if (recorder.isRecording) return // already rolling

        contact = intent.getStringExtra(EXTRA_CONTACT)
        direction = runCatching {
            CallDirection.valueOf(intent.getStringExtra(EXTRA_DIRECTION) ?: "UNKNOWN")
        }.getOrDefault(CallDirection.UNKNOWN)

        startForeground(NOTIF_ID, buildNotification())

        // Force speaker on first so the mic captures both sides — the only software way to get
        // the remote party of a VoIP/WhatsApp call or a locked-down cellular ROM.
        speakerEngaged = if (prefs.autoSpeaker) speaker.enable() else false

        val target = Storage.newRecordingFile(this, contact)
        val ok = recorder.start(target)
        if (!ok) {
            Log.e(TAG, "Failed to start recording — stopping service")
            speaker.restore()
            speakerEngaged = false
            stopSelfSafely()
            return
        }
        startedAt = System.currentTimeMillis()
        // Reflect what we actually captured:
        //  - speaker forced on  -> both sides via the mic (works even for WhatsApp/VoIP)
        //  - mic-only, no speaker -> honest "your side only" warning
        when {
            speakerEngaged -> updateNotification(R.string.notif_speaker_both)
            recorder.isLocalOnly -> updateNotification(R.string.notif_local_only)
        }
    }

    private fun handleStop() {
        if (!recorder.isRecording) {
            stopSelfSafely()
            return
        }
        recorder.stop()
        speaker.restore()
        speakerEngaged = false
        val file = recorder.outputFile
        val duration = System.currentTimeMillis() - startedAt
        persist(file, duration)
        stopSelfSafely()
    }

    private fun persist(file: File?, durationMs: Long) {
        if (file == null || !file.exists() || file.length() == 0L) {
            Log.w(TAG, "No usable audio file to persist")
            return
        }
        val rec = Recording(
            filePath = file.absolutePath,
            contact = contact,
            direction = direction,
            startedAt = startedAt,
            durationMs = durationMs,
            sizeBytes = file.length()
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

    // --- Notification ---------------------------------------------------------

    private fun buildNotification(textRes: Int = R.string.notif_recording): Notification {
        val pi = android.app.PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            android.app.PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(textRes))
            .setSmallIcon(R.drawable.ic_record)
            .setOngoing(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(textRes: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(textRes))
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
            ).apply { description = getString(R.string.channel_desc) }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        recorder.stop()
        speaker.restore()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "CallRecordingService"
        const val ACTION_START = "com.sainion.callvault.action.START"
        const val ACTION_STOP = "com.sainion.callvault.action.STOP"
        const val EXTRA_CONTACT = "extra_contact"
        const val EXTRA_DIRECTION = "extra_direction"

        private const val CHANNEL_ID = "call_recording"
        private const val NOTIF_ID = 1001
    }
}
