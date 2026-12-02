package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UniversalTvDao {

    // --- Playlist Sources ---
    @Query("SELECT * FROM playlist_sources ORDER BY isActive DESC, id DESC")
    fun observeAllSources(): Flow<List<PlaylistSourceEntity>>

    @Query("SELECT * FROM playlist_sources WHERE isActive = 1 LIMIT 1")
    fun observeActiveSource(): Flow<PlaylistSourceEntity?>

    @Query("SELECT * FROM playlist_sources WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveSource(): PlaylistSourceEntity?

    @Query("SELECT * FROM playlist_sources WHERE id = :id LIMIT 1")
    suspend fun getSourceById(id: Long): PlaylistSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: PlaylistSourceEntity): Long

    @Update
    suspend fun updateSource(source: PlaylistSourceEntity)

    @Query("UPDATE playlist_sources SET isActive = CASE WHEN id = :sourceId THEN 1 ELSE 0 END")
    suspend fun setActiveSource(sourceId: Long)

    @Query("DELETE FROM playlist_sources WHERE id = :sourceId")
    suspend fun deleteSource(sourceId: Long)

    // --- Categories ---
    @Query("SELECT * FROM categories WHERE sourceId = :sourceId AND contentType = :contentType ORDER BY sortOrder ASC, name ASC")
    fun observeCategories(sourceId: Long, contentType: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE sourceId = :sourceId ORDER BY contentType ASC, sortOrder ASC, name ASC")
    fun observeAllCategoriesForSource(sourceId: Long): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE sourceId = :sourceId AND contentType = :contentType")
    suspend fun deleteCategoriesByType(sourceId: Long, contentType: String)

    @Query("DELETE FROM categories WHERE sourceId = :sourceId")
    suspend fun deleteAllCategoriesForSource(sourceId: Long)

    // --- Channels / VOD / Series ---
    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND contentType = 'LIVE' ORDER BY CASE WHEN lastWatchedAt > 0 THEN 0 ELSE 1 END, lastWatchedAt DESC, streamNumber ASC, name ASC LIMIT :limit")
    suspend fun getTopLiveChannels(sourceId: Long, limit: Int = 50): List<ChannelEntity>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND contentType = :contentType ORDER BY streamNumber ASC, name ASC LIMIT :limit")
    fun observeTopChannelsByType(sourceId: Long, contentType: String, limit: Int): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND contentType = :contentType ORDER BY streamNumber ASC, name ASC")
    fun observeChannelsByType(sourceId: Long, contentType: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND contentType = :contentType AND categoryId = :categoryId ORDER BY streamNumber ASC, name ASC")
    fun observeChannelsByCategory(sourceId: Long, contentType: String, categoryId: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND isFavorite = 1 ORDER BY contentType ASC, name ASC")
    fun observeFavorites(sourceId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND lastWatchedAt > 0 ORDER BY lastWatchedAt DESC LIMIT 40")
    fun observeWatchHistory(sourceId: Long): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE sourceId = :sourceId AND (name LIKE '%' || :query || '%' OR categoryName LIKE '%' || :query || '%') ORDER BY contentType ASC, name ASC LIMIT 120")
    fun searchChannels(sourceId: Long, query: String): Flow<List<ChannelEntity>>

    @Query("SELECT * FROM channels WHERE id = :id LIMIT 1")
    suspend fun getChannelById(id: String): ChannelEntity?

    @Query("SELECT id FROM channels WHERE sourceId = :sourceId AND isFavorite = 1")
    suspend fun getFavoriteIds(sourceId: Long): List<String>

    @Query("SELECT COUNT(*) FROM channels WHERE sourceId = :sourceId AND contentType = :contentType")
    fun observeChannelCount(sourceId: Long, contentType: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Query("DELETE FROM channels WHERE sourceId = :sourceId AND contentType = :contentType")
    suspend fun deleteChannelsByType(sourceId: Long, contentType: String)

    @Query("DELETE FROM channels WHERE sourceId = :sourceId")
    suspend fun deleteAllChannelsForSource(sourceId: Long)

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: String, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :watchedAt, watchPositionMs = :positionMs WHERE id = :channelId")
    suspend fun updateWatchHistory(channelId: String, watchedAt: Long, positionMs: Long)

    @Transaction
    suspend fun replaceContentForType(
        sourceId: Long,
        contentType: String,
        categories: List<CategoryEntity>,
        channels: List<ChannelEntity>
    ) {
        deleteCategoriesByType(sourceId, contentType)
        deleteChannelsByType(sourceId, contentType)
        if (categories.isNotEmpty()) insertCategories(categories)
        if (channels.isNotEmpty()) {
            channels.chunked(500).forEach { insertChannels(it) }
        }
    }

    // --- EPG Programs ---
    @Query("SELECT * FROM epg_programs WHERE sourceId = :sourceId AND endEpochMs >= :windowStartMs AND startEpochMs <= :windowEndMs ORDER BY startEpochMs ASC")
    fun observeEpgWindow(sourceId: Long, windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE sourceId = :sourceId AND channelEpgId = :epgId AND endEpochMs >= :nowMs ORDER BY startEpochMs ASC LIMIT 12")
    fun observeChannelEpg(sourceId: Long, epgId: String, nowMs: Long): Flow<List<EpgProgramEntity>>

    @Query("SELECT * FROM epg_programs WHERE sourceId = :sourceId AND (title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%') ORDER BY startEpochMs ASC LIMIT 60")
    fun searchEpgPrograms(sourceId: Long, query: String): Flow<List<EpgProgramEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<EpgProgramEntity>)

    @Query("DELETE FROM epg_programs WHERE sourceId = :sourceId")
    suspend fun deleteEpgForSource(sourceId: Long)

    @Query("DELETE FROM epg_programs WHERE sourceId = :sourceId AND channelEpgId = :epgId")
    suspend fun deleteEpgForChannel(sourceId: Long, epgId: String)

    @Transaction
    suspend fun replaceEpgForSource(sourceId: Long, programs: List<EpgProgramEntity>) {
        deleteEpgForSource(sourceId)
        programs.chunked(800).forEach { insertEpgPrograms(it) }
    }

    // --- Reminders ---
    @Query("SELECT * FROM program_reminders WHERE sourceId = :sourceId ORDER BY startEpochMs ASC")
    fun observeReminders(sourceId: Long): Flow<List<ProgramReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ProgramReminderEntity)

    @Query("DELETE FROM program_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Transaction
    suspend fun deleteSourceCompletely(sourceId: Long) {
        deleteEpgForSource(sourceId)
        deleteAllChannelsForSource(sourceId)
        deleteAllCategoriesForSource(sourceId)
        deleteSource(sourceId)
    }
}
