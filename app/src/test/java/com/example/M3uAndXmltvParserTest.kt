package com.example

import com.example.data.local.ContentType
import com.example.data.remote.M3uParser
import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.XtreamAuthResponse
import com.example.data.remote.XtreamLiveStreamDto
import com.squareup.moshi.Types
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
}
