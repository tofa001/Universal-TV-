package com.example.player

import android.content.Context
import android.view.View
import kotlinx.coroutines.flow.StateFlow

interface IptvPlayerEngine {
    val state: StateFlow<PlayerEngineState>

    fun createVideoView(context: Context): View

    fun updateVideoView(view: View, resizeMode: Int)

    fun load(request: PlayerMediaRequest)

    fun play()

    fun pause()

    fun togglePlayPause()

    fun seekTo(positionMs: Long)

    fun seekBy(deltaMs: Long)

    fun setVolume(volume: Float)

    fun selectAudioTrack(track: PlayerTrackInfo)

    fun selectSubtitleTrack(track: PlayerTrackInfo?)

    fun setDecoderPreference(preference: DecoderPreference)

    fun setEngineMode(mode: PlayerEngineMode) {}

    fun retry()

    fun pollProgress()

    fun release()
}
