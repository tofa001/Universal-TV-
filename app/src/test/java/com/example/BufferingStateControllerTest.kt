package com.example

import com.example.player.BufferingStateController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BufferingStateControllerTest {

    @Test
    fun transientBufferingShorterThan700ms_neverShowsSpinner() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)
        val session = controller.startSession(initialBuffering = false)

        controller.onBufferingStarted(session)
        advanceTimeBy(699L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        // Returns to STATE_READY before 700ms elapses -> timer cancelled permanently
        controller.onPlaybackReady(session)
        advanceTimeBy(2_000L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)
    }

    @Test
    fun realBufferingPersisting700ms_showsSpinnerAndHidesImmediatelyOnReady() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)
        val session = controller.startSession(initialBuffering = true)

        advanceTimeBy(650L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        advanceTimeBy(50L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)

        // Playback recovers -> spinner hides immediately
        controller.onPlaybackReady(session)
        assertFalse(controller.isSpinnerVisible.value)
    }

    @Test
    fun rapidBufferingReadyBuffering_resetsTimerInsteadOfAccumulating() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)
        val session = controller.startSession(initialBuffering = false)

        controller.onBufferingStarted(session)
        advanceTimeBy(500L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        // Brief ready cancels timer
        controller.onPlaybackReady(session)
        advanceTimeBy(50L)
        runCurrent()

        // Second buffering starts fresh 700ms countdown at t=550ms
        controller.onBufferingStarted(session)
        advanceTimeBy(699L) // total 1249ms, only 699ms since second buffering
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        advanceTimeBy(1L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)
    }

    @Test
    fun switchingChannel_cancelsOldTimersAndBlocksStaleCallbacks() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)

        // Channel 1 enters real buffering
        val channel1Session = controller.startSession(initialBuffering = true)
        advanceTimeBy(700L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)

        // Switch to Channel 2 -> immediately clears Channel 1's spinner
        val channel2Session = controller.startSession(initialBuffering = true)
        assertFalse(controller.isSpinnerVisible.value)

        // Channel 2 becomes ready at 200ms
        advanceTimeBy(200L)
        runCurrent()
        controller.onPlaybackReady(channel2Session)
        assertFalse(controller.isSpinnerVisible.value)

        // Stale callback from Channel 1 tries to trigger buffering -> MUST be ignored
        controller.onBufferingStarted(channel1Session)
        advanceTimeBy(1_000L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        // Channel 2 enters real buffering -> stale READY from Channel 1 MUST NOT hide Channel 2's spinner
        controller.onBufferingStarted(channel2Session)
        advanceTimeBy(700L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)

        controller.onPlaybackReady(channel1Session) // stale session
        assertTrue(controller.isSpinnerVisible.value)

        // Terminal error / release hides immediately
        controller.stopAndClear(invalidateSession = true)
        assertFalse(controller.isSpinnerVisible.value)
    }

    @Test
    fun exoPlayerWatchdog_neverCancelsRealBufferingEvenIfPositionMovedBeforeStall() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)
        val session = controller.startSession(initialBuffering = false)

        // Playing at 5000ms -> watchdog runs
        controller.onPlaybackProgress(
            isActuallyPlaying = true,
            currentPositionMs = 5_000L,
            checkPositionAdvancement = false,
            sessionId = session
        )
        assertFalse(controller.isSpinnerVisible.value)

        // Playback reaches 5400ms then enters real STATE_BUFFERING (frozen at 5400ms)
        controller.onBufferingStarted(session, currentPositionMs = 5_400L)
        advanceTimeBy(400L)
        runCurrent()

        // Watchdog polls at t=400ms during buffering with checkPositionAdvancement = false:
        // Must NOT cancel the pending 700ms timer just because 5400 > 5000!
        controller.onPlaybackProgress(
            isActuallyPlaying = false,
            currentPositionMs = 5_400L,
            checkPositionAdvancement = false,
            sessionId = session
        )
        advanceTimeBy(300L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)

        // Recovers to STATE_READY -> hides immediately
        controller.onPlaybackProgress(
            isActuallyPlaying = true,
            currentPositionMs = 5_450L,
            checkPositionAdvancement = false,
            sessionId = session
        )
        assertFalse(controller.isSpinnerVisible.value)
    }

    @Test
    fun activePlaybackOrClockAdvancement_clearsStuckIjkBufferingOnlyWhenMovingAfterAnchor() = runTest {
        val controller = BufferingStateController(scope = this, showDelayMs = 700L)
        val session = controller.startSession(initialBuffering = false)

        // Simulate IJK MEDIA_INFO_BUFFERING_START anchored at 10,000ms while playback continues
        controller.onBufferingStarted(session, currentPositionMs = 10_000L)
        advanceTimeBy(400L)
        runCurrent()
        controller.onPlaybackProgress(
            isActuallyPlaying = false,
            currentPositionMs = 10_400L,
            checkPositionAdvancement = true,
            sessionId = session
        )

        // Even past 700ms, timer was cancelled because clock moved forward after buffering started
        advanceTimeBy(600L)
        runCurrent()
        assertFalse(controller.isSpinnerVisible.value)

        // Now simulate true freeze at 10,400ms -> spinner appears after 700ms
        controller.onBufferingStarted(session, currentPositionMs = 10_400L)
        advanceTimeBy(500L)
        runCurrent()
        controller.onPlaybackProgress(
            isActuallyPlaying = false,
            currentPositionMs = 10_400L,
            checkPositionAdvancement = true,
            sessionId = session
        )
        advanceTimeBy(200L)
        runCurrent()
        assertTrue(controller.isSpinnerVisible.value)

        // Playback resumes -> clears immediately
        controller.onPlaybackProgress(
            isActuallyPlaying = false,
            currentPositionMs = 10_700L,
            checkPositionAdvancement = true,
            sessionId = session
        )
        assertFalse(controller.isSpinnerVisible.value)
    }

    @Test
    fun quadSlots_keepBufferingStateCompletelyIndependent() = runTest {
        val slots = List(4) { BufferingStateController(scope = this, showDelayMs = 700L) }
        val sessions = slots.map { it.startSession(initialBuffering = true) }

        // Slots 0, 1, 3 become ready quickly; slot 2 stays in real buffering
        advanceTimeBy(250L)
        runCurrent()
        slots[0].onPlaybackReady(sessions[0])
        slots[1].onPlaybackReady(sessions[1])
        slots[3].onPlaybackReady(sessions[3])

        // Advance past 700ms
        advanceTimeBy(450L)
        runCurrent()

        assertEquals(listOf(false, false, true, false), slots.map { it.isSpinnerVisible.value })

        // Switching channel on slot 2 resets only slot 2 without affecting others
        val nextSlot2Session = slots[2].startSession(initialBuffering = false)
        assertEquals(listOf(false, false, false, false), slots.map { it.isSpinnerVisible.value })

        slots[2].onBufferingStarted(nextSlot2Session)
        advanceTimeBy(700L)
        runCurrent()
        assertEquals(listOf(false, false, true, false), slots.map { it.isSpinnerVisible.value })

        slots.forEach { it.stopAndClear(invalidateSession = true) }
    }
}
