package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

private val ForgeDarkColorScheme = darkColorScheme(
  primary = MintBright,
  onPrimary = OnMintDark,
  primaryContainer = MintContainerDark,
  onPrimaryContainer = MintBright,
  secondary = CyanAccent,
  onSecondary = Color(0xFF04202C),
  secondaryContainer = CyanContainerDark,
  onSecondaryContainer = CyanAccent,
  tertiary = AmberAccent,
  onTertiary = Color(0xFF2B1A00),
  tertiaryContainer = AmberContainerDark,
  onTertiaryContainer = AmberAccent,
  background = ObsidianBg,
  onBackground = ObsidianInk,
  surface = ObsidianSurface,
  onSurface = ObsidianInk,
  surfaceVariant = ObsidianSurfaceHigh,
  onSurfaceVariant = ObsidianInkMuted,
  surfaceContainerLowest = ObsidianBg,
  surfaceContainerLow = ObsidianSurface,
  surfaceContainer = ObsidianSurfaceHigh,
  surfaceContainerHigh = ObsidianSurfaceHighest,
  surfaceContainerHighest = Color(0xFF2B3444),
  outline = ObsidianBorder,
  outlineVariant = ObsidianBorderSubtle,
  error = DangerRed,
  onError = Color(0xFF2E070A),
  errorContainer = DangerRedDark,
  onErrorContainer = Color(0xFFFFD0D0),
)

private val ForgeLightColorScheme = lightColorScheme(
  primary = MintDeep,
  onPrimary = OnMintLight,
  primaryContainer = MintContainerLight,
  onPrimaryContainer = Color(0xFF053823),
  secondary = CyanDeep,
  onSecondary = Color.White,
  secondaryContainer = CyanContainerLight,
  onSecondaryContainer = Color(0xFF052E42),
  tertiary = AmberDeep,
  onTertiary = Color.White,
  tertiaryContainer = AmberContainerLight,
  onTertiaryContainer = Color(0xFF422600),
  background = PaperBg,
  onBackground = PaperInk,
  surface = PaperSurface,
  onSurface = PaperInk,
  surfaceVariant = PaperSurfaceHigh,
  onSurfaceVariant = PaperInkMuted,
  surfaceContainerLowest = PaperSurface,
  surfaceContainerLow = Color(0xFFF8FAFC),
  surfaceContainer = PaperSurfaceHigh,
  surfaceContainerHigh = PaperSurfaceHighest,
  surfaceContainerHighest = Color(0xFFD8DEE8),
  outline = PaperBorder,
  outlineVariant = Color(0xFFE5EAF2),
  error = Color(0xFFBA1A1A),
  onError = Color.White,
  errorContainer = DangerRedLight,
  onErrorContainer = Color(0xFF410002),
)

val ForgeShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ForgeApkTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val darkTheme =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
    }
  val colorScheme = if (darkTheme) ForgeDarkColorScheme else ForgeLightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = ForgeTypography,
    shapes = ForgeShapes,
    content = content,
  )
}
