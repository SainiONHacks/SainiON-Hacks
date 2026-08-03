package com.sainion.callvault.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Metadata for a single recorded call. The audio itself lives on disk at [filePath];
 * this row is the searchable/taggable index entry.
 */
@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    /** Absolute path to the audio file in app-private storage. */
    val filePath: String,

    /** Phone number or contact name associated with the call, if known. */
    val contact: String? = null,

    /** INCOMING or OUTGOING. */
    val direction: CallDirection = CallDirection.UNKNOWN,

    /** Epoch millis when the recording started. */
    val startedAt: Long,

    /** Duration in milliseconds. */
    val durationMs: Long = 0,

    /** Size on disk in bytes. */
    val sizeBytes: Long = 0,

    /** Comma-separated user tags for quick filtering. */
    val tags: String = "",

    /** Transcript text (Phase 2 — populated by the transcription worker). */
    val transcript: String? = null,

    /** Whether the user has marked this recording as important / locked from auto-cleanup. */
    val isStarred: Boolean = false
)

enum class CallDirection { INCOMING, OUTGOING, UNKNOWN }
