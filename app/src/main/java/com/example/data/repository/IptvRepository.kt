package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ProgramReminderEntity
import com.example.data.local.SourceType
import com.example.data.local.UniversalTvDao
import com.example.data.local.UserSettings
import com.example.data.remote.M3uParser
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.XmltvParser
import com.example.data.remote.XtreamEpisodeDto
import com.example.data.remote.XtreamSeriesDetailInfo
import com.example.data.remote.XtreamVodDetailInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.ByteArrayInputStream

data class SeriesDetailResult(
    val info: XtreamSeriesDetailInfo?,
    val seasons: Map<String, List<XtreamEpisodeDto>>
)

class IptvRepository(
    private val context: Context,
    private val dao: UniversalTvDao,
    val preferences: PreferencesManager
) {
    val sourcesFlow: Flow<List<PlaylistSourceEntity>> = dao.observeAllSources()
    val activeSourceFlow: Flow<PlaylistSourceEntity?> = dao.observeActiveSource()
    val settingsFlow: Flow<UserSettings> = preferences.settingsFlow

    fun observeCategories(sourceId: Long, contentType: String): Flow<List<CategoryEntity>> =
        dao.observeCategories(sourceId, contentType)

    fun observeAllCategories(sourceId: Long): Flow<List<CategoryEntity>> =
        dao.observeAllCategoriesForSource(sourceId)

    fun observeChannels(sourceId: Long, contentType: String, categoryId: String?): Flow<List<ChannelEntity>> =
        if (categoryId.isNullOrBlank()) {
            dao.observeChannelsByType(sourceId, contentType)
        } else {
            dao.observeChannelsByCategory(sourceId, contentType, categoryId)
        }

    fun observeChannelCount(sourceId: Long, contentType: String): Flow<Int> =
        dao.observeChannelCount(sourceId, contentType)

    fun observeFavorites(sourceId: Long): Flow<List<ChannelEntity>> =
        dao.observeFavorites(sourceId)

    fun observeHistory(sourceId: Long): Flow<List<ChannelEntity>> =
        dao.observeWatchHistory(sourceId)

    fun searchChannels(sourceId: Long, query: String): Flow<List<ChannelEntity>> =
        dao.searchChannels(sourceId, query)

    fun searchEpg(sourceId: Long, query: String): Flow<List<EpgProgramEntity>> =
        dao.searchEpgPrograms(sourceId, query)

    fun observeEpgWindow(sourceId: Long, windowStartMs: Long, windowEndMs: Long): Flow<List<EpgProgramEntity>> =
        dao.observeEpgWindow(sourceId, windowStartMs, windowEndMs)

    fun observeChannelEpg(sourceId: Long, epgId: String): Flow<List<EpgProgramEntity>> =
        dao.observeChannelEpg(sourceId, epgId, System.currentTimeMillis())

    fun observeReminders(sourceId: Long): Flow<List<ProgramReminderEntity>> =
        dao.observeReminders(sourceId)

    suspend fun toggleFavorite(channel: ChannelEntity) {
        dao.setFavorite(channel.id, !channel.isFavorite)
    }

    suspend fun recordWatchHistory(channelId: String, positionMs: Long = 0L) {
        dao.updateWatchHistory(channelId, System.currentTimeMillis(), positionMs)
    }

    suspend fun addReminder(
        sourceId: Long,
        channel: ChannelEntity,
        program: EpgProgramEntity
    ) {
        dao.insertReminder(
            ProgramReminderEntity(
                sourceId = sourceId,
                channelId = channel.id,
                channelName = channel.name,
                programTitle = program.title,
                startEpochMs = program.startEpochMs,
                endEpochMs = program.endEpochMs
            )
        )
    }

    suspend fun deleteReminder(reminderId: Long) {
        dao.deleteReminder(reminderId)
    }

    suspend fun switchActiveSource(sourceId: Long) {
        dao.setActiveSource(sourceId)
    }

    suspend fun deleteSource(sourceId: Long) {
        val wasActive = dao.getSourceById(sourceId)?.isActive == true
        dao.deleteSourceCompletely(sourceId)
        if (wasActive) {
            val remaining = dao.observeAllSources().first()
            remaining.firstOrNull()?.let { dao.setActiveSource(it.id) }
        }
    }

    suspend fun addXtreamAccount(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = NetworkClientFactory.normalizeBaseUrl(serverUrl)
            val api = NetworkClientFactory.createXtreamService(normalizedUrl)
            val auth = api.authenticate(username.trim(), password.trim())
            val userInfo = auth.userInfo
                ?: throw IllegalStateException("Server did not return Xtream user information.")
            if (userInfo.username.isBlank()) {
                throw IllegalStateException("Invalid Xtream Codes credentials.")
            }

            val expSec = userInfo.expDate.toLongOrNull()
            val epgUrl = "${normalizedUrl}xmltv.php?username=${username.trim()}&password=${password.trim()}"
            val now = System.currentTimeMillis()
            val newSource = PlaylistSourceEntity(
                name = profileName.ifBlank { userInfo.username },
                type = SourceType.XTREAM,
                serverUrl = normalizedUrl,
                username = username.trim(),
                password = password.trim(),
                epgUrl = epgUrl,
                accountStatus = userInfo.status.ifBlank { "Active" },
                expirationEpochSec = expSec,
                maxConnections = userInfo.maxConnections.ifBlank { "1" },
                activeConnections = userInfo.activeCons.ifBlank { "0" },
                lastSyncedLiveAt = now,
                lastSyncedMoviesAt = now,
                lastSyncedSeriesAt = now,
                isActive = true
            )

            val insertedId = dao.insertSource(newSource)
            dao.setActiveSource(insertedId)
            val savedSource = dao.getSourceById(insertedId) ?: newSource.copy(id = insertedId)

            val liveFormat = preferences.settingsFlow.first().preferredLiveFormat
            coroutineScope {
                val liveJob = async { syncXtreamLiveInternal(savedSource, liveFormat) }
                val vodJob = async { syncXtreamMoviesInternal(savedSource) }
                val seriesJob = async { syncXtreamSeriesInternal(savedSource) }
                liveJob.await()
                vodJob.await()
                seriesJob.await()
            }
            savedSource
        }
    }

    suspend fun addM3uFromUrl(
        playlistName: String,
        m3uUrl: String,
        customEpgUrl: String
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = m3uUrl.trim()
            val request = Request.Builder().url(trimmedUrl).build()
            val response = NetworkClientFactory.sharedOkHttpClient.newCall(request).execute()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: Unable to fetch M3U playlist.")
            }
            val body = response.body ?: throw IllegalStateException("Empty response from M3U URL.")
            val bytes = body.bytes()
            saveParsedM3u(
                name = playlistName.ifBlank { "M3U Playlist" },
                sourceType = SourceType.M3U_URL,
                m3uUrl = trimmedUrl,
                customEpgUrl = customEpgUrl.trim(),
                bytes = bytes
            )
        }
    }

    suspend fun addM3uFromFileUri(
        playlistName: String,
        uri: Uri,
        customEpgUrl: String
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Could not open selected M3U file.")
            saveParsedM3u(
                name = playlistName.ifBlank { "Local M3U" },
                sourceType = SourceType.M3U_FILE,
                m3uUrl = uri.toString(),
                customEpgUrl = customEpgUrl.trim(),
                bytes = bytes
            )
        }
    }

    suspend fun addM3uFromText(
        playlistName: String,
        rawM3uText: String,
        customEpgUrl: String
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = rawM3uText.toByteArray(Charsets.UTF_8)
            saveParsedM3u(
                name = playlistName.ifBlank { "Custom M3U" },
                sourceType = SourceType.M3U_TEXT,
                m3uUrl = "",
                customEpgUrl = customEpgUrl.trim(),
                bytes = bytes
            )
        }
    }

    private suspend fun saveParsedM3u(
        name: String,
        sourceType: String,
        m3uUrl: String,
        customEpgUrl: String,
        bytes: ByteArray
    ): PlaylistSourceEntity {
        val now = System.currentTimeMillis()
        val tempSource = PlaylistSourceEntity(
            name = name,
            type = sourceType,
            m3uUrl = m3uUrl,
            epgUrl = customEpgUrl,
            accountStatus = "M3U Active",
            lastSyncedLiveAt = now,
            lastSyncedMoviesAt = now,
            lastSyncedSeriesAt = now,
            isActive = true
        )
        val sourceId = dao.insertSource(tempSource)
        dao.setActiveSource(sourceId)

        val parsed = M3uParser.parse(sourceId, ByteArrayInputStream(bytes))
        if (parsed.channels.isEmpty()) {
            dao.deleteSourceCompletely(sourceId)
            throw IllegalStateException("No playable channels found in this M3U playlist.")
        }

        val resolvedEpg = customEpgUrl.ifBlank { parsed.detectedEpgUrl }
        val finalSource = tempSource.copy(id = sourceId, epgUrl = resolvedEpg)
        dao.updateSource(finalSource)

        listOf(ContentType.LIVE, ContentType.MOVIE, ContentType.SERIES).forEach { type ->
            val cats = parsed.categories.filter { it.contentType == type }
            val chans = parsed.channels.filter { it.contentType == type }
            dao.replaceContentForType(sourceId, type, cats, chans)
        }
        return finalSource
    }

    suspend fun refreshContentType(source: PlaylistSourceEntity, contentType: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                when (source.type) {
                    SourceType.XTREAM -> {
                        val liveFormat = preferences.settingsFlow.first().preferredLiveFormat
                        when (contentType) {
                            ContentType.LIVE -> syncXtreamLiveInternal(source, liveFormat)
                            ContentType.MOVIE -> syncXtreamMoviesInternal(source)
                            ContentType.SERIES -> syncXtreamSeriesInternal(source)
                        }
                    }
                    SourceType.M3U_URL -> {
                        if (source.m3uUrl.isNotBlank()) {
                            val request = Request.Builder().url(source.m3uUrl).build()
                            val response = NetworkClientFactory.sharedOkHttpClient.newCall(request).execute()
                            if (!response.isSuccessful) {
                                throw IllegalStateException("HTTP ${response.code} refreshing M3U.")
                            }
                            val bytes = response.body?.bytes()
                                ?: throw IllegalStateException("Empty M3U response.")
                            val favIds = dao.getFavoriteIds(source.id).toHashSet()
                            val parsed = M3uParser.parse(source.id, ByteArrayInputStream(bytes))
                            listOf(ContentType.LIVE, ContentType.MOVIE, ContentType.SERIES).forEach { type ->
                                val cats = parsed.categories.filter { it.contentType == type }
                                val chans = parsed.channels.filter { it.contentType == type }
                                    .map { if (favIds.contains(it.id)) it.copy(isFavorite = true) else it }
                                dao.replaceContentForType(source.id, type, cats, chans)
                            }
                            val now = System.currentTimeMillis()
                            dao.updateSource(
                                source.copy(
                                    lastSyncedLiveAt = now,
                                    lastSyncedMoviesAt = now,
                                    lastSyncedSeriesAt = now
                                )
                            )
                        }
                    }
                    else -> {
                        val now = System.currentTimeMillis()
                        dao.updateSource(
                            source.copy(
                                lastSyncedLiveAt = now,
                                lastSyncedMoviesAt = now,
                                lastSyncedSeriesAt = now
                            )
                        )
                    }
                }
            }
        }

    private suspend fun syncXtreamLiveInternal(source: PlaylistSourceEntity, format: String) {
        val api = NetworkClientFactory.createXtreamService(source.serverUrl)
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categoriesDto = api.getLiveCategories(source.username, source.password)
        val streamsDto = api.getLiveStreams(source.username, source.password)

        val catNameById = categoriesDto.associate { it.categoryId to it.categoryName }
        val categories = categoriesDto.mapIndexed { idx, dto ->
            CategoryEntity(
                id = "${source.id}_${ContentType.LIVE}_${dto.categoryId}",
                sourceId = source.id,
                categoryId = dto.categoryId,
                name = dto.categoryName.ifBlank { "Live Category" },
                contentType = ContentType.LIVE,
                isAdultHint = M3uParser.isAdultCategory(dto.categoryName),
                sortOrder = idx
            )
        }

        val channels = streamsDto.mapIndexed { idx, dto ->
            val id = "${source.id}_${ContentType.LIVE}_${dto.streamId}"
            val ext = if (format == "ts") "ts" else "m3u8"
            val streamUrl = "${source.serverUrl}live/${source.username}/${source.password}/${dto.streamId}.$ext"
            ChannelEntity(
                id = id,
                sourceId = source.id,
                streamId = dto.streamId,
                name = dto.name.ifBlank { "Channel ${idx + 1}" },
                streamUrl = streamUrl,
                logoUrl = dto.streamIcon,
                categoryId = dto.categoryId,
                categoryName = catNameById[dto.categoryId] ?: "Live TV",
                contentType = ContentType.LIVE,
                epgChannelId = dto.epgChannelId.ifBlank { dto.streamId },
                containerExtension = ext,
                streamNumber = dto.num.toIntOrNull() ?: (idx + 1),
                isFavorite = favIds.contains(id)
            )
        }

        dao.replaceContentForType(source.id, ContentType.LIVE, categories, channels)
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedLiveAt = System.currentTimeMillis()))
        }
    }

    private suspend fun syncXtreamMoviesInternal(source: PlaylistSourceEntity) {
        val api = NetworkClientFactory.createXtreamService(source.serverUrl)
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categoriesDto = runCatching { api.getVodCategories(source.username, source.password) }.getOrDefault(emptyList())
        val streamsDto = runCatching { api.getVodStreams(source.username, source.password) }.getOrDefault(emptyList())

        val catNameById = categoriesDto.associate { it.categoryId to it.categoryName }
        val categories = categoriesDto.mapIndexed { idx, dto ->
            CategoryEntity(
                id = "${source.id}_${ContentType.MOVIE}_${dto.categoryId}",
                sourceId = source.id,
                categoryId = dto.categoryId,
                name = dto.categoryName.ifBlank { "Movies" },
                contentType = ContentType.MOVIE,
                isAdultHint = M3uParser.isAdultCategory(dto.categoryName),
                sortOrder = idx
            )
        }

        val channels = streamsDto.mapIndexed { idx, dto ->
            val id = "${source.id}_${ContentType.MOVIE}_${dto.streamId}"
            val ext = dto.containerExtension.ifBlank { "mp4" }
            val streamUrl = "${source.serverUrl}movie/${source.username}/${source.password}/${dto.streamId}.$ext"
            ChannelEntity(
                id = id,
                sourceId = source.id,
                streamId = dto.streamId,
                name = dto.name.ifBlank { "Movie ${idx + 1}" },
                streamUrl = streamUrl,
                logoUrl = dto.streamIcon,
                categoryId = dto.categoryId,
                categoryName = catNameById[dto.categoryId] ?: "Movies",
                contentType = ContentType.MOVIE,
                containerExtension = ext,
                rating = dto.rating,
                streamNumber = dto.num.toIntOrNull() ?: (idx + 1),
                isFavorite = favIds.contains(id)
            )
        }

        dao.replaceContentForType(source.id, ContentType.MOVIE, categories, channels)
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedMoviesAt = System.currentTimeMillis()))
        }
    }

    private suspend fun syncXtreamSeriesInternal(source: PlaylistSourceEntity) {
        val api = NetworkClientFactory.createXtreamService(source.serverUrl)
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categoriesDto = runCatching { api.getSeriesCategories(source.username, source.password) }.getOrDefault(emptyList())
        val seriesDto = runCatching { api.getSeries(source.username, source.password) }.getOrDefault(emptyList())

        val catNameById = categoriesDto.associate { it.categoryId to it.categoryName }
        val categories = categoriesDto.mapIndexed { idx, dto ->
            CategoryEntity(
                id = "${source.id}_${ContentType.SERIES}_${dto.categoryId}",
                sourceId = source.id,
                categoryId = dto.categoryId,
                name = dto.categoryName.ifBlank { "Series" },
                contentType = ContentType.SERIES,
                isAdultHint = M3uParser.isAdultCategory(dto.categoryName),
                sortOrder = idx
            )
        }

        val channels = seriesDto.mapIndexed { idx, dto ->
            val id = "${source.id}_${ContentType.SERIES}_${dto.seriesId}"
            ChannelEntity(
                id = id,
                sourceId = source.id,
                streamId = dto.seriesId,
                name = dto.name.ifBlank { "Series ${idx + 1}" },
                streamUrl = "", // episodes resolved via get_series_info
                logoUrl = dto.cover,
                categoryId = dto.categoryId,
                categoryName = catNameById[dto.categoryId] ?: "Series",
                contentType = ContentType.SERIES,
                rating = dto.rating,
                plot = dto.plot,
                year = dto.releaseDate,
                streamNumber = dto.num.toIntOrNull() ?: (idx + 1),
                isFavorite = favIds.contains(id)
            )
        }

        dao.replaceContentForType(source.id, ContentType.SERIES, categories, channels)
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedSeriesAt = System.currentTimeMillis()))
        }
    }

    suspend fun fetchVodInfo(source: PlaylistSourceEntity, vodId: String): Result<XtreamVodDetailInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (source.type != SourceType.XTREAM) return@runCatching null
                val api = NetworkClientFactory.createXtreamService(source.serverUrl)
                api.getVodInfo(source.username, source.password, vodId = vodId).info
            }
        }

    suspend fun fetchSeriesInfo(source: PlaylistSourceEntity, seriesId: String): Result<SeriesDetailResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (source.type != SourceType.XTREAM) {
                    return@runCatching SeriesDetailResult(null, emptyMap())
                }
                val api = NetworkClientFactory.createXtreamService(source.serverUrl)
                val resp = api.getSeriesInfo(source.username, source.password, seriesId = seriesId)
                SeriesDetailResult(resp.info, resp.episodes.orEmpty())
            }
        }

    fun buildXtreamEpisodeUrl(source: PlaylistSourceEntity, episode: XtreamEpisodeDto): String {
        val ext = episode.containerExtension.ifBlank { "mp4" }
        return "${source.serverUrl}series/${source.username}/${source.password}/${episode.id}.$ext"
    }

    suspend fun syncEpgXmltv(source: PlaylistSourceEntity, overrideUrl: String? = null): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = (overrideUrl ?: source.epgUrl).trim()
                if (url.isBlank()) {
                    throw IllegalStateException("No XMLTV EPG URL configured for this playlist.")
                }
                val request = Request.Builder().url(url).build()
                val response = NetworkClientFactory.sharedOkHttpClient.newCall(request).execute()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code} downloading EPG XMLTV.")
                }
                val body = response.body ?: throw IllegalStateException("Empty EPG response.")
                val programs = body.byteStream().use { stream ->
                    XmltvParser.parse(source.id, stream)
                }
                dao.replaceEpgForSource(source.id, programs)
                dao.getSourceById(source.id)?.let { current ->
                    dao.updateSource(current.copy(epgUrl = url, lastSyncedEpgAt = System.currentTimeMillis()))
                }
                programs.size
            }
        }

    suspend fun fetchShortEpgForChannel(source: PlaylistSourceEntity, channel: ChannelEntity): Result<List<EpgProgramEntity>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (source.type != SourceType.XTREAM) return@runCatching emptyList()
                val api = NetworkClientFactory.createXtreamService(source.serverUrl)
                val resp = api.getShortEpg(source.username, source.password, streamId = channel.streamId)
                val items = resp.epgListings.orEmpty().mapNotNull { dto ->
                    val startMs = dto.startTimestamp.toLongOrNull()?.times(1000L) ?: return@mapNotNull null
                    val stopMs = dto.stopTimestamp.toLongOrNull()?.times(1000L) ?: return@mapNotNull null
                    EpgProgramEntity(
                        sourceId = source.id,
                        channelEpgId = channel.epgChannelId.ifBlank { channel.streamId },
                        title = decodeBase64Safe(dto.title),
                        description = decodeBase64Safe(dto.description),
                        startEpochMs = startMs,
                        endEpochMs = stopMs
                    )
                }
                if (items.isNotEmpty()) {
                    val key = channel.epgChannelId.ifBlank { channel.streamId }
                    dao.deleteEpgForChannel(source.id, key)
                    dao.insertEpgPrograms(items)
                }
                items
            }
        }

    private fun decodeBase64Safe(value: String): String {
        if (value.isBlank()) return ""
        return try {
            val decoded = Base64.decode(value, Base64.DEFAULT)
            String(decoded, Charsets.UTF_8).trim().ifBlank { value }
        } catch (_: Exception) {
            value
        }
    }
}
