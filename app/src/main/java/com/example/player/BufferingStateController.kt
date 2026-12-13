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
 * Guarantees:
 * 1. Transient buffering shorter than [showDelayMs] (default 700ms) never flashes a spinner.
 * 2. Entering READY, active playback, stopped/ended, error, or a new stream immediately cancels
 *    pending timers and hides the spinner.
 * 3. Monotonic [activeSessionId] tokens prevent stale callbacks or timers from an old channel or
 *    released player from mutating the active stream's spinner state.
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
    private var lastObservedPositionMs: Long = Long.MIN_VALUE
    private var delayJob: Job? = null

    fun currentSessionId(): Long = activeSessionId

    /**
     * Begins a new stream/channel session. Cancels all prior timers and resets spinner visibility
     * to hidden until [showDelayMs] of uninterrupted real buffering elapses.
     */
    fun startSession(initialBuffering: Boolean = true): Long {
        activeSessionId++
        delayJob?.cancel()
        delayJob = null
        lastObservedPositionMs = Long.MIN_VALUE
        setVisible(false)
        isRawBuffering = initialBuffering
        if (initialBuffering) {
            scheduleSpinnerReveal(activeSessionId)
        }
        return activeSessionId
    }

    /**
     * Marks raw buffering active for [sessionId]. Ignored if [sessionId] is stale or already buffering.
     */
    fun onBufferingStarted(sessionId: Long = activeSessionId) {
        if (sessionId != activeSessionId) return
        if (isRawBuffering) return
        isRawBuffering = true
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
     * Reconciles raw buffering against actual playback progress. If playback is confirmed active
     * or playback position has genuinely moved forward, clears any stuck buffering state.
     */
    fun onPlaybackProgress(
        isActuallyPlaying: Boolean,
        currentPositionMs: Long,
        sessionId: Long = activeSessionId
    ) {
        if (sessionId != activeSessionId) return
        val positionAdvanced = currentPositionMs > 0L &&
            lastObservedPositionMs != Long.MIN_VALUE &&
            currentPositionMs > lastObservedPositionMs
        lastObservedPositionMs = currentPositionMs

        if (isActuallyPlaying || positionAdvanced) {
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
        lastObservedPositionMs = Long.MIN_VALUE
        clearBufferingState()
    }

    private fun clearBufferingState() {
        isRawBuffering = false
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
    }
}
