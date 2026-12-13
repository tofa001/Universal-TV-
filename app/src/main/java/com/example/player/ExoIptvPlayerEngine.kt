package com.example.player

import android.content.Context
import android.view.View
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.PlayerView
import com.example.R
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
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(UnstableApi::class)
class ExoIptvPlayerEngine(
    context: Context,
    initialDecoderPreference: DecoderPreference = DecoderPreference.HARDWARE_FIRST
) : IptvPlayerEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val ffmpegSupported = PlaybackDataSourceFactory.isFfmpegAvailable()

    private val _state = MutableStateFlow(
        PlayerEngineState(
            engineLabel = if (ffmpegSupported) "Media3 + FFmpeg" else "Media3 ExoPlayer",
            ffmpegAvailable = ffmpegSupported,
            decoderPreference = initialDecoderPreference
        )
    )
    override val state: StateFlow<PlayerEngineState> = _state.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var activeProfile: PlayerBufferProfile? = null
    private var activeHeaders: Map<String, String> = emptyMap()
    private var currentDecoderPreference: DecoderPreference = initialDecoderPreference
    private var attachedPlayerView: PlayerView? = null

    private var currentRequest: PlayerMediaRequest? = null
    private var retryJob: Job? = null
    private var currentRetryCount = 0
    private var decoderFallbackAttempted = false
    private var volumeLevel = 1f
    private var activeLoadSessionId: Long = 0L
    private var isConfiguringMedia: Boolean = false

    private val bufferingController = BufferingStateController(scope = scope) { visible ->
        _state.update { it.copy(isBuffering = visible) }
    }

    // Group index -> TrackGroup mapping for accurate TrackSelectionOverride
    private var audioTrackGroups: Map<Int, TrackGroup> = emptyMap()
    private var subtitleTrackGroups: Map<Int, TrackGroup> = emptyMap()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            val session = activeLoadSessionId
            when (playbackState) {
                Player.STATE_READY -> {
                    currentRetryCount = 0
                    bufferingController.onPlaybackReady(session)
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isRetrying = false,
                            retryAttempt = 0,
                            errorMessage = null,
                            errorCategory = StreamErrorCategory.NONE,
                            durationMs = player.duration.coerceAtLeast(0L),
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L)
                        )
                    }
                }
                Player.STATE_BUFFERING -> {
                    if (player.playWhenReady) {
                        bufferingController.onBufferingStarted(session, player.currentPosition)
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
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isRetrying = if (isPlaying) false else it.isRetrying
                )
            }
            if (isPlaying) {
                bufferingController.onPlaybackReady(activeLoadSessionId)
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _state.update {
                    it.copy(
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height
                    )
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            updateTracksFromMedia3(tracks)
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlaybackError(error)
        }
    }

    private val analyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            val isHw = !decoderName.contains("c2.android.", ignoreCase = true) &&
                !decoderName.contains("OMX.google.", ignoreCase = true) &&
                !decoderName.contains("ffmpeg", ignoreCase = true)
            _state.update {
                it.copy(
                    videoDecoderName = decoderName,
                    isHardwareVideo = isHw
                )
            }
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long
        ) {
            _state.update { it.copy(audioDecoderName = decoderName) }
        }

        override fun onVideoInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            _state.update {
                it.copy(
                    videoCodec = simplifyCodecName(format.sampleMimeType, format.codecs),
                    videoWidth = if (format.width > 0) format.width else it.videoWidth,
                    videoHeight = if (format.height > 0) format.height else it.videoHeight
                )
            }
        }

        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime,
            format: Format,
            decoderReuseEvaluation: DecoderReuseEvaluation?
        ) {
            _state.update {
                it.copy(audioCodec = simplifyCodecName(format.sampleMimeType, format.codecs))
            }
        }
    }

    override fun createVideoView(context: Context): View {
        val view = PlayerView(context).apply {
            useController = false
            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            player = exoPlayer
        }
        attachedPlayerView = view
        return view
    }

    override fun updateVideoView(view: View, resizeMode: Int) {
        val playerView = view as? PlayerView ?: return
        if (playerView.player !== exoPlayer) {
            playerView.player = exoPlayer
        }
        if (playerView.resizeMode != resizeMode) {
            playerView.resizeMode = resizeMode
        }
        attachedPlayerView = playerView
    }

    override fun load(request: PlayerMediaRequest) {
        retryJob?.cancel()
        val isNewStream = currentRequest?.url != request.url
        currentRequest = request
        if (isNewStream) {
            currentRetryCount = 0
            decoderFallbackAttempted = false
        }

        activeLoadSessionId = bufferingController.startSession(initialBuffering = false)

        _state.update {
            it.copy(
                errorMessage = null,
                isBuffering = false,
                isRetrying = false,
                retryAttempt = currentRetryCount,
                errorCategory = StreamErrorCategory.NONE,
                videoWidth = if (isNewStream) 0 else it.videoWidth,
                videoHeight = if (isNewStream) 0 else it.videoHeight,
                videoCodec = if (isNewStream) "" else it.videoCodec,
                audioCodec = if (isNewStream) "" else it.audioCodec,
                videoDecoderName = if (isNewStream) "" else it.videoDecoderName,
                audioDecoderName = if (isNewStream) "" else it.audioDecoderName,
                audioTracks = if (isNewStream) emptyList() else it.audioTracks,
                subtitleTracks = if (isNewStream) emptyList() else it.subtitleTracks
            )
        }

        if (request.url.isBlank()) {
            bufferingController.stopAndClear(invalidateSession = true)
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = appContext.getString(R.string.err_stream_url_empty)
                )
            }
            return
        }

        val player = ensurePlayer(request.bufferProfile, request.headers)
        val mediaBuilder = MediaItem.Builder().setUri(request.url)
        val lowerUrl = request.url.lowercase()
        when {
            lowerUrl.contains(".m3u8") -> mediaBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lowerUrl.contains(".mpd") -> mediaBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }
        if (request.isLive) {
            mediaBuilder.setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(1_200L)
                    .setMinOffsetMs(400L)
                    .setMaxOffsetMs(6_000L)
                    .build()
            )
        }
        isConfiguringMedia = true
        try {
            player.setMediaItem(mediaBuilder.build(), /* resetPosition = */ true)
            player.playWhenReady = true
            player.prepare()
            if (!request.isLive && request.startPositionMs > 5_000L) {
                player.seekTo(request.startPositionMs)
            }
        } finally {
            isConfiguringMedia = false
        }
        when (player.playbackState) {
            Player.STATE_BUFFERING -> if (player.playWhenReady) {
                bufferingController.onBufferingStarted(activeLoadSessionId, player.currentPosition)
            }
            Player.STATE_READY -> bufferingController.onPlaybackReady(activeLoadSessionId)
            else -> Unit
        }
    }

    override fun play() {
        exoPlayer?.play()
    }

    override fun pause() {
        exoPlayer?.pause()
        bufferingController.stopAndClear(invalidateSession = false)
    }

    override fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    override fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        seekTo(player.currentPosition + deltaMs)
    }

    override fun setVolume(volume: Float) {
        volumeLevel = volume.coerceIn(0f, 1f)
        exoPlayer?.volume = volumeLevel
    }

    override fun selectAudioTrack(track: PlayerTrackInfo) {
        val selector = trackSelector ?: return
        val group = audioTrackGroups[track.groupIndex] ?: return
        val updated = selector.parameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group, track.trackIndex))
            .build()
        selector.parameters = updated
    }

    override fun selectSubtitleTrack(track: PlayerTrackInfo?) {
        val selector = trackSelector ?: return
        val builder = selector.parameters.buildUpon()
        if (track == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = subtitleTrackGroups[track.groupIndex] ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            builder.setOverrideForType(TrackSelectionOverride(group, track.trackIndex))
        }
        selector.parameters = builder.build()
        _state.update { it.copy(subtitlesDisabled = track == null) }
    }

    override fun setDecoderPreference(preference: DecoderPreference) {
        if (currentDecoderPreference == preference) return
        currentDecoderPreference = preference
        _state.update { it.copy(decoderPreference = preference) }
        val req = currentRequest ?: return
        val resumePos = if (!req.isLive) (exoPlayer?.currentPosition ?: req.startPositionMs) else 0L
        releaseInternalPlayer()
        load(req.copy(startPositionMs = resumePos))
    }

    override fun retry() {
        val req = currentRequest ?: return
        currentRetryCount = 0
        decoderFallbackAttempted = false
        val resumePos = if (!req.isLive) {
            (exoPlayer?.currentPosition ?: 0L).coerceAtLeast(req.startPositionMs)
        } else 0L
        load(req.copy(startPositionMs = resumePos))
    }

    override fun pollProgress() {
        val player = exoPlayer ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val activelyPlaying = player.isPlaying || player.playbackState == Player.STATE_READY
        bufferingController.onPlaybackProgress(
            isActuallyPlaying = activelyPlaying,
            currentPositionMs = pos,
            checkPositionAdvancement = false,
            sessionId = activeLoadSessionId
        )
        _state.update {
            it.copy(
                positionMs = pos,
                durationMs = player.duration.coerceAtLeast(0L),
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying
            )
        }
    }

    override fun release() {
        bufferingController.stopAndClear(invalidateSession = true)
        retryJob?.cancel()
        scope.cancel()
        releaseInternalPlayer()
        attachedPlayerView?.player = null
        attachedPlayerView = null
    }

    private fun ensurePlayer(
        profile: PlayerBufferProfile,
        headers: Map<String, String>
    ): ExoPlayer {
        val existing = exoPlayer
        if (existing != null && activeProfile == profile && activeHeaders == headers) {
            return existing
        }

        releaseInternalPlayer()

        val dataSourceFactory = PlaybackDataSourceFactory.createDataSourceFactory(
            context = appContext,
            headers = headers
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(
            dataSourceFactory,
            PlaybackDataSourceFactory.createExtractorsFactory()
        ).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(3))

        val selector = DefaultTrackSelector(appContext).apply {
            parameters = buildUponParameters()
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowVideoMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .build()
        }

        val renderersFactory = PlaybackDataSourceFactory.createRenderersFactory(
            context = appContext,
            preference = currentDecoderPreference
        )
        val loadControl = PlaybackDataSourceFactory.createLoadControl(profile)

        val player = ExoPlayer.Builder(appContext, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = volumeLevel
                playWhenReady = true
                addListener(playerListener)
                addAnalyticsListener(analyticsListener)
            }

        exoPlayer = player
        trackSelector = selector
        activeProfile = profile
        activeHeaders = headers
        attachedPlayerView?.player = player
        return player
    }

    private fun releaseInternalPlayer() {
        exoPlayer?.let { player ->
            player.removeListener(playerListener)
            player.removeAnalyticsListener(analyticsListener)
            player.release()
        }
        exoPlayer = null
        trackSelector = null
        activeProfile = null
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val classified = classifyPlaybackError(error.errorCode, error.localizedMessage)
        val req = currentRequest

        // 1. Live window drift: recover seamlessly right away
        if (classified.isBehindLiveWindow) {
            exoPlayer?.let { player ->
                player.seekToDefaultPosition()
                player.prepare()
                player.playWhenReady = true
            }
            return
        }

        // 2. Decoder issue on Hardware-first: auto-try FFmpeg Extension Priority once
        if (classified.isDecoderIssue &&
            ffmpegSupported &&
            currentDecoderPreference == DecoderPreference.HARDWARE_FIRST &&
            !decoderFallbackAttempted &&
            req != null
        ) {
            decoderFallbackAttempted = true
            currentDecoderPreference = DecoderPreference.FFMPEG_PREFER
            _state.update {
                it.copy(
                    decoderPreference = DecoderPreference.FFMPEG_PREFER,
                    isRetrying = true,
                    errorMessage = null
                )
            }
            val resumePos = if (!req.isLive) (exoPlayer?.currentPosition ?: req.startPositionMs) else 0L
            releaseInternalPlayer()
            load(req.copy(startPositionMs = resumePos))
            return
        }

        // 3. Transient network/IO stream failure: exponential backoff retry
        if (classified.isRetryable && currentRetryCount < MAX_AUTO_RETRIES && req != null) {
            currentRetryCount++
            val attempt = currentRetryCount
            val expectedSession = activeLoadSessionId
            val delayMs = when (attempt) {
                1 -> 1_200L
                2 -> 2_500L
                else -> 4_500L
            }
            bufferingController.stopAndClear(invalidateSession = false)
            _state.update {
                it.copy(
                    isBuffering = false,
                    isRetrying = true,
                    retryAttempt = attempt,
                    errorMessage = null
                )
            }
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(delayMs)
                if (expectedSession != activeLoadSessionId) return@launch
                val resumePos = if (!req.isLive) {
                    (exoPlayer?.currentPosition ?: 0L).coerceAtLeast(req.startPositionMs)
                } else 0L
                load(req.copy(startPositionMs = resumePos))
            }
            return
        }

        bufferingController.stopAndClear(invalidateSession = true)
        _state.update {
            it.copy(
                isBuffering = false,
                isRetrying = false,
                errorMessage = classified.resolveMessage(appContext),
                errorCategory = classified.category
            )
        }
    }

    private fun updateTracksFromMedia3(tracks: Tracks) {
        val audioList = mutableListOf<PlayerTrackInfo>()
        val subtitleList = mutableListOf<PlayerTrackInfo>()
        val audioGroupMap = mutableMapOf<Int, TrackGroup>()
        val subtitleGroupMap = mutableMapOf<Int, TrackGroup>()

        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    audioGroupMap[groupIdx] = group.mediaTrackGroup
                    for (trackIdx in 0 until group.length) {
                        val format = group.getTrackFormat(trackIdx)
                        val lang = format.language.orEmpty()
                            .takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                            ?.let { Locale.forLanguageTag(it).displayLanguage.ifBlank { it } }
                            ?: ""
                        val label = format.label.orEmpty()
                            .ifBlank { lang.ifBlank { appContext.getString(R.string.track_audio_numbered, audioList.size + 1) } }
                        audioList.add(
                            PlayerTrackInfo(
                                id = "a_${groupIdx}_$trackIdx",
                                kind = TrackKind.AUDIO,
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = format.language.orEmpty().takeUnless { it == C.LANGUAGE_UNDETERMINED } ?: "",
                                codec = simplifyCodecName(format.sampleMimeType, format.codecs),
                                channelCount = format.channelCount.coerceAtLeast(0),
                                bitrateBps = format.bitrate.coerceAtLeast(0),
                                isSelected = group.isTrackSelected(trackIdx),
                                isSupported = group.isTrackSupported(trackIdx)
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    subtitleGroupMap[groupIdx] = group.mediaTrackGroup
                    for (trackIdx in 0 until group.length) {
                        val format = group.getTrackFormat(trackIdx)
                        val lang = format.language.orEmpty()
                            .takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
                            ?.let { Locale.forLanguageTag(it).displayLanguage.ifBlank { it } }
                            ?: ""
                        val label = format.label.orEmpty()
                            .ifBlank { lang.ifBlank { appContext.getString(R.string.track_subtitle_numbered, subtitleList.size + 1) } }
                        subtitleList.add(
                            PlayerTrackInfo(
                                id = "s_${groupIdx}_$trackIdx",
                                kind = TrackKind.SUBTITLE,
                                groupIndex = groupIdx,
                                trackIndex = trackIdx,
                                label = label,
                                language = format.language.orEmpty().takeUnless { it == C.LANGUAGE_UNDETERMINED } ?: "",
                                codec = simplifyCodecName(format.sampleMimeType, format.codecs),
                                isSelected = group.isTrackSelected(trackIdx),
                                isSupported = group.isTrackSupported(trackIdx)
                            )
                        )
                    }
                }
            }
        }

        audioTrackGroups = audioGroupMap
        subtitleTrackGroups = subtitleGroupMap

        val anySubtitleSelected = subtitleList.any { it.isSelected }
        _state.update {
            it.copy(
                audioTracks = audioList,
                subtitleTracks = subtitleList,
                subtitlesDisabled = !anySubtitleSelected
            )
        }
    }

    private fun simplifyCodecName(mimeType: String?, codecs: String?): String {
        val raw = (codecs?.takeIf { it.isNotBlank() } ?: mimeType.orEmpty()).lowercase()
        return when {
            raw.contains("eac3") || raw.contains("ec-3") -> "E-AC3"
            raw.contains("ac3") || raw.contains("ac-3") -> "AC3"
            raw.contains("dts") -> "DTS"
            raw.contains("truehd") -> "TrueHD"
            raw.contains("mp4a") || raw.contains("aac") -> "AAC"
            raw.contains("opus") -> "OPUS"
            raw.contains("vorbis") -> "Vorbis"
            raw.contains("flac") -> "FLAC"
            raw.contains("mpeg") && raw.contains("audio") -> "MP3"
            raw.contains("hevc") || raw.contains("hvc1") || raw.contains("hev1") -> "HEVC"
            raw.contains("avc") || raw.contains("h264") -> "H.264"
            raw.contains("av01") || raw.contains("av1") -> "AV1"
            raw.contains("vp9") -> "VP9"
            raw.contains("subrip") || raw.contains("srt") -> "SRT"
            raw.contains("vtt") -> "WebVTT"
            raw.contains("ssa") || raw.contains("ass") -> "ASS"
            raw.contains("cea") -> "CC"
            else -> mimeType?.substringAfter("/")?.uppercase() ?: ""
        }
    }

    companion object {
        private const val MAX_AUTO_RETRIES = 3
    }
}
