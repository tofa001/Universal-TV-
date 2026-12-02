package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.ContentType
import com.example.data.remote.CloudRemoteRepository
import com.example.data.remote.RemoteSource
import com.example.data.remote.RemoteSourceType
import com.example.data.remote.RemoteSyncStatus
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.authStateFlow
import com.example.ui.components.AccountInfoDialog
import com.example.ui.components.AddSourceDialog
import com.example.ui.components.MediaDetailDialog
import com.example.ui.components.NotificationsDialog
import com.example.ui.screens.ChannelBrowserScreen
import com.example.ui.screens.CloudSyncAuthenticatedScreen
import com.example.ui.screens.CloudSyncUnauthenticatedScreen
import com.example.ui.screens.EpgGuideScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IntroSplashOverlay
import com.example.ui.screens.MasterSearchScreen
import com.example.ui.screens.ParentalSettingsScreen
import com.example.ui.screens.PlaylistManagerScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WatchlistHistoryScreen
import com.example.ui.theme.UniversalTvTheme
import com.example.ui.viewmodel.CloudSyncViewModel
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SyncState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

private object Routes {
    const val DASHBOARD = "dashboard"
    const val BROWSER = "browser/{contentType}"
    const val EPG = "epg"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val PLAYLISTS = "playlists"
    const val CLOUD_SYNC = "cloud_sync"
    const val HISTORY = "history"
    const val PLAYER = "player"

    fun browser(type: String) = "browser/$type"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UniversalTvTheme {
                UniversalTvApp()
            }
        }
    }
}

@Composable
fun UniversalTvApp(
    viewModel: MainViewModel = viewModel()
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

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

    var showAddSourceDialog by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var cloudSnackbarMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = this
            )
        }
    }

    LaunchedEffect(cloudSnackbarMessage) {
        cloudSnackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            cloudSnackbarMessage = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val activeSignedInUser = currentUser
    if (activeSignedInUser != null) {
        key(activeSignedInUser.uid) {
            AuthenticatedRemoteAutoReceiver(
                currentUserId = activeSignedInUser.uid,
                mainViewModel = viewModel,
                onShowMessage = { cloudSnackbarMessage = it }
            )
        }
    }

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
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = if (showIntro) {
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
                    onOpenEpgGuide = { navController.navigate(Routes.EPG) },
                    onOpenNotifications = { showNotificationsDialog = true },
                    onOpenAccountInfo = { showAccountDialog = true },
                    onOpenWatchlistHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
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
                    onOpenCloudSync = { navController.navigate(Routes.CLOUD_SYNC) },
                    onSwitchSource = { viewModel.switchSource(it) },
                    onDeleteSource = { viewModel.deleteSource(it) }
                )
            }

            composable(Routes.CLOUD_SYNC) {
                val signedInUser = currentUser
                if (signedInUser == null) {
                    CloudSyncUnauthenticatedScreen(
                        onBack = { navController.popBackStack() },
                        onAuthSuccess = { cloudSnackbarMessage = "Google Cloud Sync connected." }
                    )
                } else {
                    key(signedInUser.uid) {
                        CloudSyncAuthenticatedScreen(
                            currentUserId = signedInUser.uid,
                            userEmail = signedInUser.email,
                            activeSource = activeSource,
                            onBack = { navController.popBackStack() },
                            onImportRemoteSource = { remote, onDone ->
                                importRemoteSourceToTv(viewModel, remote, onDone)
                            },
                            onShowMessage = { cloudSnackbarMessage = it }
                        )
                    }
                }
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

            composable(Routes.PLAYER) {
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp)
        )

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
            },
            onOpenCloudSync = { navController.navigate(Routes.CLOUD_SYNC) }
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
            onOpenCloudSync = { navController.navigate(Routes.CLOUD_SYNC) }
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

@Composable
private fun AuthenticatedRemoteAutoReceiver(
    currentUserId: String,
    mainViewModel: MainViewModel,
    onShowMessage: (String) -> Unit
) {
    val cloudViewModel: CloudSyncViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudSyncViewModel(CloudRemoteRepository(db), currentUserId)
            }
        }
    )

    val remoteState by cloudViewModel.remoteSourcesState.collectAsStateWithLifecycle()
    val processedIds = remember(currentUserId) { mutableSetOf<String>() }

    LaunchedEffect(remoteState) {
        val items = (remoteState as? CloudUiState.Success)?.data ?: return@LaunchedEffect
        val pending = items.firstOrNull {
            it.syncStatus == RemoteSyncStatus.PENDING && !processedIds.contains(it.id)
        } ?: return@LaunchedEffect

        processedIds.add(pending.id)
        importRemoteSourceToTv(mainViewModel, pending) { ok ->
            cloudViewModel.markSyncStatus(
                pending.id,
                if (ok) RemoteSyncStatus.IMPORTED else RemoteSyncStatus.FAILED
            )
            if (ok) {
                onShowMessage("Remote playlist imported: ${pending.name}")
            }
        }
    }
}

private fun importRemoteSourceToTv(
    mainViewModel: MainViewModel,
    remote: RemoteSource,
    onComplete: (Boolean) -> Unit
) {
    if (remote.sourceType == RemoteSourceType.XTREAM) {
        mainViewModel.addXtreamAccount(
            profileName = remote.name,
            serverUrl = remote.serverUrl,
            username = remote.username,
            password = remote.password,
            onComplete = onComplete
        )
    } else {
        mainViewModel.addM3uFromUrl(
            playlistName = remote.name,
            m3uUrl = remote.m3uUrl,
            epgUrl = remote.epgUrl,
            onComplete = onComplete
        )
    }
}

