package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.PlaylistSourceEntity
import com.example.ui.components.BroadcastBackground
import com.example.ui.components.UniversalTvLogo
import com.example.ui.components.formatExpirationDate
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveBlueEnd
import com.example.ui.theme.LiveBlueStart
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.LockRose
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MoviesCrimson
import com.example.ui.theme.MoviesCrimsonDark
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.SeriesAmberDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SyncState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    activeSource: PlaylistSourceEntity?,
    currentTimeMs: Long,
    liveCount: Int,
    movieCount: Int,
    seriesCount: Int,
    featuredItems: List<ChannelEntity>,
    syncState: SyncState,
    isRecording: Boolean,
    onOpenLiveTv: () -> Unit,
    onOpenMovies: () -> Unit,
    onOpenSeries: () -> Unit,
    onRefreshType: (String) -> Unit,
    onOpenMasterSearch: () -> Unit,
    onOpenMultiScreen: () -> Unit,
    onOpenScreenRecord: () -> Unit,
    onOpenEpgGuide: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccountInfo: () -> Unit,
    onOpenWatchlistHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenPlaylistManager: () -> Unit,
    onOpenAddSource: () -> Unit,
    onFeaturedClick: (ChannelEntity) -> Unit
) {
    val context = LocalContext.current
    val currentLocale = Locale.getDefault()
    val timeStr = remember(currentTimeMs, currentLocale) {
        SimpleDateFormat("hh:mm a", currentLocale).format(Date(currentTimeMs))
    }
    val dateStr = remember(currentTimeMs, currentLocale) {
        SimpleDateFormat("MMMM dd, yyyy", currentLocale).format(Date(currentTimeMs))
    }

    BroadcastBackground {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val isWide = maxWidth >= 600.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // --- TOP BAR ---
                DashboardTopBar(
                    isWide = isWide,
                    isRecording = isRecording,
                    timeStr = timeStr,
                    dateStr = dateStr,
                    onOpenMasterSearch = onOpenMasterSearch,
                    onOpenMultiScreen = onOpenMultiScreen,
                    onOpenScreenRecord = onOpenScreenRecord,
                    onOpenEpgGuide = onOpenEpgGuide,
                    onOpenNotifications = onOpenNotifications,
                    onOpenAccountInfo = onOpenAccountInfo,
                    onOpenWatchlistHistory = onOpenWatchlistHistory,
                    onOpenSettings = onOpenSettings,
                    onOpenThemePicker = onOpenThemePicker,
                    onOpenPlaylistManager = onOpenPlaylistManager
                )

                // Sync Progress Banner
                AnimatedVisibility(visible = syncState is SyncState.Syncing || syncState is SyncState.Error) {
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        when (syncState) {
                            is SyncState.Syncing -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = syncState.message,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ElectricCyan,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    color = ElectricCyan,
                                    trackColor = NavySurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(CircleShape)
                                )
                            }
                            is SyncState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = LockRose.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, LockRose),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = syncState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- MAIN DASHBOARD BENTO GRID ---
                if (isWide) {
                    // Wide / Landscape / Tablet layout matching the attached screenshot!
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Left Column: Tall LIVE TV Hero Card
                        LiveTvHeroCard(
                            channelCount = liveCount,
                            lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedLiveAt ?: 0L),
                            onClick = onOpenLiveTv,
                            onRefresh = { onRefreshType(ContentType.LIVE) },
                            modifier = Modifier
                                .weight(0.28f)
                                .fillMaxHeight()
                        )

                        // Middle Column: Stacked MOVIES (Crimson) + SERIES (Amber) Split Cards
                        Column(
                            modifier = Modifier
                                .weight(0.38f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            SplitMediaCategoryCard(
                                title = stringResource(R.string.movies),
                                count = movieCount,
                                lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedMoviesAt ?: 0L),
                                imageRes = R.drawable.img_card_movies,
                                accentStart = MoviesCrimson,
                                accentEnd = MoviesCrimsonDark,
                                icon = Icons.Filled.MovieCreation,
                                onClick = onOpenMovies,
                                onRefresh = { onRefreshType(ContentType.MOVIE) },
                                tag = "movies_card",
                                refreshTag = "refresh_movies_button",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )

                            SplitMediaCategoryCard(
                                title = stringResource(R.string.series),
                                count = seriesCount,
                                lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedSeriesAt ?: 0L),
                                imageRes = R.drawable.img_card_series,
                                accentStart = SeriesAmber,
                                accentEnd = SeriesAmberDark,
                                icon = Icons.Filled.Theaters,
                                onClick = onOpenSeries,
                                onRefresh = { onRefreshType(ContentType.SERIES) },
                                tag = "series_card",
                                refreshTag = "refresh_series_button",
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            )
                        }

                        // Right Column: Featured Spotlight Carousel Card
                        FeaturedSpotlightCard(
                            activeSource = activeSource,
                            featuredItems = featuredItems,
                            onFeaturedClick = onFeaturedClick,
                            onAddSourceClick = onOpenAddSource,
                            modifier = Modifier
                                .weight(0.34f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    // Adaptive Portrait Phone Layout
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Master Search pill on compact portrait
                        Surface(
                            onClick = onOpenMasterSearch,
                            shape = RoundedCornerShape(14.dp),
                            color = NavySurface,
                            border = BorderStroke(1.dp, NavyBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.02f, fillOnFocusAlpha = 0.14f)
                                .testTag("portrait_master_search_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.portrait_search_prompt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        LiveTvHeroCard(
                            channelCount = liveCount,
                            lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedLiveAt ?: 0L),
                            onClick = onOpenLiveTv,
                            onRefresh = { onRefreshType(ContentType.LIVE) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        )

                        SplitMediaCategoryCard(
                            title = stringResource(R.string.movies),
                            count = movieCount,
                            lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedMoviesAt ?: 0L),
                            imageRes = R.drawable.img_card_movies,
                            accentStart = MoviesCrimson,
                            accentEnd = MoviesCrimsonDark,
                            icon = Icons.Filled.MovieCreation,
                            onClick = onOpenMovies,
                            onRefresh = { onRefreshType(ContentType.MOVIE) },
                            tag = "movies_card",
                            refreshTag = "refresh_movies_button",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                        )

                        SplitMediaCategoryCard(
                            title = stringResource(R.string.series),
                            count = seriesCount,
                            lastUpdated = formatRelativeTime(context, activeSource?.lastSyncedSeriesAt ?: 0L),
                            imageRes = R.drawable.img_card_series,
                            accentStart = SeriesAmber,
                            accentEnd = SeriesAmberDark,
                            icon = Icons.Filled.Theaters,
                            onClick = onOpenSeries,
                            onRefresh = { onRefreshType(ContentType.SERIES) },
                            tag = "series_card",
                            refreshTag = "refresh_series_button",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                        )

                        FeaturedSpotlightCard(
                            activeSource = activeSource,
                            featuredItems = featuredItems,
                            onFeaturedClick = onFeaturedClick,
                            onAddSourceClick = onOpenAddSource,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- BOTTOM STATUS BAR (matches reference screenshot) ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val expirationText = when {
                        activeSource == null -> stringResource(R.string.no_playlist)
                        activeSource.expirationEpochSec != null -> formatExpirationDate(context, activeSource.expirationEpochSec)
                        activeSource.accountStatus.equals("Active", ignoreCase = true) -> stringResource(R.string.status_active)
                        activeSource.accountStatus.equals("M3U Active", ignoreCase = true) -> stringResource(R.string.status_m3u_active)
                        else -> activeSource.accountStatus
                    }
                    Text(
                        text = stringResource(R.string.expiration_label, expirationText),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            R.string.logged_in_label,
                            activeSource?.username?.ifBlank { activeSource.name } ?: stringResource(R.string.not_connected)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardTopBar(
    isWide: Boolean,
    isRecording: Boolean,
    timeStr: String,
    dateStr: String,
    onOpenMasterSearch: () -> Unit,
    onOpenMultiScreen: () -> Unit,
    onOpenScreenRecord: () -> Unit,
    onOpenEpgGuide: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccountInfo: () -> Unit,
    onOpenWatchlistHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenThemePicker: () -> Unit,
    onOpenPlaylistManager: () -> Unit
) {
    var overflowExpanded by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val barWidth = maxWidth
        val showFullDate = barWidth >= 1020.dp
        val showSearchLabel = barWidth >= 840.dp
        val showAllInline = barWidth >= 1040.dp
        val showMediumInline = barWidth >= 700.dp

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UniversalTvLogo(compact = !isWide)

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = timeStr,
                        maxLines = 1,
                        softWrap = false,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary
                    )
                    if (showFullDate) {
                        Text(
                            text = dateStr,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        onClick = onOpenMasterSearch,
                        shape = RoundedCornerShape(10.dp),
                        color = NavySurface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, NavyBorder),
                        modifier = Modifier
                            .height(40.dp)
                            .tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan, scaleOnFocus = 1.05f, fillOnFocusAlpha = 0.16f)
                            .testTag("master_search_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (showSearchLabel) 12.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = stringResource(R.string.master_search),
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            if (showSearchLabel) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (barWidth >= 980.dp) stringResource(R.string.master_search) else stringResource(R.string.search),
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Right Action Icons (responsive overflow keeps logo & clock clear at every width)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (barWidth >= 700.dp) 4.dp else 0.dp)
            ) {
                HeaderIconButton(
                    icon = Icons.Filled.GridView,
                    contentDescription = stringResource(R.string.multi_screen_title),
                    tag = "multi_screen_button",
                    tint = ElectricCyan,
                    onClick = onOpenMultiScreen
                )
                HeaderIconButton(
                    icon = Icons.Filled.Videocam,
                    contentDescription = stringResource(R.string.screen_recording_title),
                    tag = "screen_record_button",
                    tint = if (isRecording) LockRose else TextPrimary,
                    onClick = onOpenScreenRecord
                )
                if (showMediumInline) {
                    HeaderIconButton(
                        icon = Icons.Filled.EventNote,
                        contentDescription = stringResource(R.string.epg_guide),
                        tag = "epg_nav_button",
                        onClick = onOpenEpgGuide
                    )
                }
                if (showAllInline) {
                    HeaderIconButton(
                        icon = Icons.Filled.Notifications,
                        contentDescription = stringResource(R.string.notifications),
                        tag = "notifications_button",
                        onClick = onOpenNotifications
                    )
                    HeaderIconButton(
                        icon = Icons.Filled.Person,
                        contentDescription = stringResource(R.string.account_info),
                        tag = "account_info_button",
                        onClick = onOpenAccountInfo
                    )
                    HeaderIconButton(
                        icon = Icons.Filled.History,
                        contentDescription = stringResource(R.string.watchlist_history),
                        tag = "history_nav_button",
                        onClick = onOpenWatchlistHistory
                    )
                }
                HeaderIconButton(
                    icon = Icons.Filled.Palette,
                    contentDescription = stringResource(R.string.choose_app_theme),
                    tag = "theme_picker_button",
                    onClick = onOpenThemePicker
                )
                HeaderIconButton(
                    icon = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_parental_control),
                    tag = "settings_nav_button",
                    onClick = onOpenSettings
                )
                if (showMediumInline) {
                    HeaderIconButton(
                        icon = Icons.Filled.SwitchAccount,
                        contentDescription = stringResource(R.string.switch_playlist),
                        tag = "playlists_nav_button",
                        onClick = onOpenPlaylistManager
                    )
                }
                if (!showAllInline) {
                    Box {
                        HeaderIconButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tag = "top_bar_more_button",
                            onClick = { overflowExpanded = true }
                        )
                        DropdownMenu(
                            expanded = overflowExpanded,
                            onDismissRequest = { overflowExpanded = false },
                            containerColor = NavySurfaceElevated
                        ) {
                            if (!showMediumInline) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.epg_guide), color = TextPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.EventNote, contentDescription = null, tint = ElectricCyan) },
                                    onClick = {
                                        overflowExpanded = false
                                        onOpenEpgGuide()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.switch_playlist), color = TextPrimary) },
                                    leadingIcon = { Icon(Icons.Filled.SwitchAccount, contentDescription = null, tint = ElectricCyan) },
                                    onClick = {
                                        overflowExpanded = false
                                        onOpenPlaylistManager()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.watchlist_history), color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, tint = ElectricCyan) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenWatchlistHistory()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notifications), color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Notifications, contentDescription = null, tint = SeriesAmber) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenNotifications()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.account_info), color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = TextPrimary) },
                                onClick = {
                                    overflowExpanded = false
                                    onOpenAccountInfo()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tag: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .tvFocusHighlight(
                shape = CircleShape,
                focusColor = ElectricCyan,
                scaleOnFocus = 1.14f,
                fillOnFocusAlpha = 0.30f
            )
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isFocused && tint != LockRose) Color.White else tint,
            modifier = Modifier.size(23.dp)
        )
    }
}

