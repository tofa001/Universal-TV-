package com.example.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.example.R

enum class AppTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    @StringRes val nameRes: Int,
    @StringRes val subtitleRes: Int
) {
    ALGERIE(
        id = "algerie",
        displayName = "Algérie",
        subtitle = "Emerald Green, White & Red",
        nameRes = R.string.theme_algerie_name,
        subtitleRes = R.string.theme_algerie_sub
    ),
    GOLDY(
        id = "goldy",
        displayName = "Goldy",
        subtitle = "Luxury 24K Gold",
        nameRes = R.string.theme_goldy_name,
        subtitleRes = R.string.theme_goldy_sub
    ),
    SPACIAL(
        id = "spacial",
        displayName = "Spacial",
        subtitle = "Deep Space Cosmos",
        nameRes = R.string.theme_spacial_name,
        subtitleRes = R.string.theme_spacial_sub
    );

    fun localizedName(context: Context): String = context.getString(nameRes)

    fun localizedSubtitle(context: Context): String = context.getString(subtitleRes)

    @Composable
    fun localizedName(): String = stringResource(nameRes)

    @Composable
    fun localizedSubtitle(): String = stringResource(subtitleRes)

    companion object {
        fun fromId(id: String?): AppTheme {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SPACIAL
        }
    }
}

data class AppPalette(
    val midnightBg: Color,
    val deepNavyBg: Color,
    val bgRadialTop: Color,
    val bgDotColor: Color,
    val bgGlowAccent: Color,
    val navySurface: Color,
    val navySurfaceElevated: Color,
    val navyBorder: Color,
    val electricCyan: Color,
    val broadcastBlue: Color,
    val liveBlueTop: Color,
    val liveBlueStart: Color,
    val liveBlueEnd: Color,
    val moviesCrimson: Color,
    val moviesCrimsonDark: Color,
    val seriesAmber: Color,
    val seriesAmberDark: Color,
    val liveEmerald: Color,
    val goldHighlight: Color,
    val lockRose: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val glassOverlay: Color,
    val scrimDark: Color
)

// 1) Spacial — Outer Space Deep Cosmos & Electric Starlight
val SpacialPalette = AppPalette(
    midnightBg = Color(0xFF040917),
    deepNavyBg = Color(0xFF08122E),
    bgRadialTop = Color(0xFF102863),
    bgDotColor = Color(0x287DD3FC),
    bgGlowAccent = Color(0x2800D4FF),
    navySurface = Color(0xFF0E1D45),
    navySurfaceElevated = Color(0xFF162C66),
    navyBorder = Color(0xFF284691),
    electricCyan = Color(0xFF00D4FF),
    broadcastBlue = Color(0xFF1976FF),
    liveBlueTop = Color(0xFF153E99),
    liveBlueStart = Color(0xFF0C2A6B),
    liveBlueEnd = Color(0xFF07163B),
    moviesCrimson = Color(0xFFE50914),
    moviesCrimsonDark = Color(0xFF9B050D),
    seriesAmber = Color(0xFFFF8F00),
    seriesAmberDark = Color(0xFFD84315),
    liveEmerald = Color(0xFF00E676),
    goldHighlight = Color(0xFFFFC107),
    lockRose = Color(0xFFFF4D6D),
    textPrimary = Color(0xFFF8FAFF),
    textSecondary = Color(0xFFB4C3E3),
    textMuted = Color(0xFF7B8DB8),
    glassOverlay = Color(0xCC09132E),
    scrimDark = Color(0xAA030712)
)

