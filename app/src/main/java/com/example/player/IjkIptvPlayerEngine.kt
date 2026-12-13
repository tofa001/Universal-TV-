package com.example.player

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.util.Base64
import android.util.TypedValue
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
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
import kotlinx.coroutines.withContext
import tv.danmaku.ijk.media.player.IMediaPlayer
import tv.danmaku.ijk.media.player.IjkMediaMeta
import tv.danmaku.ijk.media.player.IjkMediaPlayer
import tv.danmaku.ijk.media.player.misc.ITrackInfo
import java.io.File
import java.security.KeyStore
import java.security.cert.X509Certificate
import java.util.Locale
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import kotlin.math.roundToInt

@OptIn(UnstableApi::class)
class IjkIptvPlayerEngine(
    context: Context,
    initialDecoderPreference: DecoderPreference = DecoderPreference.HARDWARE_FIRST
) : IptvPlayerEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val nativeReady = isIjkAvailable()

    private val _state = MutableStateFlow(
        PlayerEngineState(
            engineMode = PlayerEngineMode.IJK_PLAYER,
            engineLabel = "IJK Player",
            ijkAvailable = nativeReady,
            ffmpegAvailable = nativeReady,
            decoderPreference = initialDecoderPreference
        )
    )
    override val state: StateFlow<PlayerEngineState> = _state.asStateFlow()

    private var ijkPlayer: IjkMediaPlayer? = null
    private var videoContainer: IjkVideoSurfaceContainer? = null
    private var currentSurfaceHolder: SurfaceHolder? = null
    private var currentResizeMode: Int = AspectRatioFrameLayout.RESIZE_MODE_FIT

    private var currentRequest: PlayerMediaRequest? = null
    private var currentDecoderPreference: DecoderPreference = initialDecoderPreference
    private var retryJob: Job? = null
    private var prepareJob: Job? = null
    private var bufferingVerifyJob: Job? = null
    private var currentRetryCount = 0
    private var tlsFallbackAttempted = false
    private var volumeLevel = 1f
    private var pendingSeekMs = 0L
    private var activeLoadSessionId: Long = 0L

    private val bufferingController = BufferingStateController(scope = scope) { visible ->
        _state.update { it.copy(isBuffering = visible) }
    }

    private val surfaceCallback = object : SurfaceHolder.Callback {
        override fun surfaceCreated(holder: SurfaceHolder) {
            currentSurfaceHolder = holder
            ijkPlayer?.setDisplay(holder)
            ijkPlayer?.setScreenOnWhilePlaying(true)
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            currentSurfaceHolder = holder
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            if (currentSurfaceHolder === holder) {
                currentSurfaceHolder = null
            }
            ijkPlayer?.setDisplay(null)
        }
    }

    override fun createVideoView(context: Context): View {
        val container = IjkVideoSurfaceContainer(context, surfaceCallback)
        container.setResizeMode(currentResizeMode)
        videoContainer = container
        return container
    }

    override fun updateVideoView(view: View, resizeMode: Int) {
        currentResizeMode = resizeMode
        (view as? IjkVideoSurfaceContainer)?.let { container ->
            videoContainer = container
            container.setResizeMode(resizeMode)
        }
    }

    override fun load(request: PlayerMediaRequest) {
        retryJob?.cancel()
        prepareJob?.cancel()
        bufferingVerifyJob?.cancel()

        val isNewStream = currentRequest?.url != request.url
        currentRequest = request
        if (isNewStream) {
            currentRetryCount = 0
            tlsFallbackAttempted = false
        }
        pendingSeekMs = if (!request.isLive && request.startPositionMs > 5_000L) request.startPositionMs else 0L

        val loadSessionId = bufferingController.startSession(
            initialBuffering = nativeReady && request.url.isNotBlank()
        )
        activeLoadSessionId = loadSessionId

        _state.update {
            it.copy(
                errorMessage = null,
                errorCategory = StreamErrorCategory.NONE,
                isBuffering = false,
                isRetrying = false,
                retryAttempt = currentRetryCount,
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
        videoContainer?.updateSubtitleText("")

        if (!nativeReady) {
            bufferingController.stopAndClear(invalidateSession = true)
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = appContext.getString(R.string.err_ijk_libs_unavailable),
                    errorCategory = StreamErrorCategory.DECODER
                )
            }
            return
        }

        if (request.url.isBlank()) {
            bufferingController.stopAndClear(invalidateSession = true)
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = appContext.getString(R.string.err_stream_url_empty),
                    errorCategory = StreamErrorCategory.CONTAINER_FORMAT
                )
            }
            return
        }

        val fastCaPath = cachedCaPemPath
        if (fastCaPath != null) {
            startInternalPlayback(request, fastCaPath, loadSessionId)
        } else {
            prepareJob = scope.launch {
                val caPemPath = withContext(Dispatchers.IO) {
                    ensureSystemCaPemFile(appContext)
                }
                if (loadSessionId != activeLoadSessionId) return@launch
                startInternalPlayback(request, caPemPath, loadSessionId)
            }
        }
    }

    private fun startInternalPlayback(
        request: PlayerMediaRequest,
        caPemPath: String?,
        playbackSessionId: Long
    ) {
        if (playbackSessionId != activeLoadSessionId) return
        releaseInternalPlayer()

        val player = runCatching {
            IjkMediaPlayer()
        }.getOrElse { err ->
            bufferingController.stopAndClear(invalidateSession = true)
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = appContext.getString(
                        R.string.err_ijk_init_failed,
                        err.localizedMessage ?: "native error"
                    ),
                    errorCategory = StreamErrorCategory.DECODER
                )
            }
            return
        }

        configureIjkOptions(player, request, caPemPath)

        player.setOnPreparedListener { mp ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnPreparedListener
            val ijk = mp as? IjkMediaPlayer
            currentRetryCount = 0
            bufferingVerifyJob?.cancel()
            bufferingController.onPlaybackReady(playbackSessionId)

            if (pendingSeekMs > 5_000L && !request.isLive) {
                runCatching { mp.seekTo(pendingSeekMs) }
                pendingSeekMs = 0L
            }
            mp.setVolume(volumeLevel, volumeLevel)
            mp.start()

            val vw = mp.videoWidth.coerceAtLeast(0)
            val vh = mp.videoHeight.coerceAtLeast(0)
            videoContainer?.updateVideoSize(vw, vh, mp.videoSarNum, mp.videoSarDen)

            val mediaInfo = runCatching { ijk?.mediaInfo }.getOrNull()
            val vDec = mediaInfo?.mVideoDecoder.orEmpty()
            val aDec = mediaInfo?.mAudioDecoder.orEmpty()
            val isHw = vDec.contains("mediacodec", ignoreCase = true)

            _state.update {
                it.copy(
                    isPlaying = true,
                    isBuffering = false,
                    isRetrying = false,
                    retryAttempt = 0,
                    errorMessage = null,
                    errorCategory = StreamErrorCategory.NONE,
                    durationMs = if (request.isLive) 0L else mp.duration.coerceAtLeast(0L),
                    positionMs = mp.currentPosition.coerceAtLeast(0L),
                    videoWidth = vw,
                    videoHeight = vh,
                    videoDecoderName = vDec,
                    audioDecoderName = aDec,
                    isHardwareVideo = isHw
                )
            }
            if (ijk != null) {
                refreshIjkTracks(ijk)
            }
        }

        player.setOnVideoSizeChangedListener { mp, width, height, sarNum, sarDen ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnVideoSizeChangedListener
            val w = width.coerceAtLeast(0)
            val h = height.coerceAtLeast(0)
            videoContainer?.updateVideoSize(w, h, sarNum, sarDen)
            _state.update {
                it.copy(
                    videoWidth = if (w > 0) w else it.videoWidth,
                    videoHeight = if (h > 0) h else it.videoHeight
                )
            }
        }

        player.setOnInfoListener { mp, what, _ ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnInfoListener false
            when (what) {
                IMediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                    val startPos = runCatching { mp.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                    bufferingController.onBufferingStarted(playbackSessionId, currentPositionMs = startPos)
                    // Verify before the 700ms reveal threshold whether IJK's playback clock keeps advancing
                    // (live TS/M3U8 streams often fire MEDIA_INFO_BUFFERING_START while audio/video keep playing).
                    bufferingVerifyJob?.cancel()
                    bufferingVerifyJob = scope.launch {
                        delay(280L)
                        if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@launch
                        val midPos = runCatching { mp.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                        if (midPos > startPos + 100L) {
                            bufferingController.onPlaybackReady(playbackSessionId)
                            return@launch
                        }
                        delay(280L)
                        if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@launch
                        val latePos = runCatching { mp.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                        if (latePos > startPos + 100L) {
                            bufferingController.onPlaybackReady(playbackSessionId)
                        }
                    }
                    true
                }
                IMediaPlayer.MEDIA_INFO_BUFFERING_END,
                IMediaPlayer.MEDIA_INFO_AUDIO_RENDERING_START -> {
                    bufferingVerifyJob?.cancel()
                    bufferingController.onPlaybackReady(playbackSessionId)
                    _state.update { it.copy(isPlaying = player.isPlaying) }
                    true
                }
                else -> false
            }
        }

        player.setOnTimedTextListener { mp, text ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnTimedTextListener
            videoContainer?.updateSubtitleText(text?.text.orEmpty())
        }

        player.setOnCompletionListener { mp ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnCompletionListener
            bufferingVerifyJob?.cancel()
            bufferingController.stopAndClear(invalidateSession = false)
            _state.update { it.copy(isPlaying = false, isBuffering = false) }
        }

        player.setOnErrorListener { mp, what, extra ->
            if (mp !== ijkPlayer || playbackSessionId != activeLoadSessionId) return@setOnErrorListener true
            handleIjkError(what, extra, playbackSessionId)
            true
        }

        currentSurfaceHolder?.let { holder ->
            player.setDisplay(holder)
        }
        player.setScreenOnWhilePlaying(true)
        ijkPlayer = player

        runCatching {
            val uri = Uri.parse(request.url)
            if (request.headers.isNotEmpty()) {
                player.setDataSource(appContext, uri, request.headers)
            } else {
                player.setDataSource(appContext, uri)
            }
            player.prepareAsync()
        }.onFailure { err ->
            bufferingController.stopAndClear(invalidateSession = true)
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = err.localizedMessage ?: appContext.getString(R.string.err_ijk_open_uri),
                    errorCategory = StreamErrorCategory.NETWORK
                )
            }
        }
    }

    private fun configureIjkOptions(
        player: IjkMediaPlayer,
        request: PlayerMediaRequest,
        caPemPath: String?
    ) {
        val useHardware = currentDecoderPreference != DecoderPreference.FFMPEG_PREFER
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec", if (useHardware) 1L else 0L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec-auto-rotate", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec-handle-resolution-change", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "mediacodec-all-videos", if (useHardware) 1L else 0L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "opensles", 0L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "overlay-format", IjkMediaPlayer.SDL_FCC_RV32.toLong())
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "framedrop", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "start-on-prepared", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "enable-accurate-seek", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "subtitle", 1L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "reconnect", 3L)

        // Format / HTTP / TLS 1.3 options
        val userAgent = request.headers["User-Agent"] ?: PlaybackDataSourceFactory.DEFAULT_USER_AGENT
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "user_agent", userAgent)
        val extraHeaders = request.headers
            .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
            .entries
            .joinToString("") { (k, v) -> "$k: $v\r\n" }
        if (extraHeaders.isNotEmpty()) {
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "headers", extraHeaders)
        }
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "http-detect-range-support", 0L)
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "timeout", 10_000_000L) // 10s in microseconds
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "flush_packets", 1L)

        // TLS verification with Android trusted system CA PEM when available; fallback if untrusted cert encountered
        if (!tlsFallbackAttempted && !caPemPath.isNullOrBlank()) {
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "ca_file", caPemPath)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "tls_verify", 1L)
        } else {
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "tls_verify", 0L)
        }

        // Fast-zap Live vs buffered VOD options
        if (request.isLive) {
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "infbuf", 1L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "packet-buffering", 0L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "max_cached_duration", 1_500L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "fflags", "nobuffer")
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "probesize", 128L * 1024L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "analyzeduration", 300_000L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "analyzemaxduration", 300_000L)
        } else {
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "infbuf", 0L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "packet-buffering", 1L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_PLAYER, "max-buffer-size", 15L * 1024L * 1024L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "fflags", "fastseek")
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "probesize", 256L * 1024L)
            player.setOption(IjkMediaPlayer.OPT_CATEGORY_FORMAT, "analyzeduration", 500_000L)
        }
        player.setOption(IjkMediaPlayer.OPT_CATEGORY_CODEC, "skip_loop_filter", 0L)
    }

    private fun handleIjkError(what: Int, extra: Int, playbackSessionId: Long) {
        if (playbackSessionId != activeLoadSessionId) return
        bufferingVerifyJob?.cancel()
        val req = currentRequest
        val isHttps = req?.url?.startsWith("https://", ignoreCase = true) == true

        // If HTTPS TLS handshake failed due to custom self-signed IPTV panel cert, retry once with tls_verify=0
        if (isHttps && !tlsFallbackAttempted && req != null &&
            (what == IMediaPlayer.MEDIA_ERROR_IO || what == IMediaPlayer.MEDIA_ERROR_UNKNOWN)
        ) {
            tlsFallbackAttempted = true
            _state.update { it.copy(isRetrying = true, errorMessage = null) }
            prepareJob?.cancel()
            prepareJob = scope.launch {
                if (playbackSessionId != activeLoadSessionId) return@launch
                startInternalPlayback(req, caPemPath = null, playbackSessionId = playbackSessionId)
            }
            return
        }

        val (category, message, retryable) = when (what) {
            IMediaPlayer.MEDIA_ERROR_IO,
            IMediaPlayer.MEDIA_ERROR_TIMED_OUT,
            IMediaPlayer.MEDIA_ERROR_SERVER_DIED -> Triple(
                StreamErrorCategory.NETWORK,
                appContext.getString(R.string.err_ijk_network_timeout, what, extra),
                true
            )
            IMediaPlayer.MEDIA_ERROR_MALFORMED -> Triple(
                StreamErrorCategory.CONTAINER_FORMAT,
                appContext.getString(R.string.err_ijk_malformed, what, extra),
                false
            )
            IMediaPlayer.MEDIA_ERROR_UNSUPPORTED -> Triple(
                StreamErrorCategory.DECODER,
                appContext.getString(R.string.err_ijk_unsupported, what, extra),
                false
            )
            else -> Triple(
                StreamErrorCategory.UNKNOWN,
                appContext.getString(R.string.err_ijk_unknown, what, extra),
                true
            )
        }

        if (retryable && currentRetryCount < MAX_IJK_RETRIES && req != null) {
            currentRetryCount++
            val attempt = currentRetryCount
            val delayMs = if (attempt == 1) 1_500L else 3_000L
            bufferingController.stopAndClear(invalidateSession = false)
            _state.update {
                it.copy(
                    isBuffering = false,
                    isRetrying = true,
                    retryAttempt = attempt,
                    errorMessage = null,
                    errorCategory = StreamErrorCategory.NONE
                )
            }
            val resumePos = if (!req.isLive) (ijkPlayer?.currentPosition ?: 0L).coerceAtLeast(req.startPositionMs) else 0L
            retryJob?.cancel()
            retryJob = scope.launch {
                delay(delayMs)
                if (playbackSessionId != activeLoadSessionId) return@launch
                load(req.copy(startPositionMs = resumePos))
            }
            return
        }

        bufferingController.stopAndClear(invalidateSession = true)
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isRetrying = false,
                errorMessage = message,
                errorCategory = category
            )
        }
    }

    private fun refreshIjkTracks(player: IjkMediaPlayer) {
        val rawTracks = runCatching { player.trackInfo }.getOrNull() ?: return
        val selectedAudio = runCatching { player.getSelectedTrack(ITrackInfo.MEDIA_TRACK_TYPE_AUDIO) }.getOrDefault(-1)
        val selectedText = runCatching { player.getSelectedTrack(ITrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) }.getOrDefault(-1)

        val audioList = mutableListOf<PlayerTrackInfo>()
        val subList = mutableListOf<PlayerTrackInfo>()
        var detectedVideoCodec = ""
        var detectedAudioCodec = ""

        rawTracks.forEachIndexed { idx, track ->
            val infoLine = runCatching { track.infoInline }.getOrDefault("")
            val lang = runCatching { track.language.orEmpty() }.getOrDefault("")
                .takeUnless { it == "und" || it == "unknown" }.orEmpty()
            val displayLang = if (lang.isNotBlank()) {
                Locale.forLanguageTag(lang).displayLanguage.ifBlank { lang }
            } else ""

            when (track.trackType) {
                ITrackInfo.MEDIA_TRACK_TYPE_VIDEO -> {
                    if (detectedVideoCodec.isBlank()) {
                        detectedVideoCodec = extractCodecToken(infoLine)
                    }
                }
                ITrackInfo.MEDIA_TRACK_TYPE_AUDIO -> {
                    val codec = extractCodecToken(infoLine)
                    if (idx == selectedAudio || detectedAudioCodec.isBlank()) {
                        detectedAudioCodec = codec
                    }
                    audioList.add(
                        PlayerTrackInfo(
                            id = "ijk_a_$idx",
                            kind = TrackKind.AUDIO,
                            groupIndex = idx,
                            trackIndex = idx,
                            label = displayLang.ifBlank { appContext.getString(R.string.track_audio_numbered, audioList.size + 1) },
                            language = lang,
                            codec = codec,
                            isSelected = idx == selectedAudio,
                            isSupported = true
                        )
                    )
                }
                ITrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT,
                ITrackInfo.MEDIA_TRACK_TYPE_SUBTITLE -> {
                    subList.add(
                        PlayerTrackInfo(
                            id = "ijk_s_$idx",
                            kind = TrackKind.SUBTITLE,
                            groupIndex = idx,
                            trackIndex = idx,
                            label = displayLang.ifBlank { appContext.getString(R.string.track_subtitle_numbered, subList.size + 1) },
                            language = lang,
                            codec = extractCodecToken(infoLine),
                            isSelected = idx == selectedText,
                            isSupported = true
                        )
                    )
                }
            }
        }

        _state.update {
            it.copy(
                videoCodec = detectedVideoCodec.ifBlank { it.videoCodec },
                audioCodec = detectedAudioCodec.ifBlank { it.audioCodec },
                audioTracks = audioList,
                subtitleTracks = subList,
                subtitlesDisabled = selectedText < 0 || subList.none { s -> s.isSelected }
            )
        }
    }

    private fun extractCodecToken(infoInline: String): String {
        val lower = infoInline.lowercase()
        return when {
            lower.contains("eac3") -> "E-AC3"
            lower.contains("ac3") -> "AC3"
            lower.contains("dts") -> "DTS"
            lower.contains("truehd") -> "TrueHD"
            lower.contains("aac") -> "AAC"
            lower.contains("opus") -> "OPUS"
            lower.contains("flac") -> "FLAC"
            lower.contains("mp3") -> "MP3"
            lower.contains("hevc") || lower.contains("h265") -> "HEVC"
            lower.contains("h264") || lower.contains("avc") -> "H.264"
            lower.contains("subrip") || lower.contains("srt") -> "SRT"
            lower.contains("ass") || lower.contains("ssa") -> "ASS"
            else -> ""
        }
    }

    override fun play() {
        ijkPlayer?.let {
            runCatching { it.start() }
            _state.update { s -> s.copy(isPlaying = true) }
        }
    }

    override fun pause() {
        ijkPlayer?.let {
            runCatching { it.pause() }
            bufferingVerifyJob?.cancel()
            bufferingController.stopAndClear(invalidateSession = false)
            _state.update { s -> s.copy(isPlaying = false) }
        }
    }

    override fun togglePlayPause() {
        val player = ijkPlayer ?: return
        if (player.isPlaying) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        val player = ijkPlayer ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        runCatching { player.seekTo(clamped) }
        _state.update { it.copy(positionMs = clamped) }
    }

    override fun seekBy(deltaMs: Long) {
        val player = ijkPlayer ?: return
        seekTo(player.currentPosition + deltaMs)
    }

    override fun setVolume(volume: Float) {
        volumeLevel = volume.coerceIn(0f, 1f)
        ijkPlayer?.setVolume(volumeLevel, volumeLevel)
    }

    override fun selectAudioTrack(track: PlayerTrackInfo) {
        val player = ijkPlayer ?: return
        runCatching { player.selectTrack(track.trackIndex) }
        refreshIjkTracks(player)
    }

    override fun selectSubtitleTrack(track: PlayerTrackInfo?) {
        val player = ijkPlayer ?: return
        if (track == null) {
            val currentText = runCatching { player.getSelectedTrack(ITrackInfo.MEDIA_TRACK_TYPE_TIMEDTEXT) }.getOrDefault(-1)
            if (currentText >= 0) {
                runCatching { player.deselectTrack(currentText) }
            }
            videoContainer?.updateSubtitleText("")
            _state.update {
                it.copy(
                    subtitlesDisabled = true,
                    subtitleTracks = it.subtitleTracks.map { s -> s.copy(isSelected = false) }
                )
            }
        } else {
            runCatching { player.selectTrack(track.trackIndex) }
            refreshIjkTracks(player)
        }
    }

    override fun setDecoderPreference(preference: DecoderPreference) {
        if (currentDecoderPreference == preference) return
        currentDecoderPreference = preference
        _state.update { it.copy(decoderPreference = preference) }
        val req = currentRequest ?: return
        val resumePos = if (!req.isLive) (ijkPlayer?.currentPosition ?: req.startPositionMs) else 0L
        load(req.copy(startPositionMs = resumePos))
    }

    override fun retry() {
        val req = currentRequest ?: return
        currentRetryCount = 0
        val resumePos = if (!req.isLive) (ijkPlayer?.currentPosition ?: 0L).coerceAtLeast(req.startPositionMs) else 0L
        load(req.copy(startPositionMs = resumePos))
    }

    override fun pollProgress() {
        val player = ijkPlayer ?: return
        val isLive = currentRequest?.isLive == true
        runCatching {
            val pos = player.currentPosition.coerceAtLeast(0L)
            // Use genuine media-clock advancement rather than IJK's unreliable isPlaying boolean
            // so stuck MEDIA_INFO_BUFFERING_START events clear automatically when playback runs.
            bufferingController.onPlaybackProgress(
                isActuallyPlaying = false,
                currentPositionMs = pos,
                checkPositionAdvancement = true,
                sessionId = activeLoadSessionId
            )
            _state.update {
                it.copy(
                    positionMs = pos,
                    durationMs = if (isLive) 0L else player.duration.coerceAtLeast(0L),
                    isPlaying = player.isPlaying
                )
            }
        }
    }

    override fun release() {
        bufferingVerifyJob?.cancel()
        bufferingController.stopAndClear(invalidateSession = true)
        retryJob?.cancel()
        prepareJob?.cancel()
        scope.cancel()
        releaseInternalPlayer()
        videoContainer?.clearCallback()
        videoContainer = null
        currentSurfaceHolder = null
    }

    private fun releaseInternalPlayer() {
        val player = ijkPlayer ?: return
        ijkPlayer = null
        runCatching {
            player.setOnPreparedListener(null)
            player.setOnVideoSizeChangedListener(null)
            player.setOnInfoListener(null)
            player.setOnTimedTextListener(null)
            player.setOnCompletionListener(null)
            player.setOnErrorListener(null)
            player.setDisplay(null)
            player.setSurface(null)
        }
        // Teardown native FFmpeg read loop off the main thread so zapping/exiting never freezes UI
        ioReleaseScope.launch {
            runCatching {
                player.stop()
                player.reset()
                player.release()
            }
        }
    }

    companion object {
        private const val MAX_IJK_RETRIES = 2

        private val ioReleaseScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var cachedIjkAvailable: Boolean? = null

        @Volatile
        private var cachedCaPemPath: String? = null

        fun cachedAvailability(): Boolean? = cachedIjkAvailable

        fun isIjkAvailable(): Boolean {
            cachedIjkAvailable?.let { return it }
            val ok = runCatching {
                IjkMediaPlayer.loadLibrariesOnce(null)
                true
            }.getOrDefault(false)
            cachedIjkAvailable = ok
            return ok
        }

        fun warmupAsync(context: Context) {
            val appCtx = context.applicationContext
            ioReleaseScope.launch {
                isIjkAvailable()
                ensureSystemCaPemFile(appCtx)
            }
        }

        private fun ensureSystemCaPemFile(context: Context): String? {
            cachedCaPemPath?.let { path ->
                if (File(path).exists()) return path
            }
            return runCatching {
                val outFile = File(context.cacheDir, "universal_iptv_cacerts.pem")
                if (outFile.exists() && outFile.length() > 1024L) {
                    cachedCaPemPath = outFile.absolutePath
                    return outFile.absolutePath
                }
                val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
                tmf.init(null as KeyStore?)
                val x509Tm = tmf.trustManagers.firstOrNull { it is X509TrustManager } as? X509TrustManager
                    ?: return null
                val certs: Array<X509Certificate> = x509Tm.acceptedIssuers
                if (certs.isEmpty()) return null
                outFile.bufferedWriter().use { writer ->
                    certs.forEach { cert ->
                        val b64 = Base64.encodeToString(cert.encoded, Base64.NO_WRAP)
                        writer.append("-----BEGIN CERTIFICATE-----\n")
                        var idx = 0
                        while (idx < b64.length) {
                            val end = (idx + 64).coerceAtMost(b64.length)
                            writer.append(b64, idx, end).append('\n')
                            idx = end
                        }
                        writer.append("-----END CERTIFICATE-----\n")
                    }
                }
                cachedCaPemPath = outFile.absolutePath
                outFile.absolutePath
            }.getOrNull()
        }
    }
}

