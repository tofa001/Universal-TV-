package com.example

import com.example.data.local.ChannelEntity
import com.example.data.local.ContentType
import com.example.data.local.PlaylistSourceEntity
import com.example.data.local.SourceType
import com.example.data.remote.M3uParser
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.XtreamAuthResponse
import com.example.data.remote.XtreamLiveStreamDto
import com.example.data.remote.XtreamStreamParser
import com.squareup.moshi.Types
import kotlinx.coroutines.runBlocking
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class M3uAndXmltvParserTest {

    @Test
    fun parseM3uPlaylist_extractsEpgUrlCategoriesAndChannels() {
        val sampleM3u = """
            #EXTM3U url-tvg="https://epg.example.com/guide.xml.gz"
            #EXTINF:-1 tvg-id="bbc1.uk" tvg-logo="https://img.example.com/bbc.png" group-title="UK Sports & News",BBC One HD
            http://stream.example.com/live/bbc1.m3u8
            #EXTINF:-1 tvg-id="vod1" group-title="Action Movies",Cosmic Horizon (2025)
            http://stream.example.com/movie/user/pass/101.mp4
            #EXTINF:-1 tvg-id="adult1" group-title="Adults 18+",Late Night Channel
            http://stream.example.com/live/adult1.m3u8
        """.trimIndent()

        val parsed = M3uParser.parse(1L, ByteArrayInputStream(sampleM3u.toByteArray()))

        assertEquals("https://epg.example.com/guide.xml.gz", parsed.detectedEpgUrl)
        assertEquals(3, parsed.channels.size)

        val bbc = parsed.channels[0]
        assertEquals("BBC One HD", bbc.name)
        assertEquals("bbc1.uk", bbc.epgChannelId)
        assertEquals(ContentType.LIVE, bbc.contentType)
        assertEquals("UK Sports & News", bbc.categoryName)

        val movie = parsed.channels[1]
        assertEquals(ContentType.MOVIE, movie.contentType)

        val adultCat = parsed.categories.first { it.name == "Adults 18+" }
        assertTrue(adultCat.isAdultHint)
    }

    @Test
    fun moshiFlexibleStringAdapter_handlesMixedXtreamJsonTypes() {
        val authJson = """
            {
              "user_info": {
                "username": "test",
                "status": "Active",
                "exp_date": 1713139200,
                "is_trial": 0,
                "active_cons": "1",
                "max_connections": 2
              }
            }
        """.trimIndent()
        val authAdapter = NetworkClientFactory.sharedMoshi.adapter(XtreamAuthResponse::class.java)
        val auth = authAdapter.fromJson(authJson)!!
        assertEquals("test", auth.userInfo?.username)
        assertEquals("1713139200", auth.userInfo?.expDate)
        assertEquals("2", auth.userInfo?.maxConnections)

        val streamsJson = """
            [
              {"num": 1, "name": "News HD", "stream_id": 5021, "category_id": 12, "epg_channel_id": null}
            ]
        """.trimIndent()
        val listType = Types.newParameterizedType(List::class.java, XtreamLiveStreamDto::class.java)
        val listAdapter = NetworkClientFactory.sharedMoshi.adapter<List<XtreamLiveStreamDto>>(listType)
        val streams = listAdapter.fromJson(streamsJson)!!
        assertEquals(1, streams.size)
        assertEquals("5021", streams[0].streamId)
        assertEquals("12", streams[0].categoryId)
        assertEquals("", streams[0].epgChannelId)
    }

    @Test
    fun xtreamStreamParser_streamsBatchesAndHandlesMixedJsonTypesSafely() = runBlocking {
        val src = PlaylistSourceEntity(
            id = 7L,
            name = "Panel",
            type = SourceType.XTREAM,
            serverUrl = "http://panel.test:8080/",
            username = "u1",
            password = "p1"
        )

        val catJson = """[{"category_id": 10, "category_name": "Sports HD"}, {"category_id": "20", "category_name": null}]"""
        val cats = XtreamStreamParser.parseCategories(
            Buffer().writeUtf8(catJson),
            src.id,
            ContentType.LIVE,
            "Live"
        )
        assertEquals(2, cats.size)
        assertEquals("Sports HD", cats[0].name)
        assertEquals("Live", cats[1].name)

        val catMap = cats.associate { it.categoryId to it.name }
        val liveJson = """
            [
              {"num": 1, "name": "beIN 1", "stream_id": 101, "category_id": 10, "epg_channel_id": null, "extra_obj": {"a": 1}},
              {"num": "2", "name": "News", "stream_id": "102", "category_id": "20", "stream_icon": "http://logo/n.png"},
              {"num": 3, "name": "Docs", "stream_id": 103, "category_id": 10}
            ]
        """.trimIndent()

        val batches = mutableListOf<List<ChannelEntity>>()
        val totalLive = XtreamStreamParser.streamLiveChannels(
            source = Buffer().writeUtf8(liveJson),
            playlistSource = src,
            format = "m3u8",
            catNameById = catMap,
            favIds = setOf("7_LIVE_102"),
            batchSize = 2
        ) { batch ->
            batches.add(batch)
        }
        assertEquals(3, totalLive)
        assertEquals(2, batches.size)
        assertEquals("http://panel.test:8080/live/u1/p1/101.m3u8", batches[0][0].streamUrl)
        assertEquals("Sports HD", batches[0][0].categoryName)
        assertTrue(batches[0][1].isFavorite)

        // Non-array response should not crash
        val invalidCount = XtreamStreamParser.streamVodChannels(
            source = Buffer().writeUtf8("""{"error":"disabled"}"""),
            playlistSource = src,
            catNameById = emptyMap(),
            favIds = emptySet()
        ) {}
        assertEquals(0, invalidCount)
    }
}
