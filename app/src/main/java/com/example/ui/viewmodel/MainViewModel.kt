package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.EpgProgramEntity
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.ProgramReminderEntity
import com.example.data.local.UniversalTvDatabase
import com.example.data.local.UserSettings
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.XtreamEpisodeDto
import com.example.data.remote.XtreamVodDetailInfo
import com.example.data.repository.IptvRepository
import com.example.data.repository.SeriesDetailResult
import com.example.player.DecoderPreference
import com.example.player.IjkIptvPlayerEngine
import com.example.player.PlaybackDataSourceFactory
import com.example.player.PlayerEngineMode
import com.example.ui.theme.AppTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class BrowserDataState(
    val isLoading: Boolean = true,
    val categories: List<CategoryEntity> = emptyList(),
    val channels: List<ChannelEntity> = emptyList()
)

data class PlayerLaunchRequest(
    val channel: ChannelEntity,
    val streamUrlOverride: String? = null,
    val episodeTitle: String? = null,
    val zapQueue: List<ChannelEntity> = emptyList(),
    val openOverlayOnStart: Boolean = false
)

data class MediaDetailUiState(
    val item: ChannelEntity,
    val isLoading: Boolean = false,
    val vodInfo: XtreamVodDetailInfo? = null,
    val seriesInfo: SeriesDetailResult? = null,
    val error: String? = null
)

sealed interface SyncState {
    data object Idle : SyncState
    data class Syncing(val message: String) : SyncState
    data class Success(val message: String) : SyncState
    data class Error(val message: String) : SyncState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = UniversalTvDatabase.getInstance(application)
    private val preferences = PreferencesManager(application)
    private val repository = IptvRepository(application, database.universalTvDao(), preferences)

    private fun appStr(@StringRes resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    private fun contentTypeDisplayName(contentType: String): String = when (contentType) {
        ContentType.LIVE -> appStr(R.string.live_tv)
        ContentType.MOVIE -> appStr(R.string.movies)
        ContentType.SERIES -> appStr(R.string.series)
        else -> contentType
    }

    init {
        PlaybackDataSourceFactory.warmupAsync()
        IjkIptvPlayerEngine.warmupAsync(application)
    }

    private val _isAuthResolved = MutableStateFlow(false)
    val isAuthResolved: StateFlow<Boolean> = _isAuthResolved.asStateFlow()

    val sources: StateFlow<List<PlaylistSourceEntity>> = repository.sourcesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeSource: StateFlow<PlaylistSourceEntity?> = repository.activeSourceFlow
        .onEach { _isAuthResolved.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settings: StateFlow<UserSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val currentTimeMs: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), System.currentTimeMillis())