@Composable
private fun LiveTvHeroCard(
    channelCount: Int,
    lastUpdated: String,
    onClick: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.35f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .tvFocusHighlight(RoundedCornerShape(18.dp), ElectricCyan, scaleOnFocus = 1.035f, fillOnFocusAlpha = 0.10f)
            .testTag("live_tv_card")
    ) {
        val palette = LocalAppPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            palette.liveBlueTop,
                            LiveBlueStart,
                            LiveBlueEnd
                        )
                    )
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_card_live_tv),
                contentDescription = stringResource(R.string.live_tv_image_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Subtle dark broadcast scrim for readable LIVE TV title & bottom bar
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MidnightBg.copy(alpha = 0.16f),
                                LiveBlueEnd.copy(alpha = 0.42f),
                                MidnightBg.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            // Top Channel Count Badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(LiveEmerald)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (channelCount > 0) {
                        stringResource(R.string.live_channels_badge, channelCount)
                    } else {
                        stringResource(R.string.live_broadcast_badge)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ElectricCyan
                )
            }

            // LIVE TV Title
            Text(
                text = stringResource(R.string.live_tv),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                ),
                color = TextPrimary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 68.dp)
            )

            // Bottom Metadata + Refresh Button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC040B1E)))
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.last_updated_format, lastUpdated),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                RefreshSquareButton(
                    onClick = onRefresh,
                    contentDescription = stringResource(R.string.refresh_content_desc, stringResource(R.string.live_tv)),
                    tag = "refresh_live_button"
                )
            }
        }
    }
}

