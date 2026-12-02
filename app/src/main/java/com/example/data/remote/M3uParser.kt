package com.example.data.remote

import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader

data class ParsedM3uPlaylist(
    val detectedEpgUrl: String,
    val categories: List<CategoryEntity>,
    val channels: List<ChannelEntity>
)

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)=["']([^"']*)["']""")
    @PublishedApi internal val nonAlnumRegex = Regex("[^a-z0-9]")
    private val adultKeywords = listOf("adult", "xxx", "18+", "+18", "porn", "erotic", "nsfw")

    fun isAdultCategory(name: String): Boolean {
        val lower = name.lowercase()
        return adultKeywords.any { lower.contains(it) }
    }

    fun parse(sourceId: Long, inputStream: InputStream): ParsedM3uPlaylist {
        val categories = ArrayList<CategoryEntity>(64)
        val channels = ArrayList<ChannelEntity>(512)
        var detectedEpg = ""
        parseStreaming(
            sourceId = sourceId,
            inputStream = inputStream,
            batchSize = 1000,
            onEpgDetected = { detectedEpg = it },
            onNewCategory = { categories.add(it) },
            onChannelBatch = { batch -> channels.addAll(batch) }
        )
        return ParsedM3uPlaylist(
            detectedEpgUrl = detectedEpg,
            categories = categories,
            channels = channels
        )
    }

    inline fun parseStreaming(
        sourceId: Long,
        inputStream: InputStream,
        favIds: Set<String> = emptySet(),
        batchSize: Int = 500,
        onEpgDetected: (String) -> Unit = {},
        onNewCategory: (CategoryEntity) -> Unit = {},
        onChannelBatch: (List<ChannelEntity>) -> Unit
    ): Int {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 32 * 1024)
        var detectedEpgUrl = ""
        val seenCategories = HashSet<String>(128)
        val catIdByGroupAndType = HashMap<String, String>(128)
        var categoryCount = 0
        val batch = ArrayList<ChannelEntity>(batchSize)

        var pendingName = ""
        var pendingTvgId = ""
        var pendingLogo = ""
        var pendingGroup = "General"
        var hasPendingExtInf = false
        var indexCounter = 0

        reader.use { br ->
            while (true) {
                val rawLine = br.readLine() ?: break
                val line = rawLine.trim()
                if (line.isEmpty()) continue

                when {
                    line.startsWith("#EXTM3U", ignoreCase = true) -> {
                        val attrs = parseAttributes(line)
                        val tvgUrl = attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: ""
                        if (tvgUrl.isNotBlank() && detectedEpgUrl.isBlank()) {
                            detectedEpgUrl = tvgUrl.split(",").firstOrNull()?.trim().orEmpty()
                            if (detectedEpgUrl.isNotBlank()) {
                                onEpgDetected(detectedEpgUrl)
                            }
                        }
                    }

                    line.startsWith("#EXTINF", ignoreCase = true) -> {
                        val attrs = parseAttributes(line)
                        pendingTvgId = attrs["tvg-id"].orEmpty()
                        pendingLogo = attrs["tvg-logo"].orEmpty()
                        pendingGroup = attrs["group-title"]?.takeIf { it.isNotBlank() } ?: "General"
                        val commaIdx = line.lastIndexOf(',')
                        val rawTitle = if (commaIdx >= 0 && commaIdx + 1 < line.length) {
                            line.substring(commaIdx + 1).trim()
                        } else {
                            ""
                        }
                        pendingName = rawTitle.ifBlank {
                            attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: "Channel ${indexCounter + 1}"
                        }
                        hasPendingExtInf = true
                    }

                    line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                        val grp = line.substringAfter(":").trim()
                        if (grp.isNotBlank()) pendingGroup = grp
                    }

                    line.startsWith("#") -> {
                        // Ignore other directives (#EXTVLCOPT, comments, etc.)
                    }

                    else -> {
                        if (hasPendingExtInf && (line.startsWith("http://", true) ||
                                    line.startsWith("https://", true) ||
                                    line.startsWith("rtsp://", true) ||
                                    line.startsWith("rtmp://", true))
                        ) {
                            indexCounter++
                            val contentType = classifyContentType(pendingGroup, line)
                            val cacheKey = "$contentType\u0000$pendingGroup"
                            val catId = catIdByGroupAndType.getOrPut(cacheKey) {
                                "${contentType}_${pendingGroup.lowercase().replace(nonAlnumRegex, "_")}"
                            }
                            val compositeCatKey = "${sourceId}_${contentType}_$catId"

                            if (seenCategories.add(compositeCatKey)) {
                                onNewCategory(
                                    CategoryEntity(
                                        id = compositeCatKey,
                                        sourceId = sourceId,
                                        categoryId = catId,
                                        name = pendingGroup,
                                        contentType = contentType,
                                        isAdultHint = isAdultCategory(pendingGroup),
                                        sortOrder = categoryCount++
                                    )
                                )
                            }

                            val streamId = "m3u_$indexCounter"
                            val channelId = "${sourceId}_${contentType}_$streamId"
                            batch.add(
                                ChannelEntity(
                                    id = channelId,
                                    sourceId = sourceId,
                                    streamId = streamId,
                                    name = pendingName,
                                    streamUrl = line,
                                    logoUrl = pendingLogo,
                                    categoryId = catId,
                                    categoryName = pendingGroup,
                                    contentType = contentType,
                                    epgChannelId = pendingTvgId.ifBlank { pendingName },
                                    streamNumber = indexCounter,
                                    isFavorite = favIds.contains(channelId)
                                )
                            )
                            if (batch.size >= batchSize) {
                                onChannelBatch(batch.toList())
                                batch.clear()
                            }
                        }
                        hasPendingExtInf = false
                        pendingName = ""
                        pendingTvgId = ""
                        pendingLogo = ""
                        pendingGroup = "General"
                    }
                }
            }
        }

        if (batch.isNotEmpty()) {
            onChannelBatch(batch.toList())
            batch.clear()
        }
        return indexCounter
    }

    @PublishedApi
    internal fun parseAttributes(line: String): Map<String, String> {
        val map = HashMap<String, String>()
        attrRegex.findAll(line).forEach { match ->
            map[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
        }
        return map
    }

    @PublishedApi
    internal fun classifyContentType(groupTitle: String, url: String): String {
        val lowerGroup = groupTitle.lowercase()
        val lowerUrl = url.lowercase()
        return when {
            lowerUrl.contains("/series/") ||
                lowerGroup.contains("series") ||
                lowerGroup.contains("tv show") ||
                lowerGroup.contains("مسلسلات") -> ContentType.SERIES

            lowerUrl.contains("/movie/") ||
                lowerUrl.endsWith(".mp4") ||
                lowerUrl.endsWith(".mkv") ||
                lowerUrl.endsWith(".avi") ||
                lowerGroup.contains("movie") ||
                lowerGroup.contains("vod") ||
                lowerGroup.contains("film") ||
                lowerGroup.contains("أفلام") ||
                lowerGroup.contains("افلام") -> ContentType.MOVIE

            else -> ContentType.LIVE
        }
    }
}
