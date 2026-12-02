package com.example.data.remote

import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.PlaylistSourceEntity
import com.squareup.moshi.JsonReader
import okio.BufferedSource

/**
 * Low-memory streaming JSON parser for large Xtream Codes catalogs.
 * Reads directly from OkHttp's BufferedSource without reflection or holding
 * tens of thousands of intermediate DTO objects in heap.
 */
object XtreamStreamParser {

    fun parseCategories(
        source: BufferedSource,
        sourceId: Long,
        contentType: String,
        defaultName: String
    ): List<CategoryEntity> {
        val categories = ArrayList<CategoryEntity>(64)
        val seenIds = HashSet<String>()
        val reader = JsonReader.of(source).apply { isLenient = true }
        reader.use {
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                return emptyList()
            }
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var catId = ""
                var catName = ""
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "category_id" -> catId = readFlexibleString(reader)
                        "category_name" -> catName = readFlexibleString(reader)
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()

                if (catId.isBlank()) continue
                val compositeId = "${sourceId}_${contentType}_$catId"
                if (seenIds.add(compositeId)) {
                    val resolvedName = catName.ifBlank { defaultName }
                    categories.add(
                        CategoryEntity(
                            id = compositeId,
                            sourceId = sourceId,
                            categoryId = catId,
                            name = resolvedName,
                            contentType = contentType,
                            isAdultHint = M3uParser.isAdultCategory(resolvedName),
                            sortOrder = categories.size
                        )
                    )
                }
            }
            reader.endArray()
        }
        return categories
    }

    suspend fun streamLiveChannels(
        source: BufferedSource,
        playlistSource: PlaylistSourceEntity,
        format: String,
        catNameById: Map<String, String>,
        favIds: Set<String>,
        batchSize: Int = 500,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Int {
        val ext = if (format == "ts") "ts" else "m3u8"
        val baseUrl = "${playlistSource.serverUrl}live/${playlistSource.username}/${playlistSource.password}/"
        val batch = ArrayList<ChannelEntity>(batchSize)
        var count = 0

        val reader = JsonReader.of(source).apply { isLenient = true }
        reader.use {
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                return 0
            }
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var num = ""
                var name = ""
                var streamId = ""
                var streamIcon = ""
                var epgChannelId = ""
                var categoryId = ""

                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "num" -> num = readFlexibleString(reader)
                        "name" -> name = readFlexibleString(reader)
                        "stream_id" -> streamId = readFlexibleString(reader)
                        "stream_icon" -> streamIcon = readFlexibleString(reader)
                        "epg_channel_id" -> epgChannelId = readFlexibleString(reader)
                        "category_id" -> categoryId = readFlexibleString(reader)
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()

                if (streamId.isBlank()) continue
                count++
                val id = "${playlistSource.id}_${ContentType.LIVE}_$streamId"
                batch.add(
                    ChannelEntity(
                        id = id,
                        sourceId = playlistSource.id,
                        streamId = streamId,
                        name = name.ifBlank { "Channel $count" },
                        streamUrl = "$baseUrl$streamId.$ext",
                        logoUrl = streamIcon,
                        categoryId = categoryId,
                        categoryName = catNameById[categoryId] ?: "Live TV",
                        contentType = ContentType.LIVE,
                        epgChannelId = epgChannelId.ifBlank { streamId },
                        containerExtension = ext,
                        streamNumber = num.toIntOrNull() ?: count,
                        isFavorite = favIds.contains(id)
                    )
                )
                if (batch.size >= batchSize) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
            reader.endArray()
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return count
    }

    suspend fun streamVodChannels(
        source: BufferedSource,
        playlistSource: PlaylistSourceEntity,
        catNameById: Map<String, String>,
        favIds: Set<String>,
        batchSize: Int = 500,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Int {
        val baseUrl = "${playlistSource.serverUrl}movie/${playlistSource.username}/${playlistSource.password}/"
        val batch = ArrayList<ChannelEntity>(batchSize)
        var count = 0

        val reader = JsonReader.of(source).apply { isLenient = true }
        reader.use {
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                return 0
            }
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var num = ""
                var name = ""
                var streamId = ""
                var streamIcon = ""
                var rating = ""
                var categoryId = ""
                var containerExt = ""

                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "num" -> num = readFlexibleString(reader)
                        "name" -> name = readFlexibleString(reader)
                        "stream_id" -> streamId = readFlexibleString(reader)
                        "stream_icon" -> streamIcon = readFlexibleString(reader)
                        "rating" -> rating = readFlexibleString(reader)
                        "category_id" -> categoryId = readFlexibleString(reader)
                        "container_extension" -> containerExt = readFlexibleString(reader)
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()

                if (streamId.isBlank()) continue
                count++
                val id = "${playlistSource.id}_${ContentType.MOVIE}_$streamId"
                val ext = containerExt.ifBlank { "mp4" }
                batch.add(
                    ChannelEntity(
                        id = id,
                        sourceId = playlistSource.id,
                        streamId = streamId,
                        name = name.ifBlank { "Movie $count" },
                        streamUrl = "$baseUrl$streamId.$ext",
                        logoUrl = streamIcon,
                        categoryId = categoryId,
                        categoryName = catNameById[categoryId] ?: "Movies",
                        contentType = ContentType.MOVIE,
                        containerExtension = ext,
                        rating = rating,
                        streamNumber = num.toIntOrNull() ?: count,
                        isFavorite = favIds.contains(id)
                    )
                )
                if (batch.size >= batchSize) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
            reader.endArray()
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return count
    }

    suspend fun streamSeriesChannels(
        source: BufferedSource,
        playlistSource: PlaylistSourceEntity,
        catNameById: Map<String, String>,
        favIds: Set<String>,
        batchSize: Int = 500,
        onBatch: suspend (List<ChannelEntity>) -> Unit
    ): Int {
        val batch = ArrayList<ChannelEntity>(batchSize)
        var count = 0

        val reader = JsonReader.of(source).apply { isLenient = true }
        reader.use {
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                return 0
            }
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                var num = ""
                var name = ""
                var seriesId = ""
                var cover = ""
                var plot = ""
                var rating = ""
                var releaseDate = ""
                var categoryId = ""

                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "num" -> num = readFlexibleString(reader)
                        "name" -> name = readFlexibleString(reader)
                        "series_id" -> seriesId = readFlexibleString(reader)
                        "cover" -> cover = readFlexibleString(reader)
                        "plot" -> plot = readFlexibleString(reader)
                        "rating" -> rating = readFlexibleString(reader)
                        "releaseDate" -> releaseDate = readFlexibleString(reader)
                        "category_id" -> categoryId = readFlexibleString(reader)
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()

                if (seriesId.isBlank()) continue
                count++
                val id = "${playlistSource.id}_${ContentType.SERIES}_$seriesId"
                batch.add(
                    ChannelEntity(
                        id = id,
                        sourceId = playlistSource.id,
                        streamId = seriesId,
                        name = name.ifBlank { "Series $count" },
                        streamUrl = "",
                        logoUrl = cover,
                        categoryId = categoryId,
                        categoryName = catNameById[categoryId] ?: "Series",
                        contentType = ContentType.SERIES,
                        rating = rating,
                        plot = plot,
                        year = releaseDate,
                        streamNumber = num.toIntOrNull() ?: count,
                        isFavorite = favIds.contains(id)
                    )
                )
                if (batch.size >= batchSize) {
                    onBatch(batch.toList())
                    batch.clear()
                }
            }
            reader.endArray()
        }
        if (batch.isNotEmpty()) {
            onBatch(batch.toList())
            batch.clear()
        }
        return count
    }

    private fun readFlexibleString(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonReader.Token.STRING -> reader.nextString().trim()
            JsonReader.Token.NUMBER -> reader.nextString().trim()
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
}