@Composable
private fun SplitMediaCategoryCard(
    title: String,
    count: Int,
    lastUpdated: String,
    imageRes: Int,
    accentStart: Color,
    accentEnd: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    onRefresh: () -> Unit,
    tag: String,
    refreshTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accentStart.copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .tvFocusHighlight(RoundedCornerShape(18.dp), ElectricCyan)
            .testTag(tag)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Scene Artwork matching reference cards
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                ) {
                    Image(
                        painter = painterResource(id = imageRes),
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x44060D21), Color.Transparent, Color(0xAA060C1A))
                                )
                            )
                    )
                    if (count > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xAA060D21),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.titles_count_badge, count),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Right Vibrant Solid Accent Panel (Red for MOVIES, Amber for SERIES)
                Box(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(listOf(accentStart, accentEnd))
                        )
                        .padding(14.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = TextPrimary,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = TextPrimary.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = 8.dp)
                            .size(44.dp)
                    )
                }
            }

            // Bottom Bar overlay across card
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC060C1A)))
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.last_updated_format, lastUpdated),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                RefreshSquareButton(
                    onClick = onRefresh,
                    contentDescription = stringResource(R.string.refresh_content_desc, title),
                    tag = refreshTag
                )
            }
        }
    }
}

@Composable
private fun FeaturedSpotlightCard(
    activeSource: PlaylistSourceEntity?,
    featuredItems: List<ChannelEntity>,
    onFeaturedClick: (ChannelEntity) -> Unit,
    onAddSourceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeIndex by remember(featuredItems.size) { mutableIntStateOf(0) }
    LaunchedEffect(featuredItems) {
        if (featuredItems.size > 1) {
            while (true) {
                delay(5000L)
                activeIndex = (activeIndex + 1) % featuredItems.size
            }
        }
    }

    val currentItem = featuredItems.getOrNull(activeIndex)

    Surface(
        onClick = {
            if (activeSource == null || currentItem == null) {
                onAddSourceClick()
            } else {
                onFeaturedClick(currentItem)
            }
        },
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NavyBorder),
        color = NavySurface,
        shadowElevation = 8.dp,
        modifier = modifier
            .tvFocusHighlight(RoundedCornerShape(18.dp), ElectricCyan, scaleOnFocus = 1.035f, fillOnFocusAlpha = 0.10f)
            .testTag("featured_spotlight_card")
    ) {
        if (activeSource == null || currentItem == null) {
            // Featured spotlight backdrop matching the reference screenshot + quick connect CTA
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_card_featured),
                    contentDescription = stringResource(R.string.featured_spotlight_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x22040A18),
                                    Color(0x88040A18),
                                    Color(0xF0040A18)
                                )
                            )
                        )
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElectricCyan.copy(alpha = 0.22f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = stringResource(if (activeSource == null) R.string.featured else R.string.connected_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFFAFAFA),
                        border = BorderStroke(1.5.dp, ElectricCyan.copy(alpha = 0.8f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.universal_player_icon_fg),
                            contentDescription = stringResource(R.string.icon_content_description),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(if (activeSource == null) R.string.app_name else R.string.playlist_connected),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(
                            if (activeSource == null) R.string.playlist_connect_prompt else R.string.playlist_watch_prompt
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(5) { idx ->
                            val selected = idx == 2
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 20.dp else 7.dp)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) TextPrimary else TextMuted.copy(alpha = 0.6f))
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onAddSourceClick,
                        colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .tvFocusHighlight(RoundedCornerShape(12.dp), ElectricCyan, scaleOnFocus = 1.04f, fillOnFocusAlpha = 0.18f)
                            .testTag("home_add_source_button")
                    ) {
                        Text(stringResource(R.string.add_xtream_m3u), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize()
            ) {
                if (currentItem.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = currentItem.logoUrl,
                        contentDescription = currentItem.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_card_featured),
                        contentDescription = currentItem.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom Poster Scrim + Title + Carousel Dots (matches reference screenshot!)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xE6040A18), Color(0xFF040A18))
                            )
                        )
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElectricCyan.copy(alpha = 0.22f)
                    ) {
                        val contentTypeFallback = when (currentItem.contentType) {
                            ContentType.LIVE -> stringResource(R.string.live_tv)
                            ContentType.MOVIE -> stringResource(R.string.movies)
                            ContentType.SERIES -> stringResource(R.string.series)
                            else -> currentItem.contentType
                        }
                        Text(
                            text = currentItem.categoryName.ifBlank { contentTypeFallback },
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = currentItem.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        featuredItems.forEachIndexed { idx, _ ->
                            val selected = idx == activeIndex
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 20.dp else 7.dp)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) TextPrimary else TextMuted.copy(alpha = 0.6f))
                                    .clickable { activeIndex = idx }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RefreshSquareButton(
    onClick: () -> Unit,
    contentDescription: String,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = TextPrimary,
        modifier = Modifier
            .size(34.dp)
            .tvFocusHighlight(RoundedCornerShape(8.dp), ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.22f)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = contentDescription,
                tint = Color(0xFF0A142E),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
