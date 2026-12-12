package com.example.data.remote

import com.squareup.moshi.FromJson
import com.squareup.moshi.Json
import com.squareup.moshi.JsonQualifier
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.ToJson

@Retention(AnnotationRetention.RUNTIME)
@JsonQualifier
annotation class FlexibleString

class FlexibleStringAdapter {
    @FromJson
    @FlexibleString
    fun fromJson(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString()
            JsonReader.Token.NUMBER -> reader.nextString()
            JsonReader.Token.BOOLEAN -> reader.nextBoolean().toString()
            JsonReader.Token.NULL -> {
                reader.nextNull<Unit>()
                ""
            }
            else -> {
                reader.skipValue()
                ""
            }
        }
    }

    @ToJson
    fun toJson(writer: JsonWriter, @FlexibleString value: String?) {
        writer.value(value)
    }
}

data class XtreamAuthResponse(
    @Json(name = "user_info") val userInfo: XtreamUserInfo? = null,
    @Json(name = "server_info") val serverInfo: XtreamServerInfo? = null
)

data class XtreamUserInfo(
    @FlexibleString val username: String = "",
    @FlexibleString val auth: String = "",
    @FlexibleString val status: String = "",
    @Json(name = "exp_date") @FlexibleString val expDate: String = "",
    @Json(name = "is_trial") @FlexibleString val isTrial: String = "0",
    @Json(name = "active_cons") @FlexibleString val activeCons: String = "0",
    @Json(name = "max_connections") @FlexibleString val maxConnections: String = "1",
    @FlexibleString val message: String = ""
)

data class XtreamServerInfo(
    @FlexibleString val url: String = "",
    @FlexibleString val port: String = "",
    @Json(name = "https_port") @FlexibleString val httpsPort: String = "",
    @Json(name = "server_protocol") @FlexibleString val serverProtocol: String = "http",
    @FlexibleString val timezone: String = ""
)

data class XtreamCategoryDto(
    @Json(name = "category_id") @FlexibleString val categoryId: String = "",
    @Json(name = "category_name") @FlexibleString val categoryName: String = "",
    @Json(name = "parent_id") @FlexibleString val parentId: String = "0"
)

data class XtreamLiveStreamDto(
    @FlexibleString val num: String = "0",
    @FlexibleString val name: String = "",
    @Json(name = "stream_id") @FlexibleString val streamId: String = "",
    @Json(name = "stream_icon") @FlexibleString val streamIcon: String = "",
    @Json(name = "epg_channel_id") @FlexibleString val epgChannelId: String = "",
    @Json(name = "category_id") @FlexibleString val categoryId: String = "",
    @Json(name = "tv_archive") @FlexibleString val tvArchive: String = "0"
)

data class XtreamVodStreamDto(
    @FlexibleString val num: String = "0",
    @FlexibleString val name: String = "",
    @Json(name = "stream_id") @FlexibleString val streamId: String = "",
    @Json(name = "stream_icon") @FlexibleString val streamIcon: String = "",
    @FlexibleString val rating: String = "",
    @Json(name = "category_id") @FlexibleString val categoryId: String = "",
    @Json(name = "container_extension") @FlexibleString val containerExtension: String = "mp4"
)

data class XtreamSeriesDto(
    @FlexibleString val num: String = "0",
    @FlexibleString val name: String = "",
    @Json(name = "series_id") @FlexibleString val seriesId: String = "",
    @FlexibleString val cover: String = "",
    @FlexibleString val plot: String = "",
    @FlexibleString val rating: String = "",
    @Json(name = "releaseDate") @FlexibleString val releaseDate: String = "",
    @Json(name = "category_id") @FlexibleString val categoryId: String = ""
)

data class XtreamVodInfoResponse(
    val info: XtreamVodDetailInfo? = null
)

data class XtreamVodDetailInfo(
    @FlexibleString val plot: String = "",
    @FlexibleString val genre: String = "",
    @FlexibleString val director: String = "",
    @FlexibleString val cast: String = "",
    @Json(name = "releasedate") @FlexibleString val releaseDate: String = "",
    @FlexibleString val duration: String = "",
    @FlexibleString val rating: String = "",
    @Json(name = "movie_image") @FlexibleString val movieImage: String = ""
)

data class XtreamSeriesInfoResponse(
    val info: XtreamSeriesDetailInfo? = null,
    val episodes: Map<String, List<XtreamEpisodeDto>>? = null
)

data class XtreamSeriesDetailInfo(
    @FlexibleString val name: String = "",
    @FlexibleString val cover: String = "",
    @FlexibleString val plot: String = "",
    @FlexibleString val genre: String = "",
    @FlexibleString val rating: String = "",
    @Json(name = "releaseDate") @FlexibleString val releaseDate: String = ""
)

data class XtreamEpisodeDto(
    @FlexibleString val id: String = "",
    @Json(name = "episode_num") @FlexibleString val episodeNum: String = "1",
    @FlexibleString val title: String = "",
    @Json(name = "container_extension") @FlexibleString val containerExtension: String = "mp4",
    @FlexibleString val season: String = "1"
)

data class XtreamShortEpgResponse(
    @Json(name = "epg_listings") val epgListings: List<XtreamShortEpgItem>? = null
)

data class XtreamShortEpgItem(
    @FlexibleString val id: String = "",
    @FlexibleString val title: String = "",
    @FlexibleString val description: String = "",
    @FlexibleString val start: String = "",
    @FlexibleString val end: String = "",
    @Json(name = "start_timestamp") @FlexibleString val startTimestamp: String = "",
    @Json(name = "stop_timestamp") @FlexibleString val stopTimestamp: String = ""
)
