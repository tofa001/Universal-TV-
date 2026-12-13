package com.example.ui.screens

import android.app.Activity
import android.view.KeyEvent as AndroidKeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.EpgProgramEntity
import com.example.player.AutoFailoverPlayerEngine
import com.example.player.DecoderPreference
import com.example.player.IptvPlayerEngine
import com.example.player.PlayerBufferProfile
import com.example.player.PlayerEngineMode
import com.example.player.PlayerMediaRequest
import com.example.player.TrackSelectionDialog
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.PlayerLaunchRequest
import kotlinx.coroutines.delay

private const val BOUQUET_FAVORITE = "__FAV__"
private const val BOUQUET_ALL = "__ALL__"

private data class BouquetItem(
    val id: String,
    val numberLabel: String,
    val title: String
)

private fun isConfirmKey(keyCode: Int): Boolean =
    keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
        keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: PlayerLaunchRequest,
    epgForChannel: List<EpgProgramEntity>,
    overlayCategories: List<CategoryEntity> = emptyList(),
    allOverlayChannels: List<ChannelEntity> = emptyList(),
    aspectMode: Int,
    onAspectModeChange: (Int) -> Unit,
    engineMode: PlayerEngineMode = PlayerEngineMode.AUTO,
    onEngineModeChange: (PlayerEngineMode) -> Unit = {},
    decoderPreference: DecoderPreference = DecoderPreference.HARDWARE_FIRST,
    onDecoderPreferenceChange: (DecoderPreference) -> Unit = {},
    isRecording: Boolean = false,
    onOpenScreenRecord: (() -> Unit)? = null,
    onBack: () -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onSwitchChannel: (ChannelEntity, List<ChannelEntity>) -> Unit,
    onSavePosition: (String, Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val channel = request.channel
    val streamUrl = request.streamUrlOverride ?: channel.streamUrl
    val isLive = channel.contentType == ContentType.LIVE

    var showControls by remember { mutableStateOf(!isLive && !request.openOverlayOnStart) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(request.openOverlayOnStart) }
    var showCategoriesPane by remember { mutableStateOf(false) }
    var showTrackDialog by remember { mutableStateOf(false) }
    var showZapBanner by remember { mutableStateOf(false) }
    var zapBannerToken by remember { mutableIntStateOf(0) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    // Prevents a single OK/ENTER KeyDown->KeyUp press from closing/clicking right after opening/switching focus
    var blockNextConfirmKeyUp by remember { mutableStateOf(false) }

    // Bouquet state for dual-pane TV overlay
    var selectedBouquetId by remember(channel.sourceId, channel.contentType) {
        mutableStateOf(
            channel.categoryId.takeIf { id ->
                id.isNotBlank() && overlayCategories.any { it.categoryId == id }
            } ?: BOUQUET_ALL
        )
    }

    var channelFocusTrigger by remember { mutableIntStateOf(if (request.openOverlayOnStart) 1 else 0) }
    var categoryFocusTrigger by remember { mutableIntStateOf(0) }

    val playerFocusRequester = remember { FocusRequester() }
    val hudPlayFocusRequester = remember { FocusRequester() }

    val playerEngine: IptvPlayerEngine = remember(context) {
        AutoFailoverPlayerEngine(
            context = context,
            initialEngineMode = engineMode,
            initialDecoderPreference = decoderPreference
        )
    }
    val engineState by playerEngine.state.collectAsStateWithLifecycle()

    val isPlaying = engineState.isPlaying
    val isBuffering = engineState.isBuffering
    val playerError = engineState.errorMessage
    val durationMs = engineState.durationMs
    val positionMs = engineState.positionMs
    val videoResolution = engineState.resolutionLabel

    LaunchedEffect(engineMode) {
        playerEngine.setEngineMode(engineMode)
    }

    LaunchedEffect(decoderPreference) {
        playerEngine.setDecoderPreference(decoderPreference)
    }

    // Keep screen on while watching
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Lifecycle pause/resume + disposal
    DisposableEffect(lifecycleOwner, playerEngine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> playerEngine.pause()
                Lifecycle.Event.ON_RESUME -> if (isPlaying) playerEngine.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isLive && playerEngine.state.value.positionMs > 0L) {
                onSavePosition(channel.id, playerEngine.state.value.positionMs)
            }
            playerEngine.release()
        }
    }

    // Load stream through unified IptvPlayerEngine whenever channel/streamUrl or reloadTrigger changes
    LaunchedEffect(channel.id, streamUrl, isLive, reloadTrigger) {
        val profile = if (isLive) PlayerBufferProfile.LIVE else PlayerBufferProfile.VOD
        playerEngine.load(
            PlayerMediaRequest(
                url = streamUrl,
                isLive = isLive,
                startPositionMs = if (!isLive) channel.watchPositionMs else 0L,
                bufferProfile = profile
            )
        )
    }

    // Auto-hide quick zap banner after 3 seconds
    LaunchedEffect(zapBannerToken) {
        if (zapBannerToken > 0) {
            showZapBanner = true
            delay(3000L)
            showZapBanner = false
        }
    }

    // Poll progress & auto-hide controls
    LaunchedEffect(playerEngine, isPlaying, showControls, showChannelDrawer, showTrackDialog) {
        var idleTicks = 0
        while (true) {
            playerEngine.pollProgress()
            if (showControls && isPlaying && !showChannelDrawer && !showTrackDialog) {
                idleTicks++
                if (idleTicks >= 6) {
                    showControls = false
                }
            } else {
                idleTicks = 0
            }
            delay(1000L)
        }
    }

    val resizeMode = when (aspectMode % 3) {
        1 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
        2 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    }
    val aspectLabel = when (aspectMode % 3) {
        1 -> stringResource(R.string.aspect_fill)
        2 -> stringResource(R.string.aspect_zoom)
        else -> stringResource(R.string.aspect_fit)
    }

    val nowProgram = remember(epgForChannel) {
        val now = System.currentTimeMillis()
        epgForChannel.firstOrNull { now in it.startEpochMs..it.endEpochMs } ?: epgForChannel.firstOrNull()
    }

    // Build bouquets & overlay channels list
    val sourceChannels = remember(allOverlayChannels, request.zapQueue, channel) {
        when {
            allOverlayChannels.isNotEmpty() -> allOverlayChannels
            request.zapQueue.isNotEmpty() -> request.zapQueue
            else -> listOf(channel)
        }
    }

    val liveChannelRecord = remember(sourceChannels, channel) {
        sourceChannels.firstOrNull { it.id == channel.id } ?: channel
    }

    val favoriteBouquetTitle = stringResource(R.string.bouquet_favorite)
    val allBouquetTitle = stringResource(R.string.bouquet_all)
    val bouquets = remember(overlayCategories, favoriteBouquetTitle, allBouquetTitle) {
        buildList {
            add(BouquetItem(id = BOUQUET_FAVORITE, numberLabel = "01", title = favoriteBouquetTitle))
            add(BouquetItem(id = BOUQUET_ALL, numberLabel = "02", title = allBouquetTitle))
            overlayCategories.forEachIndexed { idx, cat ->
                add(
                    BouquetItem(
                        id = cat.categoryId,
                        numberLabel = "%02d".format(idx + 3),
                        title = cat.name
                    )
                )
            }
        }
    }

    val overlayChannels = remember(sourceChannels, selectedBouquetId) {
        when (selectedBouquetId) {
            BOUQUET_FAVORITE -> sourceChannels.filter { it.isFavorite }
            BOUQUET_ALL -> sourceChannels
            else -> {
                val filtered = sourceChannels.filter { it.categoryId == selectedBouquetId }
                filtered.ifEmpty { sourceChannels }
            }
        }
    }

    val zapQueue = remember(request.zapQueue, overlayChannels) {
        request.zapQueue.ifEmpty { overlayChannels }
    }
    val currentIdx = remember(zapQueue, channel.id) { zapQueue.indexOfFirst { it.id == channel.id } }

    BackHandler(enabled = showChannelDrawer) {
        showCategoriesPane = false
        showChannelDrawer = false
    }

    BackHandler(enabled = showControls && !showChannelDrawer) {
        showControls = false
    }

    fun openChannelOverlay() {
        selectedBouquetId = channel.categoryId.takeIf { id ->
            id.isNotBlank() && overlayCategories.any { it.categoryId == id }
        } ?: BOUQUET_ALL
        showControls = false
        showZapBanner = false
        showCategoriesPane = false
        showChannelDrawer = true
        channelFocusTrigger++
    }

    fun zapRelative(delta: Int): Boolean {
        if (!isLive || zapQueue.size <= 1) return false
        val base = if (currentIdx >= 0) currentIdx else 0
        val nextIdx = (base + delta + zapQueue.size) % zapQueue.size
        onSwitchChannel(zapQueue[nextIdx], zapQueue)
        zapBannerToken++
        return true
    }

    LaunchedEffect(showChannelDrawer, showControls, isScreenLocked, showTrackDialog) {
        if (showTrackDialog) return@LaunchedEffect
        if (!showChannelDrawer && (!showControls || isScreenLocked)) {
            repeat(2) {
                withFrameNanos { }
                if (runCatching { playerFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        } else if (showControls && !showChannelDrawer && !isScreenLocked) {
            repeat(2) {
                withFrameNanos { }
                if (runCatching { hudPlayFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (showTrackDialog) return@onPreviewKeyEvent false

                val code = keyEvent.nativeKeyEvent.keyCode

                // Swallow the matching KeyUp when an earlier KeyDown opened the overlay or shifted focus
                if (isConfirmKey(code) && keyEvent.type == KeyEventType.KeyUp && blockNextConfirmKeyUp) {
                    blockNextConfirmKeyUp = false
                    return@onPreviewKeyEvent true
                }

                // When the channel/bouquet overlay is open, let its inner list items handle DPAD keys
                if (showChannelDrawer) {
                    if (keyEvent.type == KeyEventType.KeyDown &&
                        (code == AndroidKeyEvent.KEYCODE_MENU || code == AndroidKeyEvent.KEYCODE_INFO)
                    ) {
                        showCategoriesPane = false
                        showChannelDrawer = false
                        showControls = true
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                if (keyEvent.type != KeyEventType.KeyDown) {
                    // Also swallow KeyUp for OK/ENTER when fullscreen live controls are hidden so nothing accidentally clicks
                    if (!showControls && isLive && isConfirmKey(code)) {
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                when {
                    isConfirmKey(code) -> {
                        if (isLive && !isScreenLocked && !showControls && sourceChannels.isNotEmpty()) {
                            blockNextConfirmKeyUp = true
                            openChannelOverlay()
                            true
                        } else if (!showControls) {
                            blockNextConfirmKeyUp = true
                            showControls = true
                            true
                        } else if (!isScreenLocked && !isLive) {
                            playerEngine.togglePlayPause()
                            true
                        } else {
                            false
                        }
                    }
                    code == AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (!showControls) {
                            showControls = true
                        } else if (!isScreenLocked) {
                            playerEngine.togglePlayPause()
                        }
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        playerEngine.play()
                        showControls = true
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        playerEngine.pause()
                        showControls = true
                        true
                    }
                    code == AndroidKeyEvent.KEYCODE_CHANNEL_UP || code == AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (isLive && !showControls && !isScreenLocked) {
                            zapRelative(-1)
                        } else if (!isLive && !showControls && sourceChannels.isNotEmpty()) {
                            openChannelOverlay()
                            true
                        } else {
                            false
                        }
                    }
                    code == AndroidKeyEvent.KEYCODE_CHANNEL_DOWN || code == AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (isLive && !showControls && !isScreenLocked) {
                            zapRelative(1)
                        } else if (!isLive && !showControls) {
                            showControls = true
                            true
                        } else {
                            false
                        }
                    }
                    code == AndroidKeyEvent.KEYCODE_MENU || code == AndroidKeyEvent.KEYCODE_INFO -> {
                        if (!showControls) {
                            showControls = true
                            true
                        } else false
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!isLive && !showControls) {
                            playerEngine.seekBy(10_000L)
                            showControls = true
                            true
                        } else if (isLive && !showControls) {
                            showControls = true
                            true
                        } else false
                    }
                    code == AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!isLive && !showControls) {
                            playerEngine.seekBy(-10_000L)
                            showControls = true
                            true
                        } else if (isLive && !showControls && !isScreenLocked && sourceChannels.isNotEmpty()) {
                            selectedBouquetId = channel.categoryId.takeIf { id ->
                                id.isNotBlank() && overlayCategories.any { it.categoryId == id }
                            } ?: BOUQUET_ALL
                            showChannelDrawer = true
                            showCategoriesPane = true
                            categoryFocusTrigger++
                            true
                        } else false
                    }
                    else -> false
                }
            }
            .focusRequester(playerFocusRequester)
            .focusable(enabled = !showChannelDrawer && !showTrackDialog && (!showControls || isScreenLocked))
            // Use pointerInput tap gestures so D-Pad OK KeyUp never triggers root tap dismissal
            .pointerInput(Unit) {
                detectTapGestures {
                    if (showChannelDrawer) {
                        showCategoriesPane = false
                        showChannelDrawer = false
                    } else {
                        showControls = !showControls
                    }
                }
            }
    ) {
        // Video Surface via Unified IptvPlayerEngine
        AndroidView(
            factory = { ctx -> playerEngine.createVideoView(ctx) },
            update = { view -> playerEngine.updateVideoView(view, resizeMode) },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering & Auto-Retry Indicator (debounced in engine; never displayed when playing or errored)
        if ((isBuffering || (engineState.isRetrying && !isPlaying)) && playerError == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    color = ElectricCyan,
                    modifier = Modifier.size(52.dp)
                )
                if (engineState.isRetrying && engineState.retryAttempt > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xCC070D1D),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = stringResource(R.string.reconnecting_format, engineState.retryAttempt, engineState.maxRetryAttempts),
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Brief Quick-Zap Banner when pressing UP / DOWN on TV Remote
        AnimatedVisibility(
            visible = showZapBanner && !showControls && !showChannelDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            val zapIndex = if (currentIdx >= 0) "%03d".format(currentIdx + 1) else "---"
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xD9070D1D),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = zapIndex,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = ElectricCyan
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    if (liveChannelRecord.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = liveChannelRecord.logoUrl,
                            contentDescription = liveChannelRecord.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 36.dp, height = 26.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White)
                                .padding(2.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column {
                        Text(
                            text = liveChannelRecord.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val programText = nowProgram?.title ?: liveChannelRecord.categoryName
                        if (programText.isNotBlank()) {
                            Text(
                                text = programText,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Error Recovery Overlay
        if (playerError != null) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = NavySurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, LockRose),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.stream_playback_error), style = MaterialTheme.typography.titleLarge, color = LockRose)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playerError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { playerEngine.retry() },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.retry_stream))
                        }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = NavySurfaceElevated)
                        ) {
                            Text(stringResource(R.string.back))
                        }
                    }
                }
            }
        }

        // Locked Controls Badge
        if (isScreenLocked && showControls) {
            Surface(
                onClick = { isScreenLocked = false },
                shape = RoundedCornerShape(14.dp),
                color = Color(0xCC08122E),
                border = BorderStroke(1.dp, ElectricCyan),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.unlock), tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.screen_locked_tap_unlock), color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Full HUD Controls
        AnimatedVisibility(
            visible = showControls && !isScreenLocked && !showChannelDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xBB050B1C),
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xCC050B1C)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                // Top Player Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                            .testTag("player_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                    }

                    if (liveChannelRecord.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = liveChannelRecord.logoUrl,
                            contentDescription = liveChannelRecord.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .padding(4.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = liveChannelRecord.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isLive) LiveEmerald else SeriesAmber
                            ) {
                                val badgeText = when {
                                    isLive -> stringResource(R.string.live_badge)
                                    liveChannelRecord.contentType == ContentType.MOVIE -> stringResource(R.string.movies)
                                    liveChannelRecord.contentType == ContentType.SERIES -> stringResource(R.string.series)
                                    else -> stringResource(R.string.live_tv)
                                }
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF050B1C),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (videoResolution.isNotBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = NavySurfaceElevated
                                ) {
                                    Text(
                                        text = videoResolution,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = NavySurfaceElevated
                            ) {
                                Text(
                                    text = engineState.engineLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (engineState.didFailoverToIjk) SeriesAmber else ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = NavySurfaceElevated
                            ) {
                                val decoderLabel = if (engineState.engineLabel.contains("IJK", ignoreCase = true)) {
                                    stringResource(if (engineState.isHardwareVideo) R.string.decoder_hw_mediacodec else R.string.decoder_sw_ffmpeg)
                                } else {
                                    engineState.decoderBadge
                                }
                                Text(
                                    text = decoderLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LiveEmerald,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val sub = request.episodeTitle ?: nowProgram?.title ?: liveChannelRecord.categoryName
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = { onToggleFavorite(liveChannelRecord) },
                        modifier = Modifier
                            .size(48.dp)
                            .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                    ) {
                        Icon(
                            imageVector = if (liveChannelRecord.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = stringResource(R.string.favorite),
                            tint = if (liveChannelRecord.isFavorite) LockRose else TextPrimary
                        )
                    }

                    if (onOpenScreenRecord != null) {
                        IconButton(
                            onClick = onOpenScreenRecord,
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                                .testTag("player_screen_record_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Videocam,
                                contentDescription = stringResource(R.string.screen_recording_title),
                                tint = if (isRecording) LockRose else TextPrimary
                            )
                        }
                    }

                    if (sourceChannels.isNotEmpty()) {
                        IconButton(
                            onClick = { openChannelOverlay() },
                            modifier = Modifier
                                .size(48.dp)
                                .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                                .testTag("player_channel_list_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.channels_list), tint = ElectricCyan)
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (isLive && zapQueue.size > 1) {
                        IconButton(
                            onClick = { zapRelative(-1) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.previous_channel), tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { playerEngine.seekBy(-10_000L) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = stringResource(R.string.back_10s), tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    }

                    IconButton(
                        onClick = { playerEngine.togglePlayPause() },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(BroadcastBlue.copy(alpha = 0.88f))
                            .focusRequester(hudPlayFocusRequester)
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                            tint = TextPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    if (isLive && zapQueue.size > 1) {
                        IconButton(
                            onClick = { zapRelative(1) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.next_channel), tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { playerEngine.seekBy(10_000L) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.Forward10, contentDescription = stringResource(R.string.forward_10s), tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    }
                }

                // Bottom Bar (Seekbar + Utility Buttons)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    if (!isLive && durationMs > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(formatDuration(positionMs), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { playerEngine.seekTo(it.toLong()) },
                                valueRange = 0f..durationMs.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricCyan,
                                    activeTrackColor = ElectricCyan,
                                    inactiveTrackColor = NavySurfaceElevated
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(formatDuration(durationMs), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { onAspectModeChange((aspectMode + 1) % 3) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xAA0E1D45),
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.AspectRatio, contentDescription = stringResource(R.string.aspect_ratio), tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(aspectLabel, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }

                            Surface(
                                onClick = { showTrackDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xAA0E1D45),
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier
                                    .tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                                    .testTag("player_tracks_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Audiotrack, contentDescription = stringResource(R.string.audio_and_subtitles_desc), tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.audio_subtitles_button), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }

                            Surface(
                                onClick = { reloadTrigger++ },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xAA0E1D45),
                                border = BorderStroke(1.dp, NavyBorder),
                                modifier = Modifier.tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.reload), tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.reload), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }

                        IconButton(
                            onClick = { isScreenLocked = true },
                            modifier = Modifier.tvFocusHighlight(CircleShape, ElectricCyan)
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.lock_controls), tint = TextPrimary)
                        }
                    }
                }
            }
        }

        // Classic Dual-Pane Left TV Channel & Bouquet Overlay
        AnimatedVisibility(
            visible = showChannelDrawer,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            TvDualChannelOverlay(
                bouquets = bouquets,
                selectedBouquetId = selectedBouquetId,
                channels = overlayChannels,
                currentChannelId = channel.id,
                showCategoriesPane = showCategoriesPane,
                channelFocusTrigger = channelFocusTrigger,
                categoryFocusTrigger = categoryFocusTrigger,
                onBeforeConfirmFocusShift = { blockNextConfirmKeyUp = true },
                onExpandCategories = {
                    showCategoriesPane = true
                    categoryFocusTrigger++
                },
                onCollapseCategories = {
                    showCategoriesPane = false
                    channelFocusTrigger++
                },
                onMoveFocusToChannels = {
                    channelFocusTrigger++
                },
                onSelectBouquet = { bouquetId ->
                    selectedBouquetId = bouquetId
                    channelFocusTrigger++
                },
                onSelectChannel = { selected ->
                    blockNextConfirmKeyUp = true
                    if (selected.id != channel.id) {
                        onSwitchChannel(selected, overlayChannels)
                    }
                    showCategoriesPane = false
                    showChannelDrawer = false
                }
            )
        }

        if (showTrackDialog) {
            TrackSelectionDialog(
                state = engineState,
                onSelectAudio = { playerEngine.selectAudioTrack(it) },
                onSelectSubtitle = { playerEngine.selectSubtitleTrack(it) },
                onSelectDecoderPreference = { pref ->
                    onDecoderPreferenceChange(pref)
                    playerEngine.setDecoderPreference(pref)
                },
                onSelectEngineMode = { mode ->
                    onEngineModeChange(mode)
                    playerEngine.setEngineMode(mode)
                },
                onDismiss = { showTrackDialog = false }
            )
        }
    }
}

@Composable
private fun TvDualChannelOverlay(
    bouquets: List<BouquetItem>,
    selectedBouquetId: String,
    channels: List<ChannelEntity>,
    currentChannelId: String,
    showCategoriesPane: Boolean,
    channelFocusTrigger: Int,
    categoryFocusTrigger: Int,
    onBeforeConfirmFocusShift: () -> Unit,
    onExpandCategories: () -> Unit,
    onCollapseCategories: () -> Unit,
    onMoveFocusToChannels: () -> Unit,
    onSelectBouquet: (String) -> Unit,
    onSelectChannel: (ChannelEntity) -> Unit
) {
    val categoryListState = rememberLazyListState()
    val channelListState = rememberLazyListState()
    val targetCategoryFocusRequester = remember { FocusRequester() }
    val targetChannelFocusRequester = remember { FocusRequester() }

    val selectedBouquetIndex = remember(bouquets, selectedBouquetId) {
        bouquets.indexOfFirst { it.id == selectedBouquetId }.coerceAtLeast(0)
    }
    val targetChannelIndex = remember(channels, currentChannelId) {
        val current = channels.indexOfFirst { it.id == currentChannelId }
        if (current >= 0) current else 0
    }

    val emptyStateFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showCategoriesPane, categoryFocusTrigger) {
        if (showCategoriesPane && bouquets.isNotEmpty()) {
            categoryListState.scrollToItem(selectedBouquetIndex)
            repeat(2) {
                withFrameNanos { }
                if (runCatching { targetCategoryFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
    }

    LaunchedEffect(channelFocusTrigger, channels.isEmpty()) {
        if (channels.isNotEmpty()) {
            channelListState.scrollToItem(targetChannelIndex)
            repeat(2) {
                withFrameNanos { }
                if (runCatching { targetChannelFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        } else {
            repeat(2) {
                withFrameNanos { }
                if (runCatching { emptyStateFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val compactMode = maxWidth < 520.dp
        val categoryWidth = if (compactMode) 168.dp else 210.dp
        val channelWidth = if (compactMode) 216.dp else 286.dp

        Row(
            modifier = Modifier
                .fillMaxHeight()
                .background(Color(0xDC070C18))
                .testTag("tv_channel_overlay")
        ) {
            // Left Pane: Bouquets / Categories
            AnimatedVisibility(
                visible = showCategoriesPane,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
            ) {
                Row(modifier = Modifier.fillMaxHeight()) {
                    LazyColumn(
                        state = categoryListState,
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .width(categoryWidth)
                            .fillMaxHeight()
                            .testTag("tv_bouquet_list")
                    ) {
                        itemsIndexed(bouquets, key = { _, item -> item.id }) { index, item ->
                            val isSelected = item.id == selectedBouquetId
                            var isFocused by remember { mutableStateOf(false) }

                            val rowBg = when {
                                isFocused -> BroadcastBlue.copy(alpha = 0.90f)
                                isSelected -> Color.White.copy(alpha = 0.14f)
                                else -> Color.Transparent
                            }

                            val baseModifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .then(
                                    if (index == selectedBouquetIndex) {
                                        Modifier.focusRequester(targetCategoryFocusRequester)
                                    } else Modifier
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    val code = keyEvent.nativeKeyEvent.keyCode
                                    when {
                                        code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            if (keyEvent.type == KeyEventType.KeyDown) {
                                                onMoveFocusToChannels()
                                            }
                                            true
                                        }
                                        isConfirmKey(code) -> {
                                            if (keyEvent.type == KeyEventType.KeyDown) {
                                                onBeforeConfirmFocusShift()
                                                onSelectBouquet(item.id)
                                            }
                                            true
                                        }
                                        code == AndroidKeyEvent.KEYCODE_DPAD_LEFT -> true
                                        else -> false
                                    }
                                }
                                // pointerInput only handles touch/mouse taps, keeping D-Pad KeyUp under strict control
                                .pointerInput(item.id) {
                                    detectTapGestures { onSelectBouquet(item.id) }
                                }
                                .focusable()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = baseModifier
                                    .background(rowBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = item.numberLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isFocused || isSelected) ElectricCyan else TextSecondary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isFocused || isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    VerticalDivider(
                        thickness = 1.dp,
                        color = Color.White.copy(alpha = 0.16f)
                    )
                }
            }

            // Right Pane: Channels List (001 + White Logo + Channel Name)
            Column(
                modifier = Modifier
                    .width(channelWidth)
                    .fillMaxHeight()
                    .testTag("tv_channel_list")
            ) {
                val activeBouquetTitle = bouquets.firstOrNull { it.id == selectedBouquetId }?.title
                    ?: stringResource(R.string.channels_list)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x55000000))
                        // Use pointerInput so D-Pad UP at channel 001 never leaves the channel list onto this header
                        .pointerInput(showCategoriesPane) {
                            detectTapGestures {
                                if (showCategoriesPane) onCollapseCategories() else onExpandCategories()
                            }
                        }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.categories),
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = activeBouquetTitle,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ElectricCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = stringResource(if (showCategoriesPane) R.string.bouquets_hide else R.string.bouquets_show),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                if (channels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(16.dp)
                            .focusRequester(emptyStateFocusRequester)
                            .onPreviewKeyEvent { keyEvent ->
                                val code = keyEvent.nativeKeyEvent.keyCode
                                when (code) {
                                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                        if (keyEvent.type == KeyEventType.KeyDown) onExpandCategories()
                                        true
                                    }
                                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> true
                                    else -> false
                                }
                            }
                            .focusable(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.no_channels_in_bouquet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        state = channelListState,
                        contentPadding = PaddingValues(vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        itemsIndexed(channels, key = { _, item -> item.id }) { index, item ->
                            val isCurrent = item.id == currentChannelId
                            var isFocused by remember { mutableStateOf(false) }
                            val channelNum = "%03d".format(index + 1)

                            val rowBg = when {
                                isFocused -> BroadcastBlue.copy(alpha = 0.90f)
                                isCurrent -> Color.White.copy(alpha = 0.14f)
                                else -> Color.Transparent
                            }

                            val itemModifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .then(
                                    if (index == targetChannelIndex) {
                                        Modifier.focusRequester(targetChannelFocusRequester)
                                    } else Modifier
                                )
                                .onFocusChanged { isFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    val code = keyEvent.nativeKeyEvent.keyCode
                                    when {
                                        code == AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                            if (keyEvent.type == KeyEventType.KeyDown) {
                                                onExpandCategories()
                                            }
                                            true
                                        }
                                        code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            if (showCategoriesPane && keyEvent.type == KeyEventType.KeyDown) {
                                                onCollapseCategories()
                                            }
                                            true
                                        }
                                        isConfirmKey(code) -> {
                                            if (keyEvent.type == KeyEventType.KeyDown) {
                                                onSelectChannel(item)
                                            }
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .pointerInput(item.id) {
                                    detectTapGestures { onSelectChannel(item) }
                                }
                                .focusable()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = itemModifier
                                    .background(rowBg)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = channelNum,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isFocused || isCurrent) ElectricCyan else TextSecondary,
                                    modifier = Modifier.width(38.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = 36.dp, height = 26.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (item.logoUrl.isNotBlank()) Color.White else NavySurfaceElevated)
                                ) {
                                    if (item.logoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = item.logoUrl,
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.LiveTv,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isFocused || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 15.sp
                                    ),
                                    color = if (isFocused) Color.White else if (isCurrent) ElectricCyan else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            VerticalDivider(
                thickness = 1.dp,
                color = Color.White.copy(alpha = 0.14f)
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) "%d:%02d:%02d".format(hrs, mins, secs) else "%02d:%02d".format(mins, secs)
}
