package com.example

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
}
