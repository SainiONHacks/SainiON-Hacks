package com.sainion.callvault.util

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Recordings are written to app-private external storage
 * (getExternalFilesDir) so they are removed on uninstall and are not exposed to other
 * apps — a deliberate privacy default.
 */
object Storage {

    private const val DIR = "recordings"

    fun recordingsDir(context: Context): File =
        File(context.getExternalFilesDir(null), DIR).apply { mkdirs() }

    fun newRecordingFile(context: Context, contact: String?): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeContact = contact?.replace(Regex("[^A-Za-z0-9]"), "")?.take(20).orEmpty()
        val name = buildString {
            append("call_")
            append(stamp)
            if (safeContact.isNotEmpty()) append("_").append(safeContact)
            append(".m4a")
        }
        return File(recordingsDir(context), name)
    }
}
