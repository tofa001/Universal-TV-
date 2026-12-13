package com.example.player

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class AutoFailoverPlayerEngine(
    context: Context,
    initialEngineMode: PlayerEngineMode = PlayerEngineMode.AUTO,
    initialDecoderPreference: DecoderPreference = DecoderPreference.HARDWARE_FIRST
) : IptvPlayerEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    @Volatile
    private var ijkSupported = IjkIptvPlayerEngine.cachedAvailability()
        ?: (initialEngineMode == PlayerEngineMode.IJK_PLAYER && IjkIptvPlayerEngine.isIjkAvailable())
    @Volatile
    private var ffmpegSupported = PlaybackDataSourceFactory.cachedFfmpegAvailability() ?: true

    private var currentMode: PlayerEngineMode = initialEngineMode
    private var currentDecoderPreference: DecoderPreference = initialDecoderPreference
    private var currentRequest: PlayerMediaRequest? = null
    private var didFailoverForCurrentStream = false
    private var currentResizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
    private var currentVolume = 1f

    private var hostContainer: FrameLayout? = null
    private var activeChildView: View? = null
    private var activeEngine: IptvPlayerEngine? = null
    private var stateCollectionJob: Job? = null

    private val _state = MutableStateFlow(
        PlayerEngineState(
            engineMode = initialEngineMode,
            engineLabel = initialEngineMode.shortLabel,
            ijkAvailable = ijkSupported,
            ffmpegAvailable = ffmpegSupported,
            decoderPreference = initialDecoderPreference
        )
    )
    override val state: StateFlow<PlayerEngineState> = _state.asStateFlow()

    init {
        if (IjkIptvPlayerEngine.cachedAvailability() == null ||
            PlaybackDataSourceFactory.cachedFfmpegAvailability() == null
        ) {
            scope.launch {
                val (ijkOk, ffmpegOk) = withContext(Dispatchers.IO) {
                    IjkIptvPlayerEngine.isIjkAvailable() to PlaybackDataSourceFactory.isFfmpegAvailable()
                }
                ijkSupported = ijkOk
                ffmpegSupported = ffmpegOk
                _state.update {
                    it.copy(ijkAvailable = ijkOk, ffmpegAvailable = ffmpegOk)
                }
            }
        }
        activateEngine(
            useIjk = (initialEngineMode == PlayerEngineMode.IJK_PLAYER && ijkSupported),
            isFailover = false
        )
    }

    override fun createVideoView(context: Context): View {
        val host = FrameLayout(context).apply {
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        hostContainer = host
        attachActiveEngineView(host)
        return host
    }

    override fun updateVideoView(view: View, resizeMode: Int) {
        currentResizeMode = resizeMode
        val child = activeChildView ?: return
        activeEngine?.updateVideoView(child, resizeMode)
    }

    override fun load(request: PlayerMediaRequest) {
        val isNewStream = currentRequest?.url != request.url
        currentRequest = request
        if (isNewStream) {
            didFailoverForCurrentStream = false
            // In AUTO mode, every new channel/movie always starts cleanly on ExoPlayer + FFmpeg
            val shouldUseIjk = currentMode == PlayerEngineMode.IJK_PLAYER && ijkSupported
            if ((activeEngine is IjkIptvPlayerEngine) != shouldUseIjk) {
                activateEngine(useIjk = shouldUseIjk, isFailover = false)
            }
        }
        activeEngine?.load(request)
    }

    override fun play() {
        activeEngine?.play()
    }

    override fun pause() {
        activeEngine?.pause()
    }

    override fun togglePlayPause() {
        activeEngine?.togglePlayPause()
    }

    override fun seekTo(positionMs: Long) {
        activeEngine?.seekTo(positionMs)
    }

    override fun seekBy(deltaMs: Long) {
        activeEngine?.seekBy(deltaMs)
    }

    override fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        activeEngine?.setVolume(currentVolume)
    }

    override fun selectAudioTrack(track: PlayerTrackInfo) {
        activeEngine?.selectAudioTrack(track)
    }

    override fun selectSubtitleTrack(track: PlayerTrackInfo?) {
        activeEngine?.selectSubtitleTrack(track)
    }

    override fun setDecoderPreference(preference: DecoderPreference) {
        currentDecoderPreference = preference
        if (currentMode != PlayerEngineMode.EXO_HARDWARE) {
            activeEngine?.setDecoderPreference(preference)
        }
    }

    override fun setEngineMode(mode: PlayerEngineMode) {
        if (currentMode == mode) return
        currentMode = mode
        didFailoverForCurrentStream = false

        val req = currentRequest
        val preservedPos = if (req != null && !req.isLive) {
            _state.value.positionMs.coerceAtLeast(req.startPositionMs)
        } else 0L

        val targetIjk = mode == PlayerEngineMode.IJK_PLAYER && ijkSupported
        activateEngine(useIjk = targetIjk, isFailover = false)

        if (mode == PlayerEngineMode.EXO_HARDWARE) {
            activeEngine?.setDecoderPreference(DecoderPreference.HARDWARE_ONLY)
        } else if (mode == PlayerEngineMode.EXO_FFMPEG || mode == PlayerEngineMode.AUTO) {
            val effectivePref = if (currentDecoderPreference == DecoderPreference.HARDWARE_ONLY) {
                DecoderPreference.HARDWARE_FIRST
            } else {
                currentDecoderPreference
            }
            activeEngine?.setDecoderPreference(effectivePref)
        }

        if (req != null) {
            activeEngine?.load(req.copy(startPositionMs = preservedPos))
        }
    }

    override fun retry() {
        val req = currentRequest ?: return
        if (currentMode == PlayerEngineMode.AUTO && didFailoverForCurrentStream) {
            // Manual retry resets failover so AUTO starts fresh from ExoPlayer + FFmpeg
            didFailoverForCurrentStream = false
            val preservedPos = if (!req.isLive) _state.value.positionMs.coerceAtLeast(req.startPositionMs) else 0L
            activateEngine(useIjk = false, isFailover = false)
            activeEngine?.load(req.copy(startPositionMs = preservedPos))
        } else {
            activeEngine?.retry()
        }
    }

    override fun pollProgress() {
        activeEngine?.pollProgress()
    }

    override fun release() {
        stateCollectionJob?.cancel()
        scope.cancel()
        activeEngine?.release()
        activeEngine = null
        activeChildView = null
        hostContainer?.removeAllViews()
        hostContainer = null
    }

    private fun activateEngine(useIjk: Boolean, isFailover: Boolean) {
        stateCollectionJob?.cancel()
        activeEngine?.release()

        val effectiveDecoderPref = when (currentMode) {
            PlayerEngineMode.EXO_HARDWARE -> DecoderPreference.HARDWARE_ONLY
            PlayerEngineMode.EXO_FFMPEG,
            PlayerEngineMode.AUTO -> if (currentDecoderPreference == DecoderPreference.HARDWARE_ONLY) {
                DecoderPreference.HARDWARE_FIRST
            } else currentDecoderPreference
            PlayerEngineMode.IJK_PLAYER -> currentDecoderPreference
        }

        val engine: IptvPlayerEngine = if (useIjk && ijkSupported) {
            IjkIptvPlayerEngine(appContext, effectiveDecoderPref)
        } else {
            ExoIptvPlayerEngine(appContext, effectiveDecoderPref)
        }
        engine.setVolume(currentVolume)
        activeEngine = engine

        hostContainer?.let { attachActiveEngineView(it) }

        stateCollectionJob = scope.launch {
            engine.state.collect { innerState ->
                if (engine !== activeEngine) return@collect
                val hasError = !innerState.errorMessage.isNullOrBlank()
                if (hasError &&
                    !useIjk &&
                    shouldAutoFailoverToIjk(
                        mode = currentMode,
                        errorCategory = innerState.errorCategory,
                        didFailoverForStream = didFailoverForCurrentStream,
                        ijkAvailable = ijkSupported
                    )
                ) {
                    performAutoFailoverToIjk()
                    return@collect
                }

                val label = when {
                    isFailover -> "AUTO → IJK"
                    useIjk && ijkSupported -> "IJK Player"
                    currentMode == PlayerEngineMode.EXO_HARDWARE -> "ExoPlayer (HW)"
                    else -> if (ffmpegSupported) "ExoPlayer + FFmpeg" else "ExoPlayer"
                }

                _state.value = innerState.copy(
                    engineMode = currentMode,
                    engineLabel = label,
                    didFailoverToIjk = isFailover || didFailoverForCurrentStream,
                    ijkAvailable = ijkSupported,
                    ffmpegAvailable = ffmpegSupported
                )
            }
        }
    }

    private fun performAutoFailoverToIjk() {
        val req = currentRequest ?: return
        didFailoverForCurrentStream = true
        val preservedPos = if (!req.isLive) {
            _state.value.positionMs.coerceAtLeast(req.startPositionMs)
        } else 0L

        activateEngine(useIjk = true, isFailover = true)
        activeEngine?.load(req.copy(startPositionMs = preservedPos))
    }

    private fun attachActiveEngineView(host: FrameLayout) {
        val engine = activeEngine ?: return
        host.removeAllViews()
        val view = engine.createVideoView(host.context)
        engine.updateVideoView(view, currentResizeMode)
        activeChildView = view
        host.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }
}
