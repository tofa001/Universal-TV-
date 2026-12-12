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
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.data.remote.NetworkClientFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
object PlaybackDataSourceFactory {

    const val DEFAULT_USER_AGENT = "UniversalTV-IPTV/1.0 (Android)"
    private const val DNS_CACHE_TTL_MS = 5 * 60_000L

    private val warmupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedFfmpegAvailable: Boolean? = null

    private val dnsCache = ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()

    /**
     * Fast IPv4-first cached DNS resolver: eliminates 2-5s IPv6 blackhole stalls
     * and redundant DNS lookups on Xtream 302 redirects and rapid channel zapping.
     */
    private val fastIptvDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val now = System.currentTimeMillis()
            val cached = dnsCache[hostname]
            if (cached != null && (now - cached.first) < DNS_CACHE_TTL_MS && cached.second.isNotEmpty()) {
                return cached.second
            }
            val raw = Dns.SYSTEM.lookup(hostname)
            val sorted = if (raw.size > 1) {
                raw.sortedBy { if (it is Inet4Address) 0 else 1 }
            } else {
                raw
            }
            if (sorted.isNotEmpty()) {
                dnsCache[hostname] = now to sorted
            }
            return sorted
        }
    }

    /**
     * Shares OkHttp's connection pool & TLS configuration from NetworkClientFactory
     * without HttpLoggingInterceptor overhead on high-throughput video TS/HLS segments.
     */
    val streamingOkHttpClient: OkHttpClient by lazy {
        val fastDispatcher = Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = 16
        }
        NetworkClientFactory.sharedOkHttpClient.newBuilder()
            .apply { interceptors().clear() }
            .dispatcher(fastDispatcher)
            .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
            .dns(fastIptvDns)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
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

    /**
     * Reduces MPEG-TS timestamp search window from 112.8 KB to 28.2 KB (~150 TS packets)
     * so live .ts and extensionless Xtream streams lock onto audio/video frames immediately.
     */
    fun createExtractorsFactory(): DefaultExtractorsFactory =
        DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setTsExtractorTimestampSearchBytes(28_200)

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

    fun isFfmpegAvailable(): Boolean {
        cachedFfmpegAvailable?.let { return it }
        val ok = runCatching { FfmpegLibrary.isAvailable() }.getOrDefault(false)
        cachedFfmpegAvailable = ok
        return ok
    }

    fun cachedFfmpegAvailability(): Boolean? = cachedFfmpegAvailable

    fun warmupAsync() {
        warmupScope.launch {
            streamingOkHttpClient
            isFfmpegAvailable()
        }
    }
}
