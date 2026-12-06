package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import com.example.data.remote.NetworkClientFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
object PlaybackDataSourceFactory {

    const val DEFAULT_USER_AGENT = "UniversalTV-IPTV/1.0 (Android)"

    /**
     * Shares OkHttp's connection pool & TLS configuration from NetworkClientFactory
     * without HttpLoggingInterceptor overhead on high-throughput video TS/HLS segments.
     */
    val streamingOkHttpClient: OkHttpClient by lazy {
        NetworkClientFactory.sharedOkHttpClient.newBuilder()
            .apply { interceptors().clear() }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun createOkHttpDataSourceFactory(
        userAgent: String = DEFAULT_USER_AGENT,
        headers: Map<String, String> = emptyMap()
    ): OkHttpDataSource.Factory {
        return OkHttpDataSource.Factory(streamingOkHttpClient)
            .setUserAgent(userAgent)
            .apply {
                if (headers.isNotEmpty()) {
                    setDefaultRequestProperties(headers)
                }
            }
    }

    fun createDataSourceFactory(
        context: Context,
        userAgent: String = DEFAULT_USER_AGENT,
        headers: Map<String, String> = emptyMap()
    ): DataSource.Factory {
        val okHttpFactory = createOkHttpDataSourceFactory(userAgent, headers)
        return DefaultDataSource.Factory(context.applicationContext, okHttpFactory)
    }

    fun createLoadControl(profile: PlayerBufferProfile): DefaultLoadControl {
        val builder = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.bufferForPlaybackMs,
                profile.bufferForPlaybackAfterRebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)

        if (profile.backBufferDurationMs > 0) {
            builder.setBackBuffer(profile.backBufferDurationMs, /* retainBackBufferFromKeyframe = */ false)
        }
        return builder.build()
    }

    fun createRenderersFactory(
        context: Context,
        preference: DecoderPreference = DecoderPreference.HARDWARE_FIRST
    ): DefaultRenderersFactory {
        val extMode = when (preference) {
            DecoderPreference.HARDWARE_ONLY -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
            DecoderPreference.HARDWARE_FIRST -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            DecoderPreference.FFMPEG_PREFER -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
        }
        return DefaultRenderersFactory(context.applicationContext)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(extMode)
    }

    fun isFfmpegAvailable(): Boolean = runCatching {
        FfmpegLibrary.isAvailable()
    }.getOrDefault(false)
}
