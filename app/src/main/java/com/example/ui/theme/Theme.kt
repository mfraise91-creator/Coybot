package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class QuantPalette(
  val bullish: Color,
  val bullishContainer: Color,
  val bearish: Color,
  val bearishContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val vwap: Color,
  val ema21: Color,
  val border: Color,
  val surfaceElevated: Color,
  val textMuted: Color,
  val isDark: Boolean,
)

private val DarkQuantPalette =
  QuantPalette(
    bullish = BullEmerald,
    bullishContainer = BullEmeraldContainer,
    bearish = BearCrimson,
    bearishContainer = BearCrimsonContainer,
    warning = AmberQuant,
    warningContainer = AmberQuantContainer,
    vwap = CyanVwap,
    ema21 = VioletEma21,
    border = ObsidianBorder,
    surfaceElevated = ObsidianSurfaceElevated,
    textMuted = ObsidianTextMuted,
    isDark = true,
  )

private val LightQuantPalette =
  QuantPalette(
    bullish = BullEmeraldDark,
    bullishContainer = BullEmeraldLightContainer,
    bearish = BearCrimsonDark,
    bearishContainer = BearCrimsonLightContainer,
    warning = AmberQuantDark,
    warningContainer = AmberQuantLightContainer,
    vwap = CyanVwapDark,
    ema21 = VioletEma21Dark,
    border = SlateLightBorder,
    surfaceElevated = SlateLightSurfaceElevated,
    textMuted = SlateLightTextSecondary,
    isDark = false,
  )

val LocalQuantPalette = staticCompositionLocalOf { DarkQuantPalette }

private val DarkColorScheme =
  darkColorScheme(
    primary = BullEmerald,
    onPrimary = Color(0xFF022017),
    primaryContainer = BullEmeraldContainer,
    onPrimaryContainer = BullEmerald,
    secondary = CyanVwap,
    onSecondary = Color(0xFF041D29),
    secondaryContainer = Color(0xFF0D2B3E),
    onSecondaryContainer = CyanVwap,
    tertiary = AmberQuant,
    onTertiary = Color(0xFF281A00),
    tertiaryContainer = AmberQuantContainer,
    onTertiaryContainer = AmberQuant,
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerHigh = ObsidianSurfaceElevated,
    surfaceContainerHighest = ObsidianSurfaceBright,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1C2636),
    error = BearCrimson,
    onError = Color(0xFF33060F),
    errorContainer = BearCrimsonContainer,
    onErrorContainer = BearCrimson,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BullEmeraldDark,
    onPrimary = Color.White,
    primaryContainer = BullEmeraldLightContainer,
    onPrimaryContainer = Color(0xFF00402D),
    secondary = CyanVwapDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3FE),
    onSecondaryContainer = Color(0xFF003B5C),
    tertiary = AmberQuantDark,
    onTertiary = Color.White,
    tertiaryContainer = AmberQuantLightContainer,
    onTertiaryContainer = Color(0xFF4D2E00),
    background = SlateLightBg,
    onBackground = SlateLightTextPrimary,
    surface = SlateLightSurface,
    onSurface = SlateLightTextPrimary,
    surfaceVariant = SlateLightSurfaceElevated,
    onSurfaceVariant = SlateLightTextSecondary,
    surfaceContainerHigh = SlateLightSurfaceElevated,
    surfaceContainerHighest = Color(0xFFE0E8F2),
    outline = SlateLightBorder,
    outlineVariant = Color(0xFFE2EAF2),
    error = BearCrimsonDark,
    onError = Color.White,
    errorContainer = BearCrimsonLightContainer,
    onErrorContainer = Color(0xFF5F0A1B),
  )

@Composable
fun BtcQuantTheme(
  darkTheme: Boolean = true,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val quantPalette = if (darkTheme) DarkQuantPalette else LightQuantPalette

  CompositionLocalProvider(LocalQuantPalette provides quantPalette) {
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
  }
}
