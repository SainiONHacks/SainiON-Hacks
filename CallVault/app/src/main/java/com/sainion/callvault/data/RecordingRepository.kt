package com.sainion.callvault.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * Single point of access to recording metadata + the underlying audio files.
 * The UI and services talk to this, never to the DAO directly.
 */
class RecordingRepository private constructor(
    private val dao: RecordingDao
) {
    fun observeAll(): Flow<List<Recording>> = dao.observeAll()

    fun search(query: String): Flow<List<Recording>> =
        if (query.isBlank()) dao.observeAll() else dao.search(query.trim())

    suspend fun add(recording: Recording): Long = dao.insert(recording)

    suspend fun update(recording: Recording) = dao.update(recording)

    /** Removes both the DB row and the audio file on disk. */
    suspend fun delete(recording: Recording) {
        runCatching { File(recording.filePath).delete() }
        dao.delete(recording)
    }

    suspend fun toggleStar(recording: Recording) =
        dao.update(recording.copy(isStarred = !recording.isStarred))

    companion object {
        @Volatile private var INSTANCE: RecordingRepository? = null

        fun get(context: Context): RecordingRepository =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: RecordingRepository(
                    AppDatabase.get(context).recordingDao()
                ).also { INSTANCE = it }
            }
    }
}