// 2) Algérie — Inspired by the Algerian Flag (Emerald Green #006233, Pearl White #FFFFFF, Crescent Red #D21034)
val AlgeriePalette = AppPalette(
    midnightBg = Color(0xFF03140C),
    deepNavyBg = Color(0xFF062114),
    bgRadialTop = Color(0xFF0B4227),
    bgDotColor = Color(0x26FFFFFF),
    bgGlowAccent = Color(0x2AD21034),
    navySurface = Color(0xFF0A2B1B),
    navySurfaceElevated = Color(0xFF113F28),
    navyBorder = Color(0xFF22754C),
    electricCyan = Color(0xFF18E07B),
    broadcastBlue = Color(0xFF007A3D),
    liveBlueTop = Color(0xFF008A45),
    liveBlueStart = Color(0xFF006233),
    liveBlueEnd = Color(0xFF032314),
    moviesCrimson = Color(0xFFD21034),
    moviesCrimsonDark = Color(0xFF8C0921),
    seriesAmber = Color(0xFF0E7C5B),
    seriesAmberDark = Color(0xFF064B37),
    liveEmerald = Color(0xFF22E584),
    goldHighlight = Color(0xFFF8FAFC),
    lockRose = Color(0xFFFF385C),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFD3ECE0),
    textMuted = Color(0xFF8AB5A0),
    glassOverlay = Color(0xCC062114),
    scrimDark = Color(0xAA021009)
)

// 3) Goldy — Luxury Obsidian & 24K Gold
val GoldyPalette = AppPalette(
    midnightBg = Color(0xFF090703),
    deepNavyBg = Color(0xFF130F05),
    bgRadialTop = Color(0xFF2C2108),
    bgDotColor = Color(0x28FFD54F),
    bgGlowAccent = Color(0x2EFFC107),
    navySurface = Color(0xFF1A1408),
    navySurfaceElevated = Color(0xFF281F0C),
    navyBorder = Color(0xFF6B521A),
    electricCyan = Color(0xFFFFD54F),
    broadcastBlue = Color(0xFF9E6805),
    liveBlueTop = Color(0xFF8A5D0A),
    liveBlueStart = Color(0xFF5A3C06),
    liveBlueEnd = Color(0xFF1B1303),
    moviesCrimson = Color(0xFFB45309),
    moviesCrimsonDark = Color(0xFF6C2E04),
    seriesAmber = Color(0xFFD97706),
    seriesAmberDark = Color(0xFF78350F),
    liveEmerald = Color(0xFF34D399),
    goldHighlight = Color(0xFFFFE066),
    lockRose = Color(0xFFFB7185),
    textPrimary = Color(0xFFFFFBEB),
    textSecondary = Color(0xFFE6D5A7),
    textMuted = Color(0xFFA38F5C),
    glassOverlay = Color(0xCC130F05),
    scrimDark = Color(0xAA070502)
)

fun paletteFor(theme: AppTheme): AppPalette = when (theme) {
    AppTheme.ALGERIE -> AlgeriePalette
    AppTheme.GOLDY -> GoldyPalette
    AppTheme.SPACIAL -> SpacialPalette
}

val LocalAppTheme = staticCompositionLocalOf { AppTheme.SPACIAL }
val LocalAppPalette = staticCompositionLocalOf { SpacialPalette }

val MidnightBg: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.midnightBg
val DeepNavyBg: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.deepNavyBg
val NavySurface: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.navySurface
val NavySurfaceElevated: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.navySurfaceElevated
val NavyBorder: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.navyBorder

val ElectricCyan: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.electricCyan
val BroadcastBlue: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.broadcastBlue
val LiveBlueStart: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.liveBlueStart
val LiveBlueEnd: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.liveBlueEnd

val MoviesCrimson: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.moviesCrimson
val MoviesCrimsonDark: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.moviesCrimsonDark

val SeriesAmber: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.seriesAmber
val SeriesAmberDark: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.seriesAmberDark

val LiveEmerald: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.liveEmerald
val GoldHighlight: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.goldHighlight
val LockRose: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.lockRose

val TextPrimary: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.textPrimary
val TextSecondary: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.textSecondary
val TextMuted: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.textMuted
val GlassOverlay: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.glassOverlay
val ScrimDark: Color @Composable @ReadOnlyComposable get() = LocalAppPalette.current.scrimDark
