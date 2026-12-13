package com.example.ui.screens

import android.app.Activity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.player.BufferingStateController
import com.example.player.DecoderPreference
import com.example.player.PlaybackDataSourceFactory
import com.example.player.PlayerBufferProfile
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.BroadcastBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.LockRose
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun MultiScreenPlayerScreen(
    categories: List<CategoryEntity>,
    liveChannels: List<ChannelEntity>,
    isRecording: Boolean,
    onBack: () -> Unit,
    onOpenFullscreen: (ChannelEntity, List<ChannelEntity>) -> Unit,
    onOpenScreenRecord: () -> Unit,
    onOpenAddSource: () -> Unit
) {
    val context = LocalContext.current

    val slots = remember {
        mutableStateListOf<ChannelEntity?>(null, null, null, null)
    }
    // Pre-populate up to 4 live channels on first open if slots are all empty
    LaunchedEffect(liveChannels) {
        if (slots.all { it == null } && liveChannels.isNotEmpty()) {
            val initial = liveChannels.take(4)
            initial.forEachIndexed { idx, ch -> slots[idx] = ch }
        }
    }

    var activeAudioSlot by remember { mutableIntStateOf(0) }
    var pickerSlotIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = true) {
        if (pickerSlotIndex != null) {
            pickerSlotIndex = null
        } else {
            onBack()
        }
    }

    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Top Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                        .testTag("multi_screen_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = TextPrimary)
                }
                Icon(Icons.Filled.GridView, contentDescription = null, tint = ElectricCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.multi_screen_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = NavySurface,
                    border = BorderStroke(1.dp, NavyBorder)
                ) {
                    Text(
                        text = stringResource(R.string.quad_audio_active_screen, activeAudioSlot + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onOpenScreenRecord,
                    modifier = Modifier
                        .size(48.dp)
                        .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.28f)
                        .testTag("multi_screen_record_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.screen_recording_title),
                        tint = if (isRecording) LockRose else TextPrimary
                    )
                }
            }

            if (liveChannels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GridView,
                            contentDescription = null,
                            tint = ElectricCyan.copy(alpha = 0.7f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.quad_no_live_channels),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.quad_no_live_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onOpenAddSource,
                            colors = ButtonDefaults.buttonColors(containerColor = BroadcastBlue)
                        ) {
                            Text(stringResource(R.string.add_playlist_source))
                        }
                    }
                }
            } else {
                // 2x2 Quad Grid
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuadScreenPane(
                            slotIndex = 0,
                            channel = slots[0],
                            isAudioActive = activeAudioSlot == 0,
                            onActivateAudio = { activeAudioSlot = 0 },
                            onPickChannel = { pickerSlotIndex = 0 },
                            onClearSlot = { slots[0] = null },
                            onFullscreen = { ch -> onOpenFullscreen(ch, liveChannels) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        QuadScreenPane(
                            slotIndex = 1,
                            channel = slots[1],
                            isAudioActive = activeAudioSlot == 1,
                            onActivateAudio = { activeAudioSlot = 1 },
                            onPickChannel = { pickerSlotIndex = 1 },
                            onClearSlot = { slots[1] = null },
                            onFullscreen = { ch -> onOpenFullscreen(ch, liveChannels) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuadScreenPane(
                            slotIndex = 2,
                            channel = slots[2],
                            isAudioActive = activeAudioSlot == 2,
                            onActivateAudio = { activeAudioSlot = 2 },
                            onPickChannel = { pickerSlotIndex = 2 },
                            onClearSlot = { slots[2] = null },
                            onFullscreen = { ch -> onOpenFullscreen(ch, liveChannels) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        QuadScreenPane(
                            slotIndex = 3,
                            channel = slots[3],
                            isAudioActive = activeAudioSlot == 3,
                            onActivateAudio = { activeAudioSlot = 3 },
                            onPickChannel = { pickerSlotIndex = 3 },
                            onClearSlot = { slots[3] = null },
                            onFullscreen = { ch -> onOpenFullscreen(ch, liveChannels) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        val targetSlot = pickerSlotIndex
        if (targetSlot != null) {
            QuadChannelPickerOverlay(
                slotIndex = targetSlot,
                categories = categories,
                channels = liveChannels,
                currentChannel = slots[targetSlot],
                onSelectChannel = { chosen ->
                    slots[targetSlot] = chosen
                    activeAudioSlot = targetSlot
                    pickerSlotIndex = null
                },
                onDismiss = { pickerSlotIndex = null }
            )
        }
    }
}

private data class QuadSlotUiState(
    val channelId: String? = null,
    val isBuffering: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
private class QuadSlotPlayerController(
    context: android.content.Context
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeChannelId: String? = null
    private var activeStreamUrl: String = ""
    private var activeSessionId: Long = 0L
    private var retryCount: Int = 0
    private var isConfiguringMedia: Boolean = false
    private var progressWatchdogJob: Job? = null

    private val _uiState = MutableStateFlow(QuadSlotUiState())
    val uiState: StateFlow<QuadSlotUiState> = _uiState.asStateFlow()

    private val bufferingController = BufferingStateController(scope = scope) { visible ->
        val expectedChannelId = activeChannelId
        _uiState.update {
            it.copy(isBuffering = visible && expectedChannelId != null && it.errorMessage == null)
        }
    }

    val exoPlayer: ExoPlayer = run {
        val dataSourceFactory = PlaybackDataSourceFactory.createDataSourceFactory(appContext)
        val loadControl = PlaybackDataSourceFactory.createLoadControl(PlayerBufferProfile.QUAD)
        val renderersFactory = PlaybackDataSourceFactory.createRenderersFactory(
            context = appContext,
            preference = DecoderPreference.HARDWARE_FIRST
        )

        ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(appContext)
                    .setDataSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(2))
            )
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val session = activeSessionId
            when (playbackState) {
                Player.STATE_READY -> {
                    retryCount = 0
                    bufferingController.onPlaybackReady(session)
                    _uiState.update { it.copy(isBuffering = false, errorMessage = null) }
                }
                Player.STATE_BUFFERING -> {
                    if (activeStreamUrl.isNotBlank() && exoPlayer.playWhenReady) {
                        bufferingController.onBufferingStarted(session, exoPlayer.currentPosition)
                    }
                }
                Player.STATE_IDLE,
                Player.STATE_ENDED -> {
                    if (!isConfiguringMedia) {
                        bufferingController.stopAndClear(invalidateSession = false)
                    }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                bufferingController.onPlaybackReady(activeSessionId)
                _uiState.update { it.copy(isBuffering = false, errorMessage = null) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                isConfiguringMedia = true
                try {
                    exoPlayer.playWhenReady = true
                    exoPlayer.seekToDefaultPosition()
                    exoPlayer.prepare()
                } finally {
                    isConfiguringMedia = false
                }
                return
            }
            if (retryCount < 2 && activeStreamUrl.isNotBlank()) {
                retryCount++
                isConfiguringMedia = true
                try {
                    exoPlayer.playWhenReady = true
                    exoPlayer.prepare()
                } finally {
                    isConfiguringMedia = false
                }
                if (exoPlayer.playbackState == Player.STATE_BUFFERING) {
                    bufferingController.onBufferingStarted(activeSessionId, exoPlayer.currentPosition)
                }
            } else {
                bufferingController.stopAndClear(invalidateSession = true)
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = appContext.getString(R.string.quad_stream_unavailable)
                    )
                }
            }
        }
    }

    init {
        exoPlayer.addListener(listener)
        progressWatchdogJob = scope.launch {
            while (isActive) {
                if (activeStreamUrl.isNotBlank()) {
                    val activelyPlaying = exoPlayer.isPlaying || exoPlayer.playbackState == Player.STATE_READY
                    val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    bufferingController.onPlaybackProgress(
                        isActuallyPlaying = activelyPlaying,
                        currentPositionMs = pos,
                        checkPositionAdvancement = false,
                        sessionId = activeSessionId
                    )
                }
                delay(1_000L)
            }
        }
    }

    fun setAudioActive(isAudioActive: Boolean) {
        exoPlayer.volume = if (isAudioActive) 1f else 0f
    }

    fun setChannel(channel: ChannelEntity?) {
        retryCount = 0
        val url = channel?.streamUrl.orEmpty()
        activeChannelId = channel?.id
        activeStreamUrl = url

        if (channel == null || url.isBlank()) {
            activeSessionId = bufferingController.startSession(initialBuffering = false)
            bufferingController.stopAndClear(invalidateSession = true)
            _uiState.value = QuadSlotUiState(
                channelId = channel?.id,
                isBuffering = false,
                errorMessage = null
            )
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
        } else {
            activeSessionId = bufferingController.startSession(initialBuffering = false)
            _uiState.value = QuadSlotUiState(
                channelId = channel.id,
                isBuffering = false,
                errorMessage = null
            )
            isConfiguringMedia = true
            try {
                exoPlayer.setMediaItem(
                    MediaItem.Builder()
                        .setUri(url)
                        .setLiveConfiguration(
                            MediaItem.LiveConfiguration.Builder()
                                .setTargetOffsetMs(2_500)
                                .setMinOffsetMs(1_000)
                                .setMaxOffsetMs(8_000)
                                .build()
                        )
                        .build()
                )
                exoPlayer.playWhenReady = true
                exoPlayer.prepare()
            } finally {
                isConfiguringMedia = false
            }
            when (exoPlayer.playbackState) {
                Player.STATE_BUFFERING -> if (exoPlayer.playWhenReady) {
                    bufferingController.onBufferingStarted(activeSessionId, exoPlayer.currentPosition)
                }
                Player.STATE_READY -> bufferingController.onPlaybackReady(activeSessionId)
                else -> Unit
            }
        }
    }

    fun onLifecyclePause() {
        exoPlayer.pause()
        bufferingController.stopAndClear(invalidateSession = false)
    }

    fun onLifecycleResume() {
        if (activeStreamUrl.isNotBlank()) {
            exoPlayer.play()
        }
    }

    fun release() {
        progressWatchdogJob?.cancel()
        bufferingController.stopAndClear(invalidateSession = true)
        scope.cancel()
        exoPlayer.removeListener(listener)
        exoPlayer.release()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun QuadScreenPane(
    slotIndex: Int,
    channel: ChannelEntity?,
    isAudioActive: Boolean,
    onActivateAudio: () -> Unit,
    onPickChannel: () -> Unit,
    onClearSlot: () -> Unit,
    onFullscreen: (ChannelEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val slotController = remember(slotIndex, context) {
        QuadSlotPlayerController(context)
    }
    val slotUiState by slotController.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(isAudioActive, slotController) {
        slotController.setAudioActive(isAudioActive)
    }

    LaunchedEffect(channel?.id, channel?.streamUrl, slotController) {
        slotController.setChannel(channel)
    }

    DisposableEffect(slotController) {
        onDispose {
            slotController.release()
        }
    }

    DisposableEffect(lifecycleOwner, slotController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> slotController.onLifecyclePause()
                Lifecycle.Event.ON_RESUME -> slotController.onLifecycleResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = NavySurface,
        border = BorderStroke(
            width = if (isAudioActive && channel != null) 2.dp else 1.dp,
            color = if (isAudioActive && channel != null) ElectricCyan else NavyBorder
        ),
        modifier = modifier
            .tvFocusHighlight(RoundedCornerShape(14.dp), ElectricCyan, scaleOnFocus = 1.01f)
            .clickable {
                if (channel == null) {
                    onPickChannel()
                } else if (!isAudioActive) {
                    onActivateAudio()
                } else {
                    onPickChannel()
                }
            }
            .testTag("quad_slot_$slotIndex")
    ) {
        if (channel == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(12.dp)) {
                    Icon(
                        imageVector = Icons.Filled.AddCircleOutline,
                        contentDescription = stringResource(R.string.quad_add_channel_desc),
                        tint = ElectricCyan,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.quad_add_channel_slot, slotIndex + 1),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val showSlotBuffering = slotUiState.isBuffering &&
                slotUiState.channelId == channel.id &&
                slotUiState.errorMessage == null
            val slotError = slotUiState.errorMessage?.takeIf { slotUiState.channelId == channel.id }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(R.layout.quad_player_view, null, false) as PlayerView).apply {
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            isFocusable = false
                            isFocusableInTouchMode = false
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            player = slotController.exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== slotController.exoPlayer) {
                            view.player = slotController.exoPlayer
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (showSlotBuffering) {
                    CircularProgressIndicator(
                        color = ElectricCyan,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                }

                if (slotError != null) {
                    Surface(
                        color = Color(0xCC060C1A),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = slotError,
                            style = MaterialTheme.typography.labelSmall,
                            color = LockRose,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Top channel badge + audio icon
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .background(Color(0x99040917))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isAudioActive) LiveEmerald else TextMuted)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${slotIndex + 1}. ${channel.name}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onActivateAudio,
                        modifier = Modifier
                            .size(34.dp)
                            .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.26f)
                    ) {
                        Icon(
                            imageVector = if (isAudioActive) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = stringResource(if (isAudioActive) R.string.quad_audio_active_desc else R.string.quad_unmute_screen_desc),
                            tint = if (isAudioActive) ElectricCyan else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onPickChannel,
                        modifier = Modifier
                            .size(34.dp)
                            .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.26f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SwapHoriz,
                            contentDescription = stringResource(R.string.quad_change_channel_desc),
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = { onFullscreen(channel) },
                        modifier = Modifier
                            .size(34.dp)
                            .tvFocusHighlight(CircleShape, ElectricCyan, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.26f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = stringResource(R.string.quad_fullscreen_desc),
                            tint = ElectricCyan,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(
                        onClick = onClearSlot,
                        modifier = Modifier
                            .size(34.dp)
                            .tvFocusHighlight(CircleShape, LockRose, scaleOnFocus = 1.14f, fillOnFocusAlpha = 0.26f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.quad_clear_screen_desc),
                            tint = LockRose,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuadChannelPickerOverlay(
    slotIndex: Int,
    categories: List<CategoryEntity>,
    channels: List<ChannelEntity>,
    currentChannel: ChannelEntity?,
    onSelectChannel: (ChannelEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategoryId by remember {
        mutableStateOf<String?>(currentChannel?.categoryId?.takeIf { it.isNotBlank() })
    }

    val filteredChannels = remember(channels, selectedCategoryId) {
        if (selectedCategoryId == null) channels else channels.filter { it.categoryId == selectedCategoryId }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC030712))
            .clickable { onDismiss() }
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NavySurface,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.86f)
                .clickable(enabled = false) { }
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.quad_select_channel_for_screen, slotIndex + 1),
                        style = MaterialTheme.typography.titleLarge,
                        color = ElectricCyan
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = TextSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left: Bouquets
                    LazyColumn(
                        modifier = Modifier.weight(0.36f).fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            PickerRowItem(
                                label = stringResource(R.string.all_channels_count, channels.size),
                                selected = selectedCategoryId == null,
                                onClick = { selectedCategoryId = null }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            PickerRowItem(
                                label = cat.name,
                                selected = selectedCategoryId == cat.categoryId,
                                onClick = { selectedCategoryId = cat.categoryId }
                            )
                        }
                    }
                    // Right: Channels
                    LazyColumn(
                        modifier = Modifier.weight(0.64f).fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredChannels, key = { it.id }) { ch ->
                            PickerRowItem(
                                label = ch.name,
                                selected = ch.id == currentChannel?.id,
                                onClick = { onSelectChannel(ch) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRowItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) BroadcastBlue.copy(alpha = 0.35f) else NavySurfaceElevated,
        border = BorderStroke(1.dp, if (selected) ElectricCyan else NavyBorder),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(RoundedCornerShape(10.dp), ElectricCyan, scaleOnFocus = 1.01f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
