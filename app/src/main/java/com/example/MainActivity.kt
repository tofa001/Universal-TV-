package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.player.DecoderPreference
import com.example.player.PlayerEngineMode
import com.example.recording.ScreenRecorderController
import com.example.ui.components.AccountInfoDialog
import com.example.ui.components.AddSourceDialog
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.FloatingRecordingPill
import com.example.ui.components.MediaDetailDialog
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.ScreenRecordingDialog
import com.example.ui.components.ThemeSelectorDialog
import com.example.ui.screens.ChannelBrowserScreen
import com.example.ui.screens.EpgGuideScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IntroSplashOverlay
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MasterSearchScreen
import com.example.ui.screens.MultiScreenPlayerScreen
import com.example.ui.screens.ParentalSettingsScreen
import com.example.ui.screens.PlaylistManagerScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchlistHistoryScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.UniversalTvTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object Routes {
    const val DASHBOARD = "dashboard"
    const val BROWSER = "browser/{contentType}"
    const val EPG = "epg"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYLISTS = "playlists"
    const val HISTORY = "history"
    const val MULTI_SCREEN = "multi_screen"
    const val PLAYER = "player"

    fun browser(type: String) = "browser/$type"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UniversalTvApp()
        }
    }
}

@Composable
fun UniversalTvApp(
    viewModel: MainViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val isAuthResolved by viewModel.isAuthResolved.collectAsStateWithLifecycle()
    val activeSource by viewModel.activeSource.collectAsStateWithLifecycle()
    val allSources by viewModel.sources.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.currentTimeMs.collectAsStateWithLifecycle()
    val liveCount by viewModel.liveCount.collectAsStateWithLifecycle()
    val movieCount by viewModel.movieCount.collectAsStateWithLifecycle()
    val seriesCount by viewModel.seriesCount.collectAsStateWithLifecycle()
    val featuredItems by viewModel.featuredHighlights.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategoriesForActiveSource.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val unlockedCategories by viewModel.unlockedSessionCategories.collectAsStateWithLifecycle()
    val mediaDetailState by viewModel.mediaDetailState.collectAsStateWithLifecycle()
    val currentPlayerRequest by viewModel.currentPlayerRequest.collectAsStateWithLifecycle()
    val epgWindowPrograms by viewModel.epgWindowPrograms.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchChannels by viewModel.searchChannelResults.collectAsStateWithLifecycle()
    val searchEpg by viewModel.searchEpgResults.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val recordingState by ScreenRecorderController.state.collectAsStateWithLifecycle()

    var showAddSourceDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showScreenRecordDialog by remember { mutableStateOf(false) }
    val selectedTheme = AppTheme.fromId(settings.appTheme)

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenRecorderController.startService(context, result.resultCode, data)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
    }

    fun requestStartScreenRecording() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(recordingState.lastMessage, recordingState.errorMessage) {
        val msg = recordingState.lastMessage ?: recordingState.errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            ScreenRecorderController.clearFeedback()
        }
    }

    LaunchedEffect(showScreenRecordDialog) {
        if (showScreenRecordDialog) {
            ScreenRecorderController.refreshClips(context)
        }
    }

    UniversalTvTheme(appTheme = selectedTheme) {

    var showIntro by rememberSaveable { mutableStateOf(true) }
    var isExitingIntro by remember { mutableStateOf(false) }
    val introExitProgress by animateFloatAsState(
        targetValue = if (isExitingIntro) 1f else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "intro_exit_progress"
    )
    LaunchedEffect(isExitingIntro) {
        if (isExitingIntro) {
            delay(740L)
            showIntro = false
        }
    }

    if (liveCount > 0 && syncState !is SyncState.Syncing) {
        LaunchedEffect(activeSource?.id, liveCount) {
            viewModel.browserStateFor(ContentType.LIVE).collect { }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val contentModifier = if (showIntro) {
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = introExitProgress.coerceIn(0f, 1f)
                    alpha = p
                    val s = 0.94f + (0.06f * p)
                    scaleX = s
                    scaleY = s
                }
        } else {
            Modifier.fillMaxSize()
        }

        if (!isAuthResolved) {
            BroadcastBackground(modifier = contentModifier) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
        } else if (activeSource == null) {
            Box(modifier = contentModifier) {
                LoginScreen(
                    isSyncing = syncState is SyncState.Syncing,
                    syncMessage = (syncState as? SyncState.Syncing)?.message,
                    syncError = (syncState as? SyncState.Error)?.message,
                    onClearError = { viewModel.clearSyncBanner() },
                    onOpenThemePicker = { showThemeDialog = true },
                    onSubmitLogin = { username, password ->
                        viewModel.loginWithEmbeddedHost(username, password)
                    }
                )
            }
        } else {
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD,
                modifier = contentModifier
            ) {
            composable(Routes.DASHBOARD) {
                HomeDashboardScreen(
                    activeSource = activeSource,
                    currentTimeMs = currentTimeMs,
                    liveCount = liveCount,
                    movieCount = movieCount,
                    seriesCount = seriesCount,
                    featuredItems = featuredItems,
                    syncState = syncState,
                    isRecording = recordingState.isRecording,
                    onOpenLiveTv = {
                        viewModel.openLiveTvDirect(
                            onLaunched = {
                                if (navController.currentDestination?.route == Routes.DASHBOARD) {
                                    navController.navigate(Routes.PLAYER)
                                }
                            },
                            onNoChannels = {
                                viewModel.clearSyncBanner()
                                showAddSourceDialog = true
                            }
                        )
                    },
                    onOpenMovies = { navController.navigate(Routes.browser(ContentType.MOVIE)) },
                    onOpenSeries = { navController.navigate(Routes.browser(ContentType.SERIES)) },
                    onRefreshType = { viewModel.refreshContentType(it) },
                    onOpenMasterSearch = { navController.navigate(Routes.SEARCH) },
                    onOpenMultiScreen = { navController.navigate(Routes.MULTI_SCREEN) },
                    onOpenScreenRecord = { showScreenRecordDialog = true },
                    onOpenEpgGuide = { navController.navigate(Routes.EPG) },
                    onOpenNotifications = { showNotificationsDialog = true },
                    onOpenAccountInfo = { showAccountDialog = true },
                    onOpenWatchlistHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onOpenThemePicker = { showThemeDialog = true },
                    onOpenPlaylistManager = { navController.navigate(Routes.PLAYLISTS) },
                    onOpenAddSource = {
                        viewModel.clearSyncBanner()
                        showAddSourceDialog = true
                    },
                    onFeaturedClick = { item ->
                        if (item.contentType == ContentType.LIVE) {
                            viewModel.launchPlayer(item, featuredItems.filter { it.contentType == ContentType.LIVE })
                            navController.navigate(Routes.PLAYER)
                        } else {
                            viewModel.openMediaDetail(item)
                        }
                    }
                )
            }

            composable(
                route = Routes.BROWSER,
                arguments = listOf(navArgument("contentType") { type = NavType.StringType })
            ) { backStackEntry ->
                val contentType = backStackEntry.arguments?.getString("contentType") ?: ContentType.LIVE
                val browserState by remember(contentType) {
                    viewModel.browserStateFor(contentType)
                }.collectAsStateWithLifecycle()
                val expectedCount = when (contentType) {
                    ContentType.MOVIE -> movieCount
                    ContentType.SERIES -> seriesCount
                    else -> liveCount
                }

                ChannelBrowserScreen(
                    contentType = contentType,
                    categories = browserState.categories,
                    channels = browserState.channels,
                    isLoading = browserState.isLoading,
                    expectedCount = expectedCount,
                    epgPrograms = epgWindowPrograms,
                    settings = settings,
                    unlockedSessionCategories = unlockedCategories,
                    onUnlockCategory = { viewModel.unlockSessionCategory(it) },
                    onVerifyPin = { viewModel.verifyParentalPin(it) },
                    onBack = { navController.popBackStack() },
                    onRefresh = { viewModel.refreshContentType(contentType) },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onSelectChannel = { item, queue ->
                        if (item.contentType == ContentType.LIVE) {
                            viewModel.launchPlayer(item, queue)
                            navController.navigate(Routes.PLAYER)
                        } else {
                            viewModel.openMediaDetail(item)
                        }
                    },
                    onOpenAddSource = {
                        viewModel.clearSyncBanner()
                        showAddSourceDialog = true
                    }
                )
            }

            composable(Routes.EPG) {
                val liveCats by remember {
                    viewModel.categoriesFor(ContentType.LIVE)
                }.collectAsStateWithLifecycle(emptyList())
                val liveChannels by remember {
                    viewModel.channelsFor(ContentType.LIVE, null)
                }.collectAsStateWithLifecycle(emptyList())

                EpgGuideScreen(
                    activeSource = activeSource,
                    categories = liveCats,
                    liveChannels = liveChannels,
                    epgPrograms = epgWindowPrograms,
                    settings = settings,
                    syncState = syncState,
                    onBack = { navController.popBackStack() },
                    onSyncEpg = { url -> viewModel.syncEpg(url) },
                    onFetchChannelEpg = { ch -> viewModel.fetchShortEpgForChannel(ch) },
                    onWatchChannel = { ch, queue ->
                        viewModel.launchPlayer(ch, queue)
                        navController.navigate(Routes.PLAYER)
                    },
                    onSetReminder = { ch, prog -> viewModel.addReminder(ch, prog) }
                )
            }

            composable(Routes.SEARCH) {
                MasterSearchScreen(
                    query = searchQuery,
                    channelResults = searchChannels,
                    epgResults = searchEpg,
                    onQueryChange = { viewModel.updateSearchQuery(it) },
                    onBack = { navController.popBackStack() },
                    onSelectChannel = { item ->
                        if (item.contentType == ContentType.LIVE) {
                            viewModel.launchPlayer(item)
                            navController.navigate(Routes.PLAYER)
                        } else {
                            viewModel.openMediaDetail(item)
                        }
                    }
                )
            }

            composable(Routes.SETTINGS) {
                ParentalSettingsScreen(
                    settings = settings,
                    categories = allCategories,
                    onBack = { navController.popBackStack() },
                    onVerifyPin = { viewModel.verifyParentalPin(it) },
                    onSetPin = { viewModel.setParentalPin(it) },
                    onSetParentalEnabled = { viewModel.setParentalEnabled(it) },
                    onClearPin = { viewModel.clearParentalPin() },
                    onToggleCategoryLock = { viewModel.toggleCategoryLock(it) },
                    onSetHideLocked = { viewModel.setHideLockedCategories(it) },
                    onSetAutoLockAdult = { viewModel.setAutoLockAdultCategories(it) },
                    onSetLiveFormat = { viewModel.setPreferredLiveFormat(it) },
                    onSetEpgShift = { viewModel.setEpgTimeShiftHours(it) },
                    onSetAppTheme = { viewModel.setAppTheme(it) },
                    onSetEngineMode = { viewModel.setPlayerEngineMode(it) },
                    onClearSessionUnlocks = { viewModel.clearSessionUnlocks() }
                )
            }

            composable(Routes.PLAYLISTS) {
                PlaylistManagerScreen(
                    sources = allSources,
                    onBack = { navController.popBackStack() },
                    onAddSource = {
                        viewModel.clearSyncBanner()
                        showAddSourceDialog = true
                    },
                    onSwitchSource = { viewModel.switchSource(it) },
                    onDeleteSource = { viewModel.deleteSource(it) }
                )
            }

            composable(Routes.HISTORY) {
                WatchlistHistoryScreen(
                    favorites = favorites,
                    history = watchHistory,
                    reminders = reminders,
                    onBack = { navController.popBackStack() },
                    onSelectChannel = { item ->
                        if (item.contentType == ContentType.LIVE) {
                            viewModel.launchPlayer(item)
                            navController.navigate(Routes.PLAYER)
                        } else {
                            viewModel.openMediaDetail(item)
                        }
                    },
                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                    onDeleteReminder = { viewModel.deleteReminder(it) }
                )
            }

            composable(Routes.MULTI_SCREEN) {
                val liveBrowserState by remember {
                    viewModel.browserStateFor(ContentType.LIVE)
                }.collectAsStateWithLifecycle()

                val unlockedLiveCategories = remember(liveBrowserState.categories, settings, unlockedCategories) {
                    liveBrowserState.categories.filter { !viewModel.isCategoryLocked(it, settings) }
                }
                val lockedLiveIds = remember(liveBrowserState.categories, settings, unlockedCategories) {
                    liveBrowserState.categories
                        .filter { viewModel.isCategoryLocked(it, settings) }
                        .map { it.categoryId }
                        .toHashSet()
                }
                val unlockedLiveChannels = remember(liveBrowserState.channels, lockedLiveIds) {
                    liveBrowserState.channels.filter { !lockedLiveIds.contains(it.categoryId) }
                }

                MultiScreenPlayerScreen(
                    categories = unlockedLiveCategories,
                    liveChannels = unlockedLiveChannels,
                    isRecording = recordingState.isRecording,
                    onBack = { navController.popBackStack() },
                    onOpenFullscreen = { ch, queue ->
                        viewModel.launchPlayer(ch, queue)
                        navController.navigate(Routes.PLAYER)
                    },
                    onOpenScreenRecord = { showScreenRecordDialog = true },
                    onOpenAddSource = {
                        viewModel.clearSyncBanner()
                        showAddSourceDialog = true
                    }
                )
            }

            composable(
                route = Routes.PLAYER,
                enterTransition = { fadeIn(animationSpec = tween(100)) },
                exitTransition = { fadeOut(animationSpec = tween(100)) }
            ) {
                val request = currentPlayerRequest
                if (request == null) {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                } else {
                    val channelEpg by remember(request.channel.epgChannelId) {
                        viewModel.observeChannelEpg(request.channel.epgChannelId)
                    }.collectAsStateWithLifecycle(emptyList())

                    val browserState by remember(request.channel.contentType) {
                        viewModel.browserStateFor(request.channel.contentType)
                    }.collectAsStateWithLifecycle()
                    val rawCategories = browserState.categories
                    val rawChannels = browserState.channels

                    val overlayUnlockedCategories = remember(rawCategories, settings, unlockedCategories) {
                        rawCategories.filter { !viewModel.isCategoryLocked(it, settings) }
                    }
                    val overlayLockedCategoryIds = remember(rawCategories, settings, unlockedCategories) {
                        rawCategories.filter { viewModel.isCategoryLocked(it, settings) }
                            .map { it.categoryId }
                            .toHashSet()
                    }
                    val overlayUnlockedChannels = remember(rawChannels, overlayLockedCategoryIds) {
                        rawChannels.filter { !overlayLockedCategoryIds.contains(it.categoryId) }
                    }

                    VideoPlayerScreen(
                        request = request,
                        epgForChannel = channelEpg,
                        overlayCategories = overlayUnlockedCategories,
                        allOverlayChannels = overlayUnlockedChannels,
                        aspectMode = settings.playerAspectMode,
                        onAspectModeChange = { viewModel.setPlayerAspectMode(it) },
                        engineMode = PlayerEngineMode.fromId(settings.playerEngineMode),
                        onEngineModeChange = { viewModel.setPlayerEngineMode(it) },
                        decoderPreference = DecoderPreference.fromId(settings.decoderPreference),
                        onDecoderPreferenceChange = { viewModel.setDecoderPreference(it) },
                        isRecording = recordingState.isRecording,
                        onOpenScreenRecord = { showScreenRecordDialog = true },
                        onBack = { navController.popBackStack() },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onSwitchChannel = { newCh, updatedQueue ->
                            viewModel.launchPlayer(newCh, updatedQueue)
                        },
                        onSavePosition = { id, pos -> viewModel.updateCurrentChannelPosition(id, pos) }
                    )
                }
            }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        )

        if (recordingState.isRecording && !showIntro) {
            FloatingRecordingPill(
                elapsedSec = recordingState.elapsedSec,
                onStop = { ScreenRecorderController.stopService(context) },
                onOpenDialog = { showScreenRecordDialog = true },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp)
            )
        }

        if (showIntro) {
            IntroSplashOverlay(
                exitProgress = introExitProgress,
                isExiting = isExitingIntro,
                onStartExit = { isExitingIntro = true }
            )
        }
    }

    if (showAddSourceDialog) {
        AddSourceDialog(
            isSyncing = syncState is SyncState.Syncing,
            syncMessage = (syncState as? SyncState.Syncing)?.message,
            syncError = (syncState as? SyncState.Error)?.message,
            onDismiss = { showAddSourceDialog = false },
            onAddXtream = { name, url, user, pass ->
                viewModel.addXtreamAccount(name, url, user, pass) { ok ->
                    if (ok) showAddSourceDialog = false
                }
            },
            onAddM3uUrl = { name, url, epg ->
                viewModel.addM3uFromUrl(name, url, epg) { ok ->
                    if (ok) showAddSourceDialog = false
                }
            },
            onAddM3uFile = { name, uri, epg ->
                viewModel.addM3uFromFileUri(name, uri, epg) { ok ->
                    if (ok) showAddSourceDialog = false
                }
            },
            onAddM3uText = { name, text, epg ->
                viewModel.addM3uFromText(name, text, epg) { ok ->
                    if (ok) showAddSourceDialog = false
                }
            }
        )
    }

    if (showAccountDialog) {
        AccountInfoDialog(
            source = activeSource,
            liveCount = liveCount,
            movieCount = movieCount,
            seriesCount = seriesCount,
            onDismiss = { showAccountDialog = false },
            onSwitchSource = { navController.navigate(Routes.PLAYLISTS) },
            onLogout = { viewModel.logoutActiveSource() }
        )
    }

    if (showNotificationsDialog) {
        NotificationsDialog(
            source = activeSource,
            reminders = reminders,
            onDismiss = { showNotificationsDialog = false },
            onDeleteReminder = { viewModel.deleteReminder(it) },
            onSyncEpg = { viewModel.syncEpg() }
        )
    }

    if (showThemeDialog) {
        ThemeSelectorDialog(
            currentTheme = selectedTheme,
            onSelectTheme = { viewModel.setAppTheme(it) },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showScreenRecordDialog) {
        ScreenRecordingDialog(
            state = recordingState,
            onStartRecording = {
                showScreenRecordDialog = false
                requestStartScreenRecording()
            },
            onStopRecording = { ScreenRecorderController.stopService(context) },
            onPlayClip = { clip ->
                showScreenRecordDialog = false
                val recordedChannel = ChannelEntity(
                    id = "rec_${clip.id}",
                    sourceId = -1L,
                    streamId = clip.id,
                    name = clip.title,
                    streamUrl = clip.uri,
                    categoryName = context.getString(R.string.recordings_category),
                    contentType = ContentType.MOVIE
                )
                viewModel.launchPlayer(recordedChannel)
                navController.navigate(Routes.PLAYER)
            },
            onDeleteClip = { clip ->
                coroutineScope.launch {
                    ScreenRecorderController.deleteClip(context, clip)
                }
            },
            onDismiss = { showScreenRecordDialog = false }
        )
    }

    mediaDetailState?.let { detail ->
        MediaDetailDialog(
            state = detail,
            onDismiss = { viewModel.dismissMediaDetail() },
            onToggleFavorite = { viewModel.toggleFavorite(it) },
            onPlayMovie = { item ->
                viewModel.dismissMediaDetail()
                viewModel.launchPlayer(item)
                navController.navigate(Routes.PLAYER)
            },
            onPlayEpisode = { seriesItem, episode ->
                viewModel.dismissMediaDetail()
                viewModel.launchPlayer(seriesItem, episode = episode)
                navController.navigate(Routes.PLAYER)
            }
        )
    }
    }
}

