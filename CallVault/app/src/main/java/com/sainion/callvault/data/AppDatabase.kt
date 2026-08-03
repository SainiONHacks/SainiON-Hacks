package com.sainion.callvault.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Database(entities = [Recording::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "callvault.db"
                ).build().also { INSTANCE = it }
            }
    }
}

class Converters {
    @TypeConverter
    fun directionToString(d: CallDirection): String = d.name

    @TypeConverter
    fun stringToDirection(s: String): CallDirection =
        runCatching { CallDirection.valueOf(s) }.getOrDefault(CallDirection.UNKNOWN)
}
