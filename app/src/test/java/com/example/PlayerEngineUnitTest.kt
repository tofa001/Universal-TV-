package com.example

import androidx.media3.common.PlaybackException
import com.example.player.DecoderPreference
import com.example.player.PlayerBufferProfile
import com.example.player.PlayerEngineMode
import com.example.player.PlayerEngineState
import com.example.player.PlayerMediaRequest
import com.example.player.PlayerTrackInfo
import com.example.player.StreamErrorCategory
import com.example.player.TrackKind
import com.example.player.classifyPlaybackError
import com.example.player.shouldAutoFailoverToIjk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerEngineUnitTest {

    @Test
    fun bufferProfiles_differentiateLiveVodAndQuadAppropriately() {
        assertTrue(PlayerBufferProfile.LIVE.bufferForPlaybackMs <= 250)
        assertTrue(PlayerBufferProfile.LIVE.bufferForPlaybackMs < PlayerBufferProfile.VOD.bufferForPlaybackMs)
        assertTrue(PlayerBufferProfile.VOD.maxBufferMs > PlayerBufferProfile.LIVE.maxBufferMs)
        assertTrue(PlayerBufferProfile.VOD.backBufferDurationMs > PlayerBufferProfile.LIVE.backBufferDurationMs)
        assertTrue(PlayerBufferProfile.QUAD.maxBufferMs < PlayerBufferProfile.LIVE.maxBufferMs)
        assertEquals(0, PlayerBufferProfile.QUAD.backBufferDurationMs)
    }

    @Test
    fun decoderPreference_resolvesIdsWithSafeFallback() {
        assertEquals(DecoderPreference.HARDWARE_ONLY, DecoderPreference.fromId("hw_only"))
        assertEquals(DecoderPreference.HARDWARE_FIRST, DecoderPreference.fromId("hw_first"))
        assertEquals(DecoderPreference.FFMPEG_PREFER, DecoderPreference.fromId("ffmpeg_prefer"))
        assertEquals(DecoderPreference.HARDWARE_FIRST, DecoderPreference.fromId("invalid"))
    }

    @Test
    fun playerEngineMode_resolvesAllFourModesWithAutoFallback() {
        assertEquals(PlayerEngineMode.AUTO, PlayerEngineMode.fromId("auto"))
        assertEquals(PlayerEngineMode.EXO_HARDWARE, PlayerEngineMode.fromId("exo_hw"))
        assertEquals(PlayerEngineMode.EXO_FFMPEG, PlayerEngineMode.fromId("exo_ffmpeg"))
        assertEquals(PlayerEngineMode.IJK_PLAYER, PlayerEngineMode.fromId("ijk"))
        assertEquals(PlayerEngineMode.IJK_PLAYER, PlayerEngineMode.fromId("IJK"))
        assertEquals(PlayerEngineMode.AUTO, PlayerEngineMode.fromId(null))
        assertEquals(PlayerEngineMode.AUTO, PlayerEngineMode.fromId("unknown_mode"))
    }

    @Test
    fun playerTrackInfo_formatsAudioMetadataCleanly() {
        val track = PlayerTrackInfo(
            id = "a_0_0",
            kind = TrackKind.AUDIO,
            groupIndex = 0,
            trackIndex = 0,
            label = "Main Audio",
            language = "ar",
            codec = "E-AC3",
            channelCount = 6,
            bitrateBps = 384_000,
            isSelected = true
        )
        val title = track.displayTitle
        assertTrue(title.contains("Main Audio"))
        assertTrue(title.contains("AR"))
        assertTrue(title.contains("E-AC3"))
        assertTrue(title.contains("5.1"))
        assertTrue(title.contains("384 kbps"))
    }

    @Test
    fun playerEngineState_computesResolutionAndDecoderBadgeForExoAndIjk() {
        val exoState = PlayerEngineState(
            engineLabel = "ExoPlayer + FFmpeg",
            videoWidth = 1920,
            videoHeight = 1080,
            isHardwareVideo = true,
            audioDecoderName = "FfmpegAudioRenderer"
        )
        assertEquals("1920x1080", exoState.resolutionLabel)
        assertEquals("HW + FFmpeg", exoState.decoderBadge)

        val ijkHw = PlayerEngineState(
            engineMode = PlayerEngineMode.IJK_PLAYER,
            engineLabel = "IJK Player",
            isHardwareVideo = true
        )
        assertEquals("IJK • HW", ijkHw.decoderBadge)

        val ijkSw = PlayerEngineState(
            engineMode = PlayerEngineMode.AUTO,
            engineLabel = "AUTO → IJK",
            didFailoverToIjk = true,
            isHardwareVideo = false
        )
        assertEquals("IJK • SW", ijkSw.decoderBadge)
    }

    @Test
    fun classifyPlaybackError_identifiesNetworkDecoderAndContainerCategories() {
        val behindLive = classifyPlaybackError(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW, null)
        assertTrue(behindLive.isBehindLiveWindow)
        assertTrue(behindLive.isRetryable)
        assertEquals(StreamErrorCategory.NETWORK, behindLive.category)

        val timeout = classifyPlaybackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, null)
        assertTrue(timeout.isRetryable)
        assertFalse(timeout.isDecoderIssue)
        assertEquals(StreamErrorCategory.NETWORK, timeout.category)

        val decoderFail = classifyPlaybackError(PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED, null)
        assertTrue(decoderFail.isDecoderIssue)
        assertFalse(decoderFail.isRetryable)
        assertEquals(StreamErrorCategory.DECODER, decoderFail.category)

        val malformed = classifyPlaybackError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, null)
        assertFalse(malformed.isRetryable)
        assertFalse(malformed.isDecoderIssue)
        assertEquals(StreamErrorCategory.CONTAINER_FORMAT, malformed.category)
    }

    @Test
    fun shouldAutoFailoverToIjk_switchesOnlyOnCodecOrContainerAndNeverOnNetworkOrLoop() {
        // Eligible failures in AUTO mode
        assertTrue(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.DECODER, false, true))
        assertTrue(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.CONTAINER_FORMAT, false, true))
        assertTrue(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.UNKNOWN, false, true))

        // Must NEVER switch on transient network drops or normal state
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.NETWORK, false, true))
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.NONE, false, true))

        // Must NEVER enter an infinite switch loop once already failed over
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.DECODER, true, true))
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.CONTAINER_FORMAT, true, true))

        // Must NEVER switch if IJK libs unavailable or user pinned a manual engine mode
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.AUTO, StreamErrorCategory.DECODER, false, false))
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.EXO_HARDWARE, StreamErrorCategory.DECODER, false, true))
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.EXO_FFMPEG, StreamErrorCategory.DECODER, false, true))
        assertFalse(shouldAutoFailoverToIjk(PlayerEngineMode.IJK_PLAYER, StreamErrorCategory.DECODER, false, true))
    }

    @Test
    fun playerMediaRequest_preservesUrlHeadersAndResumePosition() {
        val headers = mapOf("User-Agent" to "ESMAX-TV/1.0", "Referer" to "https://iptv.example.com/")
        val req = PlayerMediaRequest(
            url = "https://cdn.example.com/live/stream.ts",
            isLive = false,
            startPositionMs = 42_500L,
            headers = headers
        )
        assertEquals("https://cdn.example.com/live/stream.ts", req.url)
        assertEquals(42_500L, req.startPositionMs)
        assertEquals("ESMAX-TV/1.0", req.headers["User-Agent"])
        assertEquals("https://iptv.example.com/", req.headers["Referer"])
    }
}
