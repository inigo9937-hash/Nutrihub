package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme =
  lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmerald,
    primaryContainer = SageContainer,
    onPrimaryContainer = OnSageContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracotta,
    secondaryContainer = WarmApricotContainer,
    onSecondaryContainer = OnWarmApricotContainer,
    tertiary = OliveTertiary,
    onTertiary = OnOlive,
    tertiaryContainer = OliveContainer,
    onTertiaryContainer = OnOliveContainer,
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = CreamSurface,
    onSurface = CharcoalInk,
    surfaceVariant = CreamSurfaceContainer,
    onSurfaceVariant = MutedMossText,
    surfaceContainerLowest = CreamSurface,
    surfaceContainerLow = CreamSurfaceContainerLow,
    surfaceContainer = CreamSurfaceContainer,
    surfaceContainerHigh = CreamSurfaceContainerHigh,
    outline = StoneOutline,
    outlineVariant = SoftStoneOutlineVariant,
    error = QualityGradeE,
    onError = OnEmerald,
    errorContainer = QualityGradeEContainer,
    onErrorContainer = CharcoalInk,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmerald,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkOnSageContainer,
    secondary = DarkTerracotta,
    onSecondary = DarkOnTerracotta,
    secondaryContainer = DarkApricotContainer,
    onSecondaryContainer = DarkOnApricotContainer,
    background = DeepForestBackground,
    onBackground = IvoryText,
    surface = DeepForestSurface,
    onSurface = IvoryText,
    surfaceVariant = DeepForestContainer,
    onSurfaceVariant = SoftSageText,
    surfaceContainerLowest = DeepForestBackground,
    surfaceContainerLow = DeepForestSurface,
    surfaceContainer = DeepForestContainer,
    surfaceContainerHigh = DeepForestContainerHigh,
    outline = DarkStoneOutline,
    outlineVariant = DarkStoneOutline,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
  )

val NutriCataShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun NutriCataTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = NutriCataTypography,
    shapes = NutriCataShapes,
    content = content,
  )
}
