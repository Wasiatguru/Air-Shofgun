package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalColorScheme =
  darkColorScheme(
    primary = NvgGreen,
    onPrimary = TacticalObsidian,
    primaryContainer = NvgGreenDark,
    onPrimaryContainer = NvgGreen,
    secondary = TacticalAmber,
    onSecondary = TacticalObsidian,
    secondaryContainer = TacticalAmberDark,
    onSecondaryContainer = TacticalAmber,
    tertiary = TacticalCyan,
    onTertiary = TacticalObsidian,
    error = TacticalCrimson,
    onError = TacticalTextPrimary,
    errorContainer = TacticalCrimsonDark,
    onErrorContainer = TacticalCrimson,
    background = TacticalObsidian,
    onBackground = TacticalTextPrimary,
    surface = TacticalSurface,
    onSurface = TacticalTextPrimary,
    surfaceVariant = TacticalSurfaceElevated,
    onSurfaceVariant = TacticalTextSecondary,
    outline = TacticalBorder,
  )

private val TacticalShapes =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
  )

@Composable
fun AirsoftScopeTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = TacticalColorScheme,
    typography = TacticalTypography,
    shapes = TacticalShapes,
    content = content,
  )
}
