package com.example

import com.example.data.remote.NetworkClientFactory
import com.example.data.remote.XtreamAuthResponse
import com.example.ui.theme.AppTheme
import com.example.ui.theme.paletteFor
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun appTheme_resolvesAllThreeThemes_andFallsBackToSpacial() {
    assertEquals(AppTheme.ALGERIE, AppTheme.fromId("algerie"))
    assertEquals(AppTheme.GOLDY, AppTheme.fromId("GOLDY"))
    assertEquals(AppTheme.SPACIAL, AppTheme.fromId("spacial"))
    assertEquals(AppTheme.SPACIAL, AppTheme.fromId(null))
    assertEquals(AppTheme.SPACIAL, AppTheme.fromId("unknown"))

    val algerie = paletteFor(AppTheme.ALGERIE)
    val goldy = paletteFor(AppTheme.GOLDY)
    val spacial = paletteFor(AppTheme.SPACIAL)

    assertNotEquals(algerie.midnightBg, goldy.midnightBg)
    assertNotEquals(algerie.midnightBg, spacial.midnightBg)
    assertNotEquals(goldy.midnightBg, spacial.midnightBg)
    assertNotEquals(algerie.electricCyan, goldy.electricCyan)
  }

  @Test
  fun embeddedHost_normalizesCorrectly() {
    assertEquals("http://sv.tirav.net:8080", NetworkClientFactory.EMBEDDED_SERVER_HOST)
    assertEquals(
      "http://sv.tirav.net:8080/",
      NetworkClientFactory.normalizeBaseUrl(NetworkClientFactory.EMBEDDED_SERVER_HOST)
    )
  }

  @Test
  fun xtreamAuthResponse_parsesAuthAndStatusCleanly() {
    val adapter = NetworkClientFactory.sharedMoshi.adapter(XtreamAuthResponse::class.java)
    val validJson = """{"user_info":{"username":"demoUser","auth":1,"status":"Active","max_connections":2}}"""
    val invalidJson = """{"user_info":{"username":"","auth":0,"status":"Disabled"}}"""

    val valid = adapter.fromJson(validJson)
    assertNotNull(valid?.userInfo)
    assertEquals("demoUser", valid?.userInfo?.username)
    assertEquals("1", valid?.userInfo?.auth)
    assertEquals("Active", valid?.userInfo?.status)
    assertEquals("2", valid?.userInfo?.maxConnections)

    val invalid = adapter.fromJson(invalidJson)
    assertEquals("0", invalid?.userInfo?.auth)
    assertEquals("Disabled", invalid?.userInfo?.status)
  }
}
