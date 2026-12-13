package com.example.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Session-scoped debounced buffering visibility controller.
 *
 * Design guarantees:
 * 1. Transient buffering shorter than [showDelayMs] (default 700ms) never reveals the spinner.
 * 2. Continuous real buffering >= [showDelayMs] always reveals the spinner until playback recovers,
 *    stops, errors out, or switches to another channel.
 * 3. Position-advancement checks (for engines like IJK that can miss BUFFERING_END) compare strictly
 *    against [bufferingAnchorPositionMs] recorded when buffering began — never against an earlier
 *    position from before the stall.
 */
class BufferingStateController(
    private val scope: CoroutineScope,
    private val showDelayMs: Long = DEFAULT_SHOW_DELAY_MS,
    private val onVisibilityChanged: (Boolean) -> Unit = {}
) {
    private val _isSpinnerVisible = MutableStateFlow(false)
    val isSpinnerVisible: StateFlow<Boolean> = _isSpinnerVisible.asStateFlow()

    private var activeSessionId: Long = 0L
    private var isRawBuffering: Boolean = false
    private var bufferingAnchorPositionMs: Long = Long.MAX_VALUE
    private var delayJob: Job? = null

    fun currentSessionId(): Long = activeSessionId

    /**
     * Begins a new stream/channel session. Cancels all prior timers and resets spinner visibility.
     */
    fun startSession(
        initialBuffering: Boolean = false,
        currentPositionMs: Long = 0L
    ): Long {
        activeSessionId++
        delayJob?.cancel()
        delayJob = null
        setVisible(false)
        isRawBuffering = initialBuffering
        bufferingAnchorPositionMs = if (initialBuffering) currentPositionMs.coerceAtLeast(0L) else Long.MAX_VALUE
        if (initialBuffering) {
            scheduleSpinnerReveal(activeSessionId)
        }
        return activeSessionId
    }

    /**
     * Marks raw buffering active for [sessionId] and anchors [currentPositionMs] at buffering start.
     */
    fun onBufferingStarted(
        sessionId: Long = activeSessionId,
        currentPositionMs: Long = 0L
    ) {
        if (sessionId != activeSessionId) return
        if (isRawBuffering) return
        isRawBuffering = true
        bufferingAnchorPositionMs = currentPositionMs.coerceAtLeast(0L)
        if (_isSpinnerVisible.value) return
        scheduleSpinnerReveal(sessionId)
    }

    /**
     * Marks playback ready/active for [sessionId], immediately cancelling any pending reveal timer
     * and hiding the spinner.
     */
    fun onPlaybackReady(sessionId: Long = activeSessionId) {
        if (sessionId != activeSessionId) return
        clearBufferingState()
    }

    /**
     * Reconciles raw buffering against active playback state.
     *
     * @param isActuallyPlaying true when the player is confirmed READY/playing (e.g., ExoPlayer).
     * @param currentPositionMs current playback clock position.
     * @param checkPositionAdvancement only enabled for engines like IJK where buffering start info
     *   can fire while audio/video continue rendering; checks strictly against [bufferingAnchorPositionMs]
     *   captured when buffering started.
     */
    fun onPlaybackProgress(
        isActuallyPlaying: Boolean,
        currentPositionMs: Long,
        checkPositionAdvancement: Boolean = false,
        sessionId: Long = activeSessionId
    ) {
        if (sessionId != activeSessionId) return
        val movedSinceBufferingStarted = checkPositionAdvancement &&
            isRawBuffering &&
            bufferingAnchorPositionMs != Long.MAX_VALUE &&
            currentPositionMs > bufferingAnchorPositionMs + POSITION_ADVANCE_THRESHOLD_MS

        if (isActuallyPlaying || movedSinceBufferingStarted) {
            if (isRawBuffering || _isSpinnerVisible.value) {
                clearBufferingState()
            }
        }
    }

    /**
     * Immediately hides the spinner and cancels pending timers on error, idle, clear, or release.
     */
    fun stopAndClear(invalidateSession: Boolean = false) {
        if (invalidateSession) {
            activeSessionId++
        }
        clearBufferingState()
    }

    private fun clearBufferingState() {
        isRawBuffering = false
        bufferingAnchorPositionMs = Long.MAX_VALUE
        delayJob?.cancel()
        delayJob = null
        setVisible(false)
    }

    private fun scheduleSpinnerReveal(targetSessionId: Long) {
        delayJob?.cancel()
        if (showDelayMs <= 0L) {
            if (targetSessionId == activeSessionId && isRawBuffering) {
                setVisible(true)
            }
            return
        }
        delayJob = scope.launch {
            delay(showDelayMs)
            if (targetSessionId == activeSessionId && isRawBuffering) {
                setVisible(true)
            }
        }
    }

    private fun setVisible(visible: Boolean) {
        if (_isSpinnerVisible.value != visible) {
            _isSpinnerVisible.value = visible
            onVisibilityChanged(visible)
        }
    }

    companion object {
        const val DEFAULT_SHOW_DELAY_MS = 700L
        private const val POSITION_ADVANCE_THRESHOLD_MS = 100L
    }
}
