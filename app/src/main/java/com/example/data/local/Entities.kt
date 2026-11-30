package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object ContentType {
    const val LIVE = "LIVE"
    const val MOVIE = "MOVIE"
    const val SERIES = "SERIES"
}

object SourceType {
    const val XTREAM = "XTREAM"
    const val M3U_URL = "M3U_URL"
    const val M3U_FILE = "M3U_FILE"
    const val M3U_TEXT = "M3U_TEXT"
}

@Entity(tableName = "playlist_sources")
data class PlaylistSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val m3uUrl: String = "",
    val epgUrl: String = "",
    val accountStatus: String = "Active",
    val expirationEpochSec: Long? = null,
    val maxConnections: String = "",
    val activeConnections: String = "",
    val lastSyncedLiveAt: Long = 0L,
    val lastSyncedMoviesAt: Long = 0L,
    val lastSyncedSeriesAt: Long = 0L,
    val lastSyncedEpgAt: Long = 0L,
    val isActive: Boolean = false
)

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["sourceId", "contentType"]),
        Index(value = ["sourceId", "categoryId", "contentType"])
    ]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val sourceId: Long,
    val categoryId: String,
    val name: String,
    val contentType: String,
    val isAdultHint: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["sourceId", "contentType"]),
        Index(value = ["sourceId", "contentType", "categoryId"]),
        Index(value = ["sourceId", "isFavorite"]),
        Index(value = ["sourceId", "epgChannelId"])
    ]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val sourceId: Long,
    val streamId: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val contentType: String = ContentType.LIVE,
    val epgChannelId: String = "",
    val containerExtension: String = "",
    val rating: String = "",
    val plot: String = "",
    val year: String = "",
    val streamNumber: Int = 0,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0L,
    val watchPositionMs: Long = 0L
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["sourceId", "channelEpgId", "startEpochMs"]),
        Index(value = ["sourceId", "startEpochMs", "endEpochMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceId: Long,
    val channelEpgId: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startEpochMs: Long,
    val endEpochMs: Long
)

@Entity(tableName = "program_reminders")
data class ProgramReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceId: Long,
    val channelId: String,
    val channelName: String,
    val programTitle: String,
    val startEpochMs: Long,
    val endEpochMs: Long
)