@OptIn(UnstableApi::class)
private class IjkVideoSurfaceContainer(
    context: Context,
    private val callback: SurfaceHolder.Callback
) : FrameLayout(context) {

    private val surfaceView = SurfaceView(context)
    private val subtitleView = TextView(context).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setShadowLayer(4f, 1.5f, 1.5f, Color.BLACK)
        setPadding(24, 8, 24, 8)
        visibility = GONE
    }

    private var videoWidth = 0
    private var videoHeight = 0
    private var sarNum = 0
    private var sarDen = 0
    private var resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT

    init {
        setBackgroundColor(Color.BLACK)
        isFocusable = false
        isFocusableInTouchMode = false
        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS

        surfaceView.isFocusable = false
        surfaceView.isFocusableInTouchMode = false
        surfaceView.holder.addCallback(callback)

        addView(
            surfaceView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT, Gravity.CENTER)
        )
        addView(
            subtitleView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = 48
            }
        )
    }

    fun updateVideoSize(width: Int, height: Int, sarN: Int, sarD: Int) {
        videoWidth = width
        videoHeight = height
        sarNum = sarN
        sarDen = sarD
        post { applyAspectLayout() }
    }

    fun setResizeMode(mode: Int) {
        if (resizeMode != mode) {
            resizeMode = mode
            post { applyAspectLayout() }
        }
    }

    fun updateSubtitleText(text: String) {
        post {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) {
                subtitleView.text = ""
                subtitleView.visibility = GONE
            } else {
                subtitleView.text = trimmed
                subtitleView.visibility = VISIBLE
            }
        }
    }

    fun clearCallback() {
        surfaceView.holder.removeCallback(callback)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyAspectLayout()
    }

    private fun applyAspectLayout() {
        val containerW = width
        val containerH = height
        if (containerW <= 0 || containerH <= 0) return

        if (videoWidth <= 0 || videoHeight <= 0 || resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FILL) {
            surfaceView.layoutParams = LayoutParams(containerW, containerH, Gravity.CENTER)
            return
        }

        val sarFactor = if (sarNum > 0 && sarDen > 0) sarNum.toFloat() / sarDen.toFloat() else 1f
        val videoAspect = (videoWidth.toFloat() * sarFactor) / videoHeight.toFloat()
        val viewAspect = containerW.toFloat() / containerH.toFloat()

        val (targetW, targetH) = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> {
                if (videoAspect > viewAspect) {
                    (containerH * videoAspect).roundToInt() to containerH
                } else {
                    containerW to (containerW / videoAspect).roundToInt()
                }
            }
            else -> { // RESIZE_MODE_FIT
                if (videoAspect > viewAspect) {
                    containerW to (containerW / videoAspect).roundToInt()
                } else {
                    (containerH * videoAspect).roundToInt() to containerH
                }
            }
        }
        surfaceView.layoutParams = LayoutParams(targetW, targetH, Gravity.CENTER)
    }
}
