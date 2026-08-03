package com.sainion.callvault.util

import android.content.Context

/**
 * Tiny SharedPreferences wrapper for user settings. Kept intentionally minimal; migrate to
 * DataStore if settings grow.
 */
class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("callvault_prefs", Context.MODE_PRIVATE)

    /**
     * When true, the recorder forces speakerphone on during a call so both sides are captured
     * acoustically (the only way to record the remote party of a VoIP/WhatsApp call). Default on
     * because it is the whole point of the feature — the UI makes the trade-off (louder call) clear.
     */
    var autoSpeaker: Boolean
        get() = sp.getBoolean(KEY_AUTO_SPEAKER, true)
        set(value) = sp.edit().putBoolean(KEY_AUTO_SPEAKER, value).apply()

    companion object {
        private const val KEY_AUTO_SPEAKER = "auto_speaker"
    }
}
