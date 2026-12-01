package com.example.ui.screens

import android.app.Activity
import android.view.KeyEvent as AndroidKeyEvent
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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.EpgProgramEntity
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.SeriesAmber
import com.example.ui.theme.TextMuted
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

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    request: PlayerLaunchRequest,
    epgForChannel: List<EpgProgramEntity>,
    overlayCategories: List<CategoryEntity> = emptyList(),
    allOverlayChannels: List<ChannelEntity> = emptyList(),
    aspectMode: Int,
    onAspectModeChange: (Int) -> Unit,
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

    var showControls by remember { mutableStateOf(!isLive) }
    var isScreenLocked by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showCategoriesPane by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var videoResolution by remember { mutableStateOf("") }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    // Bouquet state for dual-pane TV overlay
    var selectedBouquetId by remember(channel.sourceId, channel.contentType) {
        mutableStateOf(
            channel.categoryId.takeIf { id ->
                id.isNotBlank() && overlayCategories.any { it.categoryId == id }
            } ?: BOUQUET_ALL
        )
    }

    var channelFocusTrigger by remember { mutableIntStateOf(0) }
    var categoryFocusTrigger by remember { mutableIntStateOf(0) }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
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
    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_RESUME -> if (isPlaying) exoPlayer.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isLive && exoPlayer.currentPosition > 0L) {
                onSavePosition(channel.id, exoPlayer.currentPosition)
            }
            exoPlayer.release()
        }
    }

    // Load MediaItem whenever streamUrl or reloadTrigger changes
    LaunchedEffect(streamUrl, reloadTrigger) {
        playerError = null
        isBuffering = true
        if (streamUrl.isBlank()) {
            isBuffering = false
            playerError = "Stream URL is empty for this channel."
            return@LaunchedEffect
        }
        val mediaItem = MediaItem.fromUri(streamUrl)
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        if (!isLive && channel.watchPositionMs > 5000L) {
            exoPlayer.seekTo(channel.watchPositionMs)
        }
        exoPlayer.playWhenReady = true
    }

    // Listen to ExoPlayer state
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoResolution = "${videoSize.width}x${videoSize.height}"
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Unable to play stream. Check connection or stream format (.m3u8 / .ts)."
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // Poll progress & auto-hide controls
    LaunchedEffect(exoPlayer, isPlaying, showControls, showChannelDrawer) {
        var idleTicks = 0
        while (true) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (showControls && isPlaying && !showChannelDrawer) {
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
        1 -> "FILL"
        2 -> "ZOOM"
        else -> "FIT"
    }

    val nowProgram = remember(epgForChannel) {
        val now = System.currentTimeMillis()
        epgForChannel.firstOrNull { now in it.startEpochMs..it.endEpochMs } ?: epgForChannel.firstOrNull()
    }

    // Build bouquets & overlay channels list
    val sourceChannels = remember(allOverlayChannels, request.zapQueue) {
        if (allOverlayChannels.isNotEmpty()) allOverlayChannels else request.zapQueue
    }

    val liveChannelRecord = remember(sourceChannels, channel) {
        sourceChannels.firstOrNull { it.id == channel.id } ?: channel
    }

    val bouquets = remember(overlayCategories) {
        buildList {
            add(BouquetItem(id = BOUQUET_FAVORITE, numberLabel = "01", title = "Favorite"))
            add(BouquetItem(id = BOUQUET_ALL, numberLabel = "02", title = "All Channels"))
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

    fun openChannelOverlay() {
        selectedBouquetId = channel.categoryId.takeIf { id ->
            id.isNotBlank() && overlayCategories.any { it.categoryId == id }
        } ?: BOUQUET_ALL
        showControls = false
        showCategoriesPane = false
        showChannelDrawer = true
        channelFocusTrigger++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val code = keyEvent.nativeKeyEvent.keyCode

                // When the dual/single channel overlay is open, let its inner list items handle DPAD navigation
                if (showChannelDrawer) {
                    if (code == AndroidKeyEvent.KEYCODE_MENU || code == AndroidKeyEvent.KEYCODE_INFO) {
                        showCategoriesPane = false
                        showChannelDrawer = false
                        showControls = true
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }

                when (code) {
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                    AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (isLive && !isScreenLocked && !showControls && sourceChannels.isNotEmpty()) {
                            openChannelOverlay()
                            true
                        } else if (!showControls) {
                            showControls = true
                            true
                        } else if (!isScreenLocked) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (!showControls) {
                            showControls = true
                        } else if (!isScreenLocked) {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                        exoPlayer.play()
                        showControls = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                        exoPlayer.pause()
                        showControls = true
                        true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        if (isLive && currentIdx > 0) {
                            onSwitchChannel(zapQueue[currentIdx - 1], zapQueue)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        if (isLive && currentIdx >= 0 && currentIdx < zapQueue.lastIndex) {
                            onSwitchChannel(zapQueue[currentIdx + 1], zapQueue)
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_UP -> {
                        if (!showControls && sourceChannels.isNotEmpty()) {
                            openChannelOverlay()
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_DOWN,
                    AndroidKeyEvent.KEYCODE_MENU,
                    AndroidKeyEvent.KEYCODE_INFO -> {
                        if (!showControls) {
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!isLive && !showControls) {
                            exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                            showControls = true
                            true
                        } else false
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!isLive && !showControls) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            showControls = true
                            true
                        } else if (isLive && !showControls && !isScreenLocked && sourceChannels.isNotEmpty()) {
                            // Pressing LEFT during fullscreen playback opens both channels + bouquets immediately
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
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (showChannelDrawer) {
                    showCategoriesPane = false
                    showChannelDrawer = false
                } else {
                    showControls = !showControls
                }
            }
    ) {
        // Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    this.resizeMode = resizeMode
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Buffering Indicator
        if (isBuffering && playerError == null) {
            CircularProgressIndicator(
                color = ElectricCyan,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
            )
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
                    Text("Stream Playback Error", style = MaterialTheme.typography.titleLarge, color = LockRose)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = playerError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { reloadTrigger++ },
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Stream")
                        }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = NavySurfaceElevated)
                        ) {
                            Text("Back")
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
                    Icon(Icons.Filled.Lock, contentDescription = "Unlock", tint = ElectricCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Screen Locked • Tap to Unlock", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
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
                        modifier = Modifier.testTag("player_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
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
                                Text(
                                    text = if (isLive) "LIVE" else liveChannelRecord.contentType,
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

                    IconButton(onClick = { onToggleFavorite(liveChannelRecord) }) {
                        Icon(
                            imageVector = if (liveChannelRecord.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (liveChannelRecord.isFavorite) LockRose else TextPrimary
                        )
                    }

                    if (sourceChannels.isNotEmpty()) {
                        IconButton(
                            onClick = { openChannelOverlay() },
                            modifier = Modifier.testTag("player_channel_list_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Channels", tint = ElectricCyan)
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (isLive && currentIdx > 0) {
                        IconButton(
                            onClick = { onSwitchChannel(zapQueue[currentIdx - 1], zapQueue) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous Channel", tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.Replay10, contentDescription = "Back 10s", tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(BroadcastBlue.copy(alpha = 0.88f))
                            .testTag("player_play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = TextPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    if (isLive && currentIdx >= 0 && currentIdx < zapQueue.lastIndex) {
                        IconButton(
                            onClick = { onSwitchChannel(zapQueue[currentIdx + 1], zapQueue) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next Channel", tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    } else if (!isLive) {
                        IconButton(
                            onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color(0x8808122E))
                        ) {
                            Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = TextPrimary, modifier = Modifier.size(30.dp))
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
                                onValueChange = { exoPlayer.seekTo(it.toLong()) },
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
                                border = BorderStroke(1.dp, NavyBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect Ratio", tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(aspectLabel, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }

                            Surface(
                                onClick = { reloadTrigger++ },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xAA0E1D45),
                                border = BorderStroke(1.dp, NavyBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Reload", tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reload", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }

                        IconButton(onClick = { isScreenLocked = true }) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "Lock Controls", tint = TextPrimary)
                        }
                    }
                }
            }
        }

        // Classic Dual-Pane Left TV Channel & Bouquet Overlay (OK -> Channels, Left -> Bouquets, Select Channel -> Hide Both)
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
                    onSwitchChannel(selected, overlayChannels)
                    showCategoriesPane = false
                    showChannelDrawer = false
                }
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

    LaunchedEffect(showCategoriesPane, categoryFocusTrigger) {
        if (showCategoriesPane && bouquets.isNotEmpty()) {
            categoryListState.scrollToItem(selectedBouquetIndex)
            withFrameNanos { }
            runCatching { targetCategoryFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(channelFocusTrigger) {
        if (channels.isNotEmpty()) {
            channelListState.scrollToItem(targetChannelIndex)
            withFrameNanos { }
            runCatching { targetChannelFocusRequester.requestFocus() }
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
            // Left Pane: Bouquets / Categories (slides in when user presses LEFT)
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
                                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (keyEvent.nativeKeyEvent.keyCode) {
                                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            onMoveFocusToChannels()
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                                        AndroidKeyEvent.KEYCODE_ENTER -> {
                                            onSelectBouquet(item.id)
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> true
                                        else -> false
                                    }
                                }
                                .clickable { onSelectBouquet(item.id) }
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
                // Touch-friendly compact header row (shows current bouquet & lets touch users tap Categories too)
                val activeBouquetTitle = bouquets.firstOrNull { it.id == selectedBouquetId }?.title ?: "Channels"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0x55000000))
                        .clickable {
                            if (showCategoriesPane) onCollapseCategories() else onExpandCategories()
                        }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Categories",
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
                        text = if (showCategoriesPane) "▶ Hide" else "◀ Bouquets",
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
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No channels in this bouquet.\nPress ◀ Left to switch bouquet.",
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
                                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    when (keyEvent.nativeKeyEvent.keyCode) {
                                        AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                                            onExpandCategories()
                                            true
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                                            if (showCategoriesPane) {
                                                onCollapseCategories()
                                                true
                                            } else false
                                        }
                                        AndroidKeyEvent.KEYCODE_DPAD_CENTER,
                                        AndroidKeyEvent.KEYCODE_ENTER -> {
                                            onSelectChannel(item)
                                            true
                                        }
                                        else -> false
                                    }
                                }
                                .clickable { onSelectChannel(item) }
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
