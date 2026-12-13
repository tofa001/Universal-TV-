package com.example.player

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.media3.common.PlaybackException
import com.example.R

enum class PlayerEngineMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    @StringRes val labelRes: Int,
    @StringRes val shortLabelRes: Int,
    @StringRes val descriptionRes: Int
) {
    AUTO(
        id = "auto",
        label = "AUTO (Exo + IJK)",
        shortLabel = "AUTO",
        description = "Starts on ExoPlayer + FFmpeg; switches to IJK on codec or format failures",
        labelRes = R.string.engine_auto_label,
        shortLabelRes = R.string.engine_auto_short,
        descriptionRes = R.string.engine_auto_desc
    ),
    EXO_HARDWARE(
        id = "exo_hw",
        label = "ExoPlayer (Hardware)",
        shortLabel = "Exo HW",
        description = "Media3 ExoPlayer using device hardware MediaCodec decoders",
        labelRes = R.string.engine_exo_hw_label,
        shortLabelRes = R.string.engine_exo_hw_short,
        descriptionRes = R.string.engine_exo_hw_desc
    ),
    EXO_FFMPEG(
        id = "exo_ffmpeg",
        label = "ExoPlayer + FFmpeg",
        shortLabel = "Exo + FFmpeg",
        description = "Media3 ExoPlayer with FFmpeg audio decoder extension",
        labelRes = R.string.engine_exo_ffmpeg_label,
        shortLabelRes = R.string.engine_exo_ffmpeg_short,
        descriptionRes = R.string.engine_exo_ffmpeg_desc
    ),
    IJK_PLAYER(
        id = "ijk",
        label = "IJK Player",
        shortLabel = "IJK",
        description = "IJK Player (FFmpeg 5 + OpenSSL 3 + MediaCodec) for tough TS/IPTV streams",
        labelRes = R.string.engine_ijk_label,
        shortLabelRes = R.string.engine_ijk_short,
        descriptionRes = R.string.engine_ijk_desc
    );

    fun localizedLabel(context: Context): String = context.getString(labelRes)
    fun localizedShortLabel(context: Context): String = context.getString(shortLabelRes)
    fun localizedDescription(context: Context): String = context.getString(descriptionRes)

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    @Composable
    fun localizedShortLabel(): String = stringResource(shortLabelRes)

    @Composable
    fun localizedDescription(): String = stringResource(descriptionRes)

    companion object {
        fun fromId(id: String?): PlayerEngineMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

enum class PlayerBufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val bufferForPlaybackMs: Int,
    val bufferForPlaybackAfterRebufferMs: Int,
    val backBufferDurationMs: Int
) {
    LIVE(
        minBufferMs = 3_000,
        maxBufferMs = 15_000,
        bufferForPlaybackMs = 200,
        bufferForPlaybackAfterRebufferMs = 800,
        backBufferDurationMs = 2_000
    ),
    VOD(
        minBufferMs = 10_000,
        maxBufferMs = 45_000,
        bufferForPlaybackMs = 400,
        bufferForPlaybackAfterRebufferMs = 1_500,
        backBufferDurationMs = 10_000
    ),
    QUAD(
        minBufferMs = 2_500,
        maxBufferMs = 10_000,
        bufferForPlaybackMs = 250,
        bufferForPlaybackAfterRebufferMs = 900,
        backBufferDurationMs = 0
    )
}

enum class DecoderPreference(
    val id: String,
    val label: String,
    @StringRes val labelRes: Int
) {
    HARDWARE_ONLY("hw_only", "Hardware Only", R.string.decoder_hw_only),
    HARDWARE_FIRST("hw_first", "Hardware + FFmpeg Fallback", R.string.decoder_hw_first),
    FFMPEG_PREFER("ffmpeg_prefer", "FFmpeg Extension Priority", R.string.decoder_ffmpeg_prefer);

    @Composable
    fun localizedLabel(): String = stringResource(labelRes)

    companion object {
        fun fromId(id: String): DecoderPreference =
            entries.firstOrNull { it.id == id } ?: HARDWARE_FIRST
    }
}

data class PlayerMediaRequest(
    val url: String,
    val isLive: Boolean,
    val startPositionMs: Long = 0L,
    val bufferProfile: PlayerBufferProfile = if (isLive) PlayerBufferProfile.LIVE else PlayerBufferProfile.VOD,
    val headers: Map<String, String> = emptyMap()
)

enum class TrackKind {
    AUDIO,
    SUBTITLE
}

data class PlayerTrackInfo(
    val id: String,
    val kind: TrackKind,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val codec: String,
    val channelCount: Int = 0,
    val bitrateBps: Int = 0,
    val isSelected: Boolean = false,
    val isSupported: Boolean = true
) {
    val displayTitle: String
        get() = buildString {
            append(label.ifBlank { language.ifBlank { "Track ${trackIndex + 1}" } })
            val metaParts = buildList {
                if (language.isNotBlank() && !label.contains(language, ignoreCase = true)) {
                    add(language.uppercase())
                }
                if (codec.isNotBlank()) {
                    add(codec.uppercase())
                }
                if (kind == TrackKind.AUDIO && channelCount > 0) {
                    add(
                        when (channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> "${channelCount}ch"
                        }
                    )
                }
                if (bitrateBps > 0) {
                    add("${bitrateBps / 1000} kbps")
                }
            }
            if (metaParts.isNotEmpty()) {
                append(" • ")
                append(metaParts.joinToString(" • "))
            }
        }
}

enum class StreamErrorCategory {
    NONE,
    NETWORK,
    DECODER,
    CONTAINER_FORMAT,
    UNKNOWN
}

data class PlayerEngineState(
    val engineMode: PlayerEngineMode = PlayerEngineMode.AUTO,
    val engineLabel: String = "Media3 + FFmpeg",
    val didFailoverToIjk: Boolean = false,
    val ijkAvailable: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isRetrying: Boolean = false,
    val retryAttempt: Int = 0,
    val maxRetryAttempts: Int = 3,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val videoDecoderName: String = "",
    val audioDecoderName: String = "",
    val ffmpegAvailable: Boolean = false,
    val isHardwareVideo: Boolean = true,
    val decoderPreference: DecoderPreference = DecoderPreference.HARDWARE_FIRST,
    val audioTracks: List<PlayerTrackInfo> = emptyList(),
    val subtitleTracks: List<PlayerTrackInfo> = emptyList(),
    val subtitlesDisabled: Boolean = true,
    val errorMessage: String? = null,
    val errorCategory: StreamErrorCategory = StreamErrorCategory.NONE
) {
    val resolutionLabel: String
        get() = if (videoWidth > 0 && videoHeight > 0) "${videoWidth}x${videoHeight}" else ""

    val decoderBadge: String
        get() = buildString {
            if (engineLabel.contains("IJK", ignoreCase = true)) {
                append("IJK • ")
                append(if (isHardwareVideo) "HW" else "SW")
            } else {
                append(if (isHardwareVideo) "HW" else "SW")
                if (audioDecoderName.contains("ffmpeg", ignoreCase = true)) {
                    append(" + FFmpeg")
                }
            }
        }
}

data class ClassifiedStreamError(
    val userMessage: String,
    val isRetryable: Boolean,
    val isBehindLiveWindow: Boolean = false,
    val isDecoderIssue: Boolean = false,
    val category: StreamErrorCategory = StreamErrorCategory.UNKNOWN,
    @StringRes val messageRes: Int? = null
) {
    fun resolveMessage(context: Context): String =
        messageRes?.let { context.getString(it) } ?: userMessage
}

fun classifyPlaybackError(errorCode: Int, rawMessage: String?): ClassifiedStreamError {
    return when (errorCode) {
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> ClassifiedStreamError(
            userMessage = "Live stream drifted behind live edge. Resyncing...",
            isRetryable = true,
            isBehindLiveWindow = true,
            category = StreamErrorCategory.NETWORK,
            messageRes = R.string.err_behind_live_window
        )
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_TIMEOUT -> ClassifiedStreamError(
            userMessage = "Network timeout or unreachable IPTV server.",
            isRetryable = true,
            category = StreamErrorCategory.NETWORK,
            messageRes = R.string.err_network_timeout
        )
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> ClassifiedStreamError(
            userMessage = rawMessage ?: "Server rejected stream (HTTP error or expired token).",
            isRetryable = true,
            category = StreamErrorCategory.NETWORK,
            messageRes = if (rawMessage == null) R.string.err_bad_http_status else null
        )
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> ClassifiedStreamError(
            userMessage = "Stream connection interrupted.",
            isRetryable = true,
            category = StreamErrorCategory.NETWORK,
            messageRes = R.string.err_stream_interrupted
        )
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED -> ClassifiedStreamError(
            userMessage = "Codec or audio/video decoder failed on this stream.",
            isRetryable = false,
            isDecoderIssue = true,
            category = StreamErrorCategory.DECODER,
            messageRes = R.string.err_decoder_failed
        )
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> ClassifiedStreamError(
            userMessage = "Unsupported or malformed stream format (.m3u8 / .ts / container).",
            isRetryable = false,
            category = StreamErrorCategory.CONTAINER_FORMAT,
            messageRes = R.string.err_container_unsupported
        )
        else -> ClassifiedStreamError(
            userMessage = rawMessage ?: "Unable to play stream. Check network or stream format.",
            isRetryable = true,
            category = StreamErrorCategory.UNKNOWN,
            messageRes = if (rawMessage == null) R.string.err_playback_unknown else null
        )
    }
}

/**
 * Pure decision gate for ESMAX-style AUTO engine failover:
 * - Only runs in AUTO mode when IJK native libs are available and failover has not already run for this stream.
 * - NEVER switches engines for transient NETWORK drops (handled by backoff retries on ExoPlayer).
 * - Switches cleanly to IJK for DECODER, CONTAINER_FORMAT, or UNKNOWN playback failures.
 */
fun shouldAutoFailoverToIjk(
    mode: PlayerEngineMode,
    errorCategory: StreamErrorCategory,
    didFailoverForStream: Boolean,
    ijkAvailable: Boolean
): Boolean {
    if (mode != PlayerEngineMode.AUTO || !ijkAvailable || didFailoverForStream) return false
    return when (errorCategory) {
        StreamErrorCategory.DECODER,
        StreamErrorCategory.CONTAINER_FORMAT,
        StreamErrorCategory.UNKNOWN -> true
        StreamErrorCategory.NETWORK,
        StreamErrorCategory.NONE -> false
    }
}
