package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PlaylistSourceEntity::class,
        CategoryEntity::class,
        ChannelEntity::class,
        EpgProgramEntity::class,
        ProgramReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class UniversalTvDatabase : RoomDatabase() {
    abstract fun universalTvDao(): UniversalTvDao

    companion object {
        @Volatile
        private var INSTANCE: UniversalTvDatabase? = null

        fun getInstance(context: Context): UniversalTvDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UniversalTvDatabase::class.java,
                    "universal_tv_iptv.db"
                )
                    .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
