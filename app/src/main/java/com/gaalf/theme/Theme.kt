package com.gaalf.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GaalfColorScheme =
  darkColorScheme(
    primary = SunGold,
    onPrimary = OnSunGold,
    primaryContainer = SunGoldContainer,
    onPrimaryContainer = OnSunGoldContainer,
    secondary = JadeFairway,
    onSecondary = OnJade,
    secondaryContainer = JadeContainer,
    onSecondaryContainer = OnJadeContainer,
    tertiary = StormWaterCrest,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = LimestoneText,
    surface = BasaltRaised,
    onSurface = LimestoneText,
    surfaceVariant = BasaltHigh,
    onSurfaceVariant = LimestoneMuted,
    outline = LimestoneDim,
    outlineVariant = BasaltBorder,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = BasaltRaised,
    surfaceContainer = BasaltRaised,
    surfaceContainerHigh = BasaltHigh,
    surfaceContainerHighest = BasaltHighest,
    error = CrimsonAlert,
  )

@Composable
fun GaalfTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = GaalfColorScheme, typography = Typography, content = content)
}
