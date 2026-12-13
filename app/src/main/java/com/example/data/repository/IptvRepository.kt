package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.R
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
import com.example.data.remote.XtreamStreamParser
import com.example.data.remote.XtreamVodDetailInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import retrofit2.HttpException
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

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

    fun observeTopChannels(sourceId: Long, contentType: String, limit: Int): Flow<List<ChannelEntity>> =
        dao.observeTopChannelsByType(sourceId, contentType, limit)

    suspend fun getTopLiveChannels(sourceId: Long, limit: Int = 50): List<ChannelEntity> =
        dao.getTopLiveChannels(sourceId, limit)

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

    suspend fun logoutActiveSource() {
        val active = dao.getActiveSource() ?: return
        dao.deleteSourceCompletely(active.id)
    }

    suspend fun addXtreamAccount(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
        onProgress: (String) -> Unit = {}
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = NetworkClientFactory.normalizeBaseUrl(serverUrl)
            val cleanUser = username.trim()
            val cleanPass = password.trim()
            onProgress(context.getString(R.string.msg_xtream_connecting))

            val api = NetworkClientFactory.createXtreamService(normalizedUrl)
            val auth = try {
                api.authenticate(cleanUser, cleanPass)
            } catch (httpErr: HttpException) {
                if (httpErr.code() == 401 || httpErr.code() == 403 || httpErr.code() == 404) {
                    throw IllegalStateException(context.getString(R.string.err_invalid_credentials))
                }
                throw IllegalStateException(context.getString(R.string.err_server_http, httpErr.code()))
            } catch (_: IOException) {
                throw IllegalStateException(context.getString(R.string.err_network_unreachable))
            }

            val userInfo = auth.userInfo
                ?: throw IllegalStateException(context.getString(R.string.err_invalid_credentials))
            if (userInfo.auth == "0" || userInfo.auth.equals("false", ignoreCase = true) || userInfo.username.isBlank()) {
                throw IllegalStateException(context.getString(R.string.err_invalid_credentials))
            }
            if (userInfo.status.equals("Disabled", ignoreCase = true) ||
                userInfo.status.equals("Banned", ignoreCase = true) ||
                userInfo.status.equals("Expired", ignoreCase = true)
            ) {
                throw IllegalStateException(context.getString(R.string.err_account_inactive, userInfo.status))
            }

            val expSec = userInfo.expDate.toLongOrNull()
            val epgUrl = "${normalizedUrl}xmltv.php?username=$cleanUser&password=$cleanPass"
            val now = System.currentTimeMillis()
            val newSource = PlaylistSourceEntity(
                name = profileName.ifBlank { userInfo.username },
                type = SourceType.XTREAM,
                serverUrl = normalizedUrl,
                username = cleanUser,
                password = cleanPass,
                epgUrl = epgUrl,
                accountStatus = userInfo.status.ifBlank { "Active" },
                expirationEpochSec = expSec,
                maxConnections = userInfo.maxConnections.ifBlank { "1" },
                activeConnections = userInfo.activeCons.ifBlank { "0" },
                lastSyncedLiveAt = now,
                lastSyncedMoviesAt = now,
                lastSyncedSeriesAt = now,
                isActive = false
            )

            val insertedId = dao.insertSource(newSource)
            val savedSource = dao.getSourceById(insertedId) ?: newSource.copy(id = insertedId)
            val liveFormat = preferences.settingsFlow.first().preferredLiveFormat

            // Process catalogs sequentially with streaming JSON so low-RAM TVs never freeze or OOM
            var firstError: Throwable? = null
            onProgress(context.getString(R.string.progress_loading_live_tv))
            val liveCount = runCatching { syncXtreamLiveInternal(savedSource, liveFormat, onProgress) }
                .onFailure { firstError = it }
                .getOrDefault(0)

            onProgress(context.getString(R.string.progress_loading_movies))
            val vodCount = runCatching { syncXtreamMoviesInternal(savedSource, onProgress) }
                .onFailure { if (firstError == null) firstError = it }
                .getOrDefault(0)

            onProgress(context.getString(R.string.progress_loading_series))
            val seriesCount = runCatching { syncXtreamSeriesInternal(savedSource, onProgress) }
                .onFailure { if (firstError == null) firstError = it }
                .getOrDefault(0)

            if (liveCount == 0 && vodCount == 0 && seriesCount == 0) {
                dao.deleteSourceCompletely(insertedId)
                throw firstError ?: IllegalStateException(context.getString(R.string.err_xtream_empty_catalog))
            }

            dao.setActiveSource(insertedId)
            dao.getSourceById(insertedId) ?: savedSource.copy(isActive = true)
        }
    }

    suspend fun addM3uFromUrl(
        playlistName: String,
        m3uUrl: String,
        customEpgUrl: String,
        onProgress: (String) -> Unit = {}
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmedUrl = m3uUrl.trim()
            onProgress(context.getString(R.string.msg_m3u_downloading))
            val request = Request.Builder().url(trimmedUrl).build()
            NetworkClientFactory.sharedOkHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException(context.getString(R.string.err_m3u_http, response.code))
                }
                val body = response.body ?: throw IllegalStateException(context.getString(R.string.err_m3u_empty_body))
                saveStreamingM3u(
                    name = playlistName.ifBlank { context.getString(R.string.default_playlist_m3u) },
                    sourceType = SourceType.M3U_URL,
                    m3uUrl = trimmedUrl,
                    customEpgUrl = customEpgUrl.trim(),
                    inputStream = body.byteStream(),
                    onProgress = onProgress
                )
            }
        }
    }

    suspend fun addM3uFromFileUri(
        playlistName: String,
        uri: Uri,
        customEpgUrl: String,
        onProgress: (String) -> Unit = {}
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            onProgress(context.getString(R.string.msg_m3u_reading_file))
            val stream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException(context.getString(R.string.err_m3u_open_file))
            stream.use { input ->
                saveStreamingM3u(
                    name = playlistName.ifBlank { context.getString(R.string.default_playlist_local_m3u) },
                    sourceType = SourceType.M3U_FILE,
                    m3uUrl = uri.toString(),
                    customEpgUrl = customEpgUrl.trim(),
                    inputStream = input,
                    onProgress = onProgress
                )
            }
        }
    }

    suspend fun addM3uFromText(
        playlistName: String,
        rawM3uText: String,
        customEpgUrl: String,
        onProgress: (String) -> Unit = {}
    ): Result<PlaylistSourceEntity> = withContext(Dispatchers.IO) {
        runCatching {
            ByteArrayInputStream(rawM3uText.toByteArray(Charsets.UTF_8)).use { input ->
                saveStreamingM3u(
                    name = playlistName.ifBlank { context.getString(R.string.default_playlist_custom_m3u) },
                    sourceType = SourceType.M3U_TEXT,
                    m3uUrl = "",
                    customEpgUrl = customEpgUrl.trim(),
                    inputStream = input,
                    onProgress = onProgress
                )
            }
        }
    }

    private suspend fun saveStreamingM3u(
        name: String,
        sourceType: String,
        m3uUrl: String,
        customEpgUrl: String,
        inputStream: InputStream,
        onProgress: (String) -> Unit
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
            isActive = false
        )
        val sourceId = dao.insertSource(tempSource)

        var detectedEpg = ""
        val categories = ArrayList<CategoryEntity>(64)
        var totalChannels = 0

        try {
            M3uParser.parseStreaming(
                sourceId = sourceId,
                inputStream = inputStream,
                batchSize = 500,
                onEpgDetected = { detectedEpg = it },
                onNewCategory = { categories.add(it) },
                onChannelBatch = { batch ->
                    dao.insertChannels(batch)
                    totalChannels += batch.size
                    if (totalChannels % 1500 == 0 || totalChannels <= 500) {
                        onProgress(context.getString(R.string.progress_loading_playlist_count, totalChannels))
                    }
                }
            )
            if (totalChannels == 0) {
                dao.deleteSourceCompletely(sourceId)
                throw IllegalStateException(context.getString(R.string.err_m3u_no_channels))
            }

            if (categories.isNotEmpty()) {
                categories.chunked(250).forEach { dao.insertCategories(it) }
            }

            val resolvedEpg = customEpgUrl.ifBlank { detectedEpg }
            val finalSource = tempSource.copy(id = sourceId, epgUrl = resolvedEpg, isActive = true)
            dao.setActiveSource(sourceId)
            dao.updateSource(finalSource)
            return finalSource
        } catch (t: Throwable) {
            dao.deleteSourceCompletely(sourceId)
            throw t
        }
    }

    suspend fun refreshContentType(
        source: PlaylistSourceEntity,
        contentType: String,
        onProgress: (String) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            when (source.type) {
                SourceType.XTREAM -> {
                    val liveFormat = preferences.settingsFlow.first().preferredLiveFormat
                    when (contentType) {
                        ContentType.LIVE -> syncXtreamLiveInternal(source, liveFormat, onProgress)
                        ContentType.MOVIE -> syncXtreamMoviesInternal(source, onProgress)
                        ContentType.SERIES -> syncXtreamSeriesInternal(source, onProgress)
                    }
                }
                SourceType.M3U_URL -> {
                    if (source.m3uUrl.isNotBlank()) {
                        onProgress(context.getString(R.string.msg_m3u_downloading))
                        val request = Request.Builder().url(source.m3uUrl).build()
                        NetworkClientFactory.sharedOkHttpClient.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                throw IllegalStateException(context.getString(R.string.err_m3u_refresh_http, response.code))
                            }
                            val body = response.body ?: throw IllegalStateException(context.getString(R.string.err_m3u_empty_body))
                            val favIds = dao.getFavoriteIds(source.id).toHashSet()
                            val categories = ArrayList<CategoryEntity>(64)

                            dao.deleteAllCategoriesForSource(source.id)
                            dao.deleteAllChannelsForSource(source.id)

                            var total = 0
                            M3uParser.parseStreaming(
                                sourceId = source.id,
                                inputStream = body.byteStream(),
                                favIds = favIds,
                                batchSize = 500,
                                onNewCategory = { categories.add(it) },
                                onChannelBatch = { batch ->
                                    dao.insertChannels(batch)
                                    total += batch.size
                                    onProgress(context.getString(R.string.progress_refreshing_playlist_count, total))
                                }
                            )
                            if (categories.isNotEmpty()) {
                                categories.chunked(250).forEach { dao.insertCategories(it) }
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

    private fun buildXtreamActionUrl(source: PlaylistSourceEntity, action: String): String {
        val base = "${source.serverUrl}player_api.php".toHttpUrlOrNull()
            ?: throw IllegalArgumentException(context.getString(R.string.err_invalid_xtream_url, source.serverUrl))
        return base.newBuilder()
            .addQueryParameter("username", source.username)
            .addQueryParameter("password", source.password)
            .addQueryParameter("action", action)
            .build()
            .toString()
    }

    private fun fetchXtreamCategories(
        source: PlaylistSourceEntity,
        action: String,
        contentType: String,
        defaultName: String
    ): List<CategoryEntity> {
        val req = Request.Builder().url(buildXtreamActionUrl(source, action)).build()
        return NetworkClientFactory.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use emptyList()
            val body = resp.body ?: return@use emptyList()
            XtreamStreamParser.parseCategories(body.source(), source.id, contentType, defaultName)
        }
    }

    private suspend fun syncXtreamLiveInternal(
        source: PlaylistSourceEntity,
        format: String,
        onProgress: (String) -> Unit
    ): Int {
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categories = runCatching {
            fetchXtreamCategories(source, "get_live_categories", ContentType.LIVE, context.getString(R.string.default_cat_live))
        }.getOrDefault(emptyList())
        val catNameById = categories.associate { it.categoryId to it.name }

        val req = Request.Builder().url(buildXtreamActionUrl(source, "get_live_streams")).build()
        var insertedCount = 0
        NetworkClientFactory.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException(context.getString(R.string.err_live_http, resp.code))
            }
            val body = resp.body ?: throw IllegalStateException(context.getString(R.string.err_live_empty))
            dao.deleteCategoriesByType(source.id, ContentType.LIVE)
            dao.deleteChannelsByType(source.id, ContentType.LIVE)
            if (categories.isNotEmpty()) {
                categories.chunked(250).forEach { dao.insertCategories(it) }
            }

            var running = 0
            insertedCount = XtreamStreamParser.streamLiveChannels(
                source = body.source(),
                playlistSource = source,
                format = format,
                catNameById = catNameById,
                favIds = favIds,
                batchSize = 500
            ) { batch ->
                dao.insertChannels(batch)
                running += batch.size
                if (running % 1500 == 0 || running <= 500) {
                    onProgress(context.getString(R.string.progress_loading_live_count, running))
                }
            }
        }
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedLiveAt = System.currentTimeMillis()))
        }
        return insertedCount
    }

    private suspend fun syncXtreamMoviesInternal(
        source: PlaylistSourceEntity,
        onProgress: (String) -> Unit
    ): Int {
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categories = runCatching {
            fetchXtreamCategories(source, "get_vod_categories", ContentType.MOVIE, context.getString(R.string.default_cat_movies))
        }.getOrDefault(emptyList())
        val catNameById = categories.associate { it.categoryId to it.name }

        val req = Request.Builder().url(buildXtreamActionUrl(source, "get_vod_streams")).build()
        var insertedCount = 0
        NetworkClientFactory.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use
            val body = resp.body ?: return@use
            dao.deleteCategoriesByType(source.id, ContentType.MOVIE)
            dao.deleteChannelsByType(source.id, ContentType.MOVIE)
            if (categories.isNotEmpty()) {
                categories.chunked(250).forEach { dao.insertCategories(it) }
            }

            var running = 0
            insertedCount = XtreamStreamParser.streamVodChannels(
                source = body.source(),
                playlistSource = source,
                catNameById = catNameById,
                favIds = favIds,
                batchSize = 500
            ) { batch ->
                dao.insertChannels(batch)
                running += batch.size
                if (running % 1500 == 0 || running <= 500) {
                    onProgress(context.getString(R.string.progress_loading_movies_count, running))
                }
            }
        }
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedMoviesAt = System.currentTimeMillis()))
        }
        return insertedCount
    }

    private suspend fun syncXtreamSeriesInternal(
        source: PlaylistSourceEntity,
        onProgress: (String) -> Unit
    ): Int {
        val favIds = dao.getFavoriteIds(source.id).toHashSet()
        val categories = runCatching {
            fetchXtreamCategories(source, "get_series_categories", ContentType.SERIES, context.getString(R.string.default_cat_series))
        }.getOrDefault(emptyList())
        val catNameById = categories.associate { it.categoryId to it.name }

        val req = Request.Builder().url(buildXtreamActionUrl(source, "get_series")).build()
        var insertedCount = 0
        NetworkClientFactory.sharedOkHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use
            val body = resp.body ?: return@use
            dao.deleteCategoriesByType(source.id, ContentType.SERIES)
            dao.deleteChannelsByType(source.id, ContentType.SERIES)
            if (categories.isNotEmpty()) {
                categories.chunked(250).forEach { dao.insertCategories(it) }
            }

            var running = 0
            insertedCount = XtreamStreamParser.streamSeriesChannels(
                source = body.source(),
                playlistSource = source,
                catNameById = catNameById,
                favIds = favIds,
                batchSize = 500
            ) { batch ->
                dao.insertChannels(batch)
                running += batch.size
                if (running % 1500 == 0 || running <= 500) {
                    onProgress(context.getString(R.string.progress_loading_series_count, running))
                }
            }
        }
        dao.getSourceById(source.id)?.let { current ->
            dao.updateSource(current.copy(lastSyncedSeriesAt = System.currentTimeMillis()))
        }
        return insertedCount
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
                    throw IllegalStateException(context.getString(R.string.err_epg_no_url))
                }
                val request = Request.Builder().url(url).build()
                NetworkClientFactory.sharedOkHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException(context.getString(R.string.err_epg_http, response.code))
                    }
                    val body = response.body ?: throw IllegalStateException(context.getString(R.string.err_epg_empty))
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
