package com.sainion.callvault.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.sainion.callvault.data.CallDirection
import com.sainion.callvault.service.CallRecordingService

/**
 * Listens for cellular call state transitions and drives the recording service.
 *
 * State flow we care about:
 *   OUTGOING dial     -> ACTION_NEW_OUTGOING_CALL style number (captured via CALL_STATE)
 *   RINGING           -> incoming, remember the number
 *   OFFHOOK           -> call connected  -> START recording
 *   IDLE              -> call ended      -> STOP recording
 */
class PhoneStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                lastNumber = number
                lastDirection = CallDirection.INCOMING
                Log.d(TAG, "RINGING from $number")
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                // Off-hook without a prior RINGING means we dialled out.
                if (lastDirection != CallDirection.INCOMING) {
                    lastDirection = CallDirection.OUTGOING
                }
                Log.d(TAG, "OFFHOOK — starting recording (dir=$lastDirection)")
                startService(context, CallRecordingService.ACTION_START)
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                Log.d(TAG, "IDLE — stopping recording")
                startService(context, CallRecordingService.ACTION_STOP)
                lastNumber = null
                lastDirection = CallDirection.UNKNOWN
            }
        }
    }

    private fun startService(context: Context, action: String) {
        val svc = Intent(context, CallRecordingService::class.java).apply {
            this.action = action
            putExtra(CallRecordingService.EXTRA_CONTACT, lastNumber)
            putExtra(CallRecordingService.EXTRA_DIRECTION, lastDirection.name)
        }
        ContextCompat.startForegroundService(context, svc)
    }

    companion object {
        private const val TAG = "PhoneStateReceiver"

        // Broadcast receivers are short-lived; keep the in-flight call context here.
        @Volatile private var lastNumber: String? = null
        @Volatile private var lastDirection: CallDirection = CallDirection.UNKNOWN
    }
}
