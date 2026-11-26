package com.mantramilestone.zen.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = SaffronBright,
    onPrimary = ZenObsidian,
    primaryContainer = MaroonContainer,
    onPrimaryContainer = ZenOnDark,
    secondary = SaffronGold,
    onSecondary = ZenObsidian,
    background = ZenObsidian,
    onBackground = ZenOnDark,
    surface = ZenSurface,
    onSurface = ZenOnDark,
    surfaceVariant = ZenSurfaceVariant,
    onSurfaceVariant = ZenMutedDark,
    outline = ZenOutlineDark,
    error = CrimsonDestructive,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = DeepMaroon,
    onPrimary = Color.White,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = MaroonInk,
    secondary = SaffronGold,
    onSecondary = Color.White,
    background = WarmParchment,
    onBackground = MaroonInk,
    surface = LightCardSurface,
    onSurface = MaroonInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedInk,
    outline = LightOutline,
    error = CrimsonDestructive,
    onError = Color.White
)

@Composable
fun MantraZenTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MantraZenTypography,
        content = content
    )
}
