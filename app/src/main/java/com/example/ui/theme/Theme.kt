package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

@Composable
fun UniversalTvTheme(
    appTheme: AppTheme = AppTheme.SPACIAL,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(appTheme)
    val colorScheme = darkColorScheme(
        primary = palette.electricCyan,
        onPrimary = palette.midnightBg,
        primaryContainer = palette.broadcastBlue,
        onPrimaryContainer = palette.textPrimary,
        secondary = palette.seriesAmber,
        onSecondary = palette.midnightBg,
        secondaryContainer = palette.seriesAmberDark,
        onSecondaryContainer = palette.textPrimary,
        tertiary = palette.moviesCrimson,
        onTertiary = palette.textPrimary,
        tertiaryContainer = palette.moviesCrimsonDark,
        onTertiaryContainer = palette.textPrimary,
        background = palette.midnightBg,
        onBackground = palette.textPrimary,
        surface = palette.deepNavyBg,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.navySurface,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerHigh = palette.navySurfaceElevated,
        outline = palette.navyBorder,
        error = palette.lockRose,
        onError = palette.textPrimary
    )

    CompositionLocalProvider(
        LocalAppTheme provides appTheme,
        LocalAppPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = UniversalTypography,
            content = content
        )
    }
}
