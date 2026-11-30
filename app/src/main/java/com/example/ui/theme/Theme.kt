package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val UniversalDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = MidnightBg,
    primaryContainer = BroadcastBlue,
    onPrimaryContainer = TextPrimary,
    secondary = SeriesAmber,
    onSecondary = MidnightBg,
    secondaryContainer = SeriesAmberDark,
    onSecondaryContainer = TextPrimary,
    tertiary = MoviesCrimson,
    onTertiary = TextPrimary,
    tertiaryContainer = MoviesCrimsonDark,
    onTertiaryContainer = TextPrimary,
    background = MidnightBg,
    onBackground = TextPrimary,
    surface = DeepNavyBg,
    onSurface = TextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = NavySurfaceElevated,
    outline = NavyBorder,
    error = LockRose,
    onError = TextPrimary
)

@Composable
fun UniversalTvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UniversalDarkColorScheme,
        typography = UniversalTypography,
        content = content
    )
}