    val liveCount: StateFlow<Int> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(0) else repository.observeChannelCount(src.id, ContentType.LIVE)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val movieCount: StateFlow<Int> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(0) else repository.observeChannelCount(src.id, ContentType.MOVIE)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val seriesCount: StateFlow<Int> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(0) else repository.observeChannelCount(src.id, ContentType.SERIES)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allCategoriesForActiveSource: StateFlow<List<CategoryEntity>> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList()) else repository.observeAllCategories(src.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<ChannelEntity>> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList()) else repository.observeFavorites(src.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<ChannelEntity>> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList()) else repository.observeHistory(src.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ProgramReminderEntity>> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList()) else repository.observeReminders(src.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val featuredHighlights: StateFlow<List<ChannelEntity>> = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList())
        else combine(
            repository.observeTopChannels(src.id, ContentType.MOVIE, 6),
            repository.observeTopChannels(src.id, ContentType.LIVE, 4)
        ) { movies, live ->
            (movies + live).take(8)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _unlockedSessionCategories = MutableStateFlow<Set<String>>(emptySet())
    val unlockedSessionCategories: StateFlow<Set<String>> = _unlockedSessionCategories.asStateFlow()

    private val _mediaDetailState = MutableStateFlow<MediaDetailUiState?>(null)
    val mediaDetailState: StateFlow<MediaDetailUiState?> = _mediaDetailState.asStateFlow()

    private val _currentPlayerRequest = MutableStateFlow<PlayerLaunchRequest?>(null)
    val currentPlayerRequest: StateFlow<PlayerLaunchRequest?> = _currentPlayerRequest.asStateFlow()

    private val _epgWindowPrograms = activeSource.flatMapLatest { src ->
        if (src == null) flowOf(emptyList())
        else {
            val now = System.currentTimeMillis()
            repository.observeEpgWindow(src.id, now - 2 * 3600_000L, now + 12 * 3600_000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val epgWindowPrograms: StateFlow<List<EpgProgramEntity>> = _epgWindowPrograms

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchChannelResults: StateFlow<List<ChannelEntity>> = combine(activeSource, _searchQuery) { src, q ->
        src to q.trim()
    }.flatMapLatest { (src, q) ->
        if (src == null || q.length < 2) flowOf(emptyList())
        else repository.searchChannels(src.id, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchEpgResults: StateFlow<List<EpgProgramEntity>> = combine(activeSource, _searchQuery) { src, q ->
        src to q.trim()
    }.flatMapLatest { (src, q) ->
        if (src == null || q.length < 2) flowOf(emptyList())
        else repository.searchEpg(src.id, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val uiMessages = _uiMessages.asSharedFlow()

    private val browserFlows = ConcurrentHashMap<String, StateFlow<BrowserDataState>>()

    fun browserStateFor(contentType: String): StateFlow<BrowserDataState> =
        browserFlows.getOrPut(contentType) {
            activeSource.flatMapLatest { src ->
                if (src == null) {
                    flowOf(BrowserDataState(isLoading = false))
                } else {
                    combine(
                        repository.observeCategories(src.id, contentType),
                        repository.observeChannels(src.id, contentType, null)
                    ) { cats, chs ->
                        BrowserDataState(
                            isLoading = false,
                            categories = cats,
                            channels = chs
                        )
                    }.onStart {
                        emit(BrowserDataState(isLoading = true))
                    }
                }
            }.stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(120_000L),
                BrowserDataState(isLoading = activeSource.value != null || _syncState.value is SyncState.Syncing)
            )
        }

    fun categoriesFor(contentType: String): Flow<List<CategoryEntity>> =
        activeSource.flatMapLatest { src ->
            if (src == null) flowOf(emptyList())
            else repository.observeCategories(src.id, contentType)
        }

    fun channelsFor(contentType: String, categoryId: String?): Flow<List<ChannelEntity>> =
        activeSource.flatMapLatest { src ->
            if (src == null) flowOf(emptyList())
            else repository.observeChannels(src.id, contentType, categoryId)
        }

    fun observeChannelEpg(epgId: String): Flow<List<EpgProgramEntity>> =
        activeSource.flatMapLatest { src ->
            if (src == null || epgId.isBlank()) flowOf(emptyList())
            else repository.observeChannelEpg(src.id, epgId)
        }

    fun isCategoryLocked(category: CategoryEntity, currentSettings: UserSettings): Boolean {
        if (!currentSettings.parentalEnabled) return false
        if (_unlockedSessionCategories.value.contains(category.id)) return false
        val explicitLock = currentSettings.lockedCategoryKeys.contains(category.id)
        val autoAdult = currentSettings.autoLockAdultCategories && category.isAdultHint
        return explicitLock || autoAdult
    }

    fun isChannelLocked(channel: ChannelEntity, currentSettings: UserSettings, categories: List<CategoryEntity>): Boolean {
        if (!currentSettings.parentalEnabled) return false
        val matchingCat = categories.firstOrNull {
            it.categoryId == channel.categoryId && it.contentType == channel.contentType
        }
        return if (matchingCat != null) {
            isCategoryLocked(matchingCat, currentSettings)
        } else {
            false
        }
    }

    fun verifyParentalPin(pin: String): Boolean =
        preferences.verifyPin(pin, settings.value.parentalPinHash)

    fun unlockSessionCategory(categoryCompositeId: String) {
        _unlockedSessionCategories.value = _unlockedSessionCategories.value + categoryCompositeId
    }

    fun clearSessionUnlocks() {
        _unlockedSessionCategories.value = emptySet()
    }

    fun setParentalPin(pin: String) {
        viewModelScope.launch {
            preferences.setParentalPin(pin)
            _uiMessages.tryEmit(appStr(R.string.msg_pin_saved))
        }
    }

    fun setParentalEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setParentalEnabled(enabled)
        }
    }

    fun clearParentalPin() {
        viewModelScope.launch {
            preferences.clearParentalPin()
            _unlockedSessionCategories.value = emptySet()
            _uiMessages.tryEmit(appStr(R.string.msg_pin_removed))
        }
    }

    fun toggleCategoryLock(categoryCompositeKey: String) {
        viewModelScope.launch {
            preferences.toggleCategoryLock(categoryCompositeKey)
        }
    }

    fun setHideLockedCategories(hide: Boolean) {
        viewModelScope.launch { preferences.setHideLockedCategories(hide) }
    }

    fun setAutoLockAdultCategories(autoLock: Boolean) {
        viewModelScope.launch { preferences.setAutoLockAdultCategories(autoLock) }
    }

    fun setPreferredLiveFormat(format: String) {
        viewModelScope.launch {
            preferences.setPreferredLiveFormat(format)
            _uiMessages.tryEmit(appStr(R.string.msg_live_format_updated, format))
        }
    }

    fun setEpgTimeShiftHours(hours: Int) {
        viewModelScope.launch { preferences.setEpgTimeShiftHours(hours) }
    }

    fun setPlayerAspectMode(mode: Int) {
        viewModelScope.launch { preferences.setPlayerAspectMode(mode) }
    }

    fun setAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            preferences.setAppTheme(theme.id)
            _uiMessages.tryEmit(appStr(R.string.msg_theme_applied, theme.localizedName(getApplication())))
        }
    }

    fun setDecoderPreference(preference: DecoderPreference) {
        viewModelScope.launch {
            preferences.setDecoderPreference(preference.id)
        }
    }

    fun setPlayerEngineMode(mode: PlayerEngineMode) {
        viewModelScope.launch {
            preferences.setPlayerEngineMode(mode.id)
            _uiMessages.tryEmit(appStr(R.string.msg_player_engine_set, mode.localizedLabel(getApplication())))
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loginWithEmbeddedHost(
        username: String,
        password: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        addXtreamAccount(
            profileName = appStr(R.string.app_name),
            serverUrl = NetworkClientFactory.EMBEDDED_SERVER_HOST,
            username = username,
            password = password,
            onComplete = onComplete
        )
    }

    fun logoutActiveSource() {
        viewModelScope.launch {
            _currentPlayerRequest.value = null
            _mediaDetailState.value = null
            _unlockedSessionCategories.value = emptySet()
            _syncState.value = SyncState.Idle
            repository.logoutActiveSource()
            _uiMessages.tryEmit(appStr(R.string.msg_logged_out))
        }
    }

    fun addXtreamAccount(
        profileName: String,
        serverUrl: String,
        username: String,
        password: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_xtream_connecting))
            val result = repository.addXtreamAccount(profileName, serverUrl, username, password) { progress ->
                _syncState.value = SyncState.Syncing(progress)
            }
            result.fold(
                onSuccess = { src ->
                    _syncState.value = SyncState.Success(appStr(R.string.msg_xtream_connected, src.name))
                    _uiMessages.tryEmit(appStr(R.string.msg_xtream_synced, src.name))
                    onComplete(true)
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_xtream_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                    onComplete(false)
                }
            )
        }
    }

    fun addM3uFromUrl(
        playlistName: String,
        m3uUrl: String,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_m3u_downloading))
            val result = repository.addM3uFromUrl(playlistName, m3uUrl, epgUrl) { progress ->
                _syncState.value = SyncState.Syncing(progress)
            }
            result.fold(
                onSuccess = { src ->
                    _syncState.value = SyncState.Success(appStr(R.string.msg_m3u_loaded_status, src.name))
                    _uiMessages.tryEmit(appStr(R.string.msg_m3u_loaded_toast, src.name))
                    onComplete(true)
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_m3u_url_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                    onComplete(false)
                }
            )
        }
    }

    fun addM3uFromFileUri(
        playlistName: String,
        uri: Uri,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_m3u_reading_file))
            val result = repository.addM3uFromFileUri(playlistName, uri, epgUrl) { progress ->
                _syncState.value = SyncState.Syncing(progress)
            }
            result.fold(
                onSuccess = { src ->
                    _syncState.value = SyncState.Success(appStr(R.string.msg_m3u_imported_status, src.name))
                    _uiMessages.tryEmit(appStr(R.string.msg_m3u_imported_toast, src.name))
                    onComplete(true)
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_m3u_file_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                    onComplete(false)
                }
            )
        }
    }

    fun addM3uFromText(
        playlistName: String,
        rawText: String,
        epgUrl: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_m3u_parsing_text))
            val result = repository.addM3uFromText(playlistName, rawText, epgUrl) { progress ->
                _syncState.value = SyncState.Syncing(progress)
            }
            result.fold(
                onSuccess = { src ->
                    _syncState.value = SyncState.Success(appStr(R.string.msg_m3u_imported_status, src.name))
                    _uiMessages.tryEmit(appStr(R.string.msg_playlist_imported_toast, src.name))
                    onComplete(true)
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_m3u_text_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                    onComplete(false)
                }
            )
        }
    }

    fun refreshContentType(contentType: String) {
        val src = activeSource.value ?: run {
            _uiMessages.tryEmit(appStr(R.string.msg_no_active_playlist))
            return
        }
        val label = contentTypeDisplayName(contentType)
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_refreshing_type, label))
            repository.refreshContentType(src, contentType) { progress ->
                _syncState.value = SyncState.Syncing(progress)
            }.fold(
                onSuccess = {
                    _syncState.value = SyncState.Success(appStr(R.string.msg_updated_type, label))
                    _uiMessages.tryEmit(appStr(R.string.msg_refreshed_type, label))
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_refresh_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                }
            )
        }
    }

    fun syncEpg(overrideUrl: String? = null) {
        val src = activeSource.value ?: run {
            _uiMessages.tryEmit(appStr(R.string.msg_connect_before_epg))
            return
        }
        viewModelScope.launch {
            _syncState.value = SyncState.Syncing(appStr(R.string.msg_syncing_epg))
            repository.syncEpgXmltv(src, overrideUrl).fold(
                onSuccess = { count ->
                    _syncState.value = SyncState.Success(appStr(R.string.msg_synced_epg_count, count))
                    _uiMessages.tryEmit(appStr(R.string.msg_epg_updated_toast, count))
                },
                onFailure = { err ->
                    val msg = err.message ?: appStr(R.string.msg_epg_failed)
                    _syncState.value = SyncState.Error(msg)
                    _uiMessages.tryEmit(msg)
                }
            )
        }
    }

    fun fetchShortEpgForChannel(channel: ChannelEntity) {
        val src = activeSource.value ?: return
        viewModelScope.launch {
            repository.fetchShortEpgForChannel(src, channel)
        }
    }

    fun switchSource(sourceId: Long) {
        viewModelScope.launch {
            repository.switchActiveSource(sourceId)
            _unlockedSessionCategories.value = emptySet()
        }
    }

    fun deleteSource(sourceId: Long) {
        viewModelScope.launch {
            repository.deleteSource(sourceId)
        }
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(channel)
        }
    }

    fun addReminder(channel: ChannelEntity, program: EpgProgramEntity) {
        val src = activeSource.value ?: return
        viewModelScope.launch {
            repository.addReminder(src.id, channel, program)
            _uiMessages.tryEmit(appStr(R.string.msg_reminder_set, program.title))
        }
    }

    fun deleteReminder(reminderId: Long) {
        viewModelScope.launch { repository.deleteReminder(reminderId) }
    }

    fun openMediaDetail(channel: ChannelEntity) {
        val src = activeSource.value ?: return
        _mediaDetailState.value = MediaDetailUiState(item = channel, isLoading = true)
        viewModelScope.launch {
            when (channel.contentType) {
                ContentType.MOVIE -> {
                    val info = repository.fetchVodInfo(src, channel.streamId).getOrNull()
                    _mediaDetailState.value = MediaDetailUiState(
                        item = channel,
                        isLoading = false,
                        vodInfo = info
                    )
                }
                ContentType.SERIES -> {
                    repository.fetchSeriesInfo(src, channel.streamId).fold(
                        onSuccess = { res ->
                            _mediaDetailState.value = MediaDetailUiState(
                                item = channel,
                                isLoading = false,
                                seriesInfo = res
                            )
                        },
                        onFailure = { err ->
                            _mediaDetailState.value = MediaDetailUiState(
                                item = channel,
                                isLoading = false,
                                error = err.message
                            )
                        }
                    )
                }
                else -> {
                    _mediaDetailState.value = MediaDetailUiState(item = channel, isLoading = false)
                }
            }
        }
    }

    fun dismissMediaDetail() {
        _mediaDetailState.value = null
    }

    private var postSwitchJob: Job? = null

    fun openLiveTvDirect(
        onLaunched: () -> Unit,
        onNoChannels: () -> Unit
    ) {
        val src = activeSource.value
        if (src == null) {
            onNoChannels()
            return
        }

        val currentSettings = settings.value
        val cachedLive = browserFlows[ContentType.LIVE]?.value
        if (cachedLive != null && !cachedLive.isLoading && cachedLive.channels.isNotEmpty()) {
            val unlocked = cachedLive.channels.filterNot {
                isChannelLocked(it, currentSettings, cachedLive.categories)
            }
            val startChannel = unlocked
                .filter { it.lastWatchedAt > 0L }
                .maxByOrNull { it.lastWatchedAt }
                ?: unlocked.firstOrNull()
                ?: cachedLive.channels.firstOrNull()

            if (startChannel != null) {
                launchPlayer(
                    channel = startChannel,
                    zapQueue = unlocked.ifEmpty { cachedLive.channels },
                    openOverlayOnStart = true
                )
                onLaunched()
                return
            }
        }

        viewModelScope.launch {
            val topLive = repository.getTopLiveChannels(src.id, limit = 80)
            if (topLive.isEmpty()) {
                onNoChannels()
                return@launch
            }
            val allCats = allCategoriesForActiveSource.value.filter { it.contentType == ContentType.LIVE }
            val unlocked = topLive.filterNot { isChannelLocked(it, currentSettings, allCats) }
            val startChannel = unlocked.firstOrNull() ?: topLive.first()
            launchPlayer(
                channel = startChannel,
                zapQueue = unlocked.ifEmpty { topLive },
                openOverlayOnStart = true
            )
            onLaunched()
        }
    }

    fun launchPlayer(
        channel: ChannelEntity,
        zapQueue: List<ChannelEntity> = emptyList(),
        episode: XtreamEpisodeDto? = null,
        openOverlayOnStart: Boolean = false
    ) {
        val src = activeSource.value
        val overrideUrl = if (episode != null && src != null) {
            repository.buildXtreamEpisodeUrl(src, episode)
        } else null

        _currentPlayerRequest.value = PlayerLaunchRequest(
            channel = channel,
            streamUrlOverride = overrideUrl,
            episodeTitle = episode?.let { "S${it.season}E${it.episodeNum} • ${it.title}" },
            zapQueue = zapQueue,
            openOverlayOnStart = openOverlayOnStart
        )

        // Defer history write + short EPG fetch slightly so SQLite/Room updates don't compete with ExoPlayer startup
        postSwitchJob?.cancel()
        postSwitchJob = viewModelScope.launch {
            delay(1400L)
            repository.recordWatchHistory(channel.id, channel.watchPositionMs)
            if (channel.contentType == ContentType.LIVE) {
                fetchShortEpgForChannel(channel)
            }
        }
    }

    fun updateCurrentChannelPosition(channelId: String, positionMs: Long) {
        viewModelScope.launch {
            repository.recordWatchHistory(channelId, positionMs)
        }
    }

    fun clearSyncBanner() {
        _syncState.value = SyncState.Idle
    }
}
