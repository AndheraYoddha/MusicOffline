package com.musicoffline.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun MusicOfflineTheme(
    dynamicAccent: Color = PrimaryPeriwinkle,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = dynamicAccent,
        onPrimary = ObsidianBg,
        primaryContainer = dynamicAccent.copy(alpha = 0.20f),
        onPrimaryContainer = TextPrimary,
        secondary = SecondaryMint,
        onSecondary = ObsidianBg,
        secondaryContainer = SecondaryMint.copy(alpha = 0.16f),
        onSecondaryContainer = TextPrimary,
        tertiary = AccentCoral,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = MidnightSurface,
        onSurface = TextPrimary,
        surfaceVariant = SlateSurfaceVariant,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = MidnightSurface,
        surfaceContainer = SlateSurfaceVariant,
        surfaceContainerHigh = SlateCardElevated,
        outline = OutlineSubtle,
        outlineVariant = OutlineSubtle.copy(alpha = 0.6f)
    )

    MaterialTheme(
        colorScheme = scheme,
        typography = MusicTypography,
        content = content
    )
}
