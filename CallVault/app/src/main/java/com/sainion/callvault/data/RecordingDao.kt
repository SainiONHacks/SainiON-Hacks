package com.sainion.callvault.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingDao {

    @Query("SELECT * FROM recordings ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<Recording>>

    /**
     * Full-text-ish search across contact, tags and transcript. Simple LIKE for now;
     * swap for an FTS4 table if transcripts get large (Phase 2).
     */
    @Query(
        """
        SELECT * FROM recordings
        WHERE contact LIKE '%' || :query || '%'
           OR tags LIKE '%' || :query || '%'
           OR transcript LIKE '%' || :query || '%'
        ORDER BY startedAt DESC
        """
    )
    fun search(query: String): Flow<List<Recording>>

    @Query("SELECT * FROM recordings WHERE id = :id")
    suspend fun getById(id: Long): Recording?

    @Insert
    suspend fun insert(recording: Recording): Long

    @Update
    suspend fun update(recording: Recording)

    @Delete
    suspend fun delete(recording: Recording)
}
