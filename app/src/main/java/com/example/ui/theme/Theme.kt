package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = SoftOffWhite,
    primaryContainer = SoftMint,
    onPrimaryContainer = Color(0xFF0C4231),
    secondary = WarmGold,
    onSecondary = SoftOffWhite,
    secondaryContainer = WarmApricot,
    onSecondaryContainer = Color(0xFF54330C),
    tertiary = Terracotta,
    onTertiary = SoftOffWhite,
    tertiaryContainer = SoftCoral,
    onTertiaryContainer = Color(0xFF572215),
    background = IvoryBackground,
    onBackground = InkDark,
    surface = SoftPaperSurface,
    onSurface = InkDark,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = SoftPaperSurface,
    surfaceContainerLow = Color(0xFFEEF0EA),
    surfaceContainer = Color(0xFFE7EAE3),
    surfaceContainerHigh = Color(0xFFE0E4DC),
    surfaceContainerHighest = Color(0xFFD9DED5),
    outline = WarmOutline,
    outlineVariant = Color(0xFFD4DAD0),
    error = Color(0xFFB3261E),
    onError = SoftOffWhite,
    errorContainer = Color(0xFFF2D4D1),
    onErrorContainer = Color(0xFF4A120E),
)

private val DarkColorScheme = darkColorScheme(
    primary = MintDarkPrimary,
    onPrimary = Color(0xFF003828),
    primaryContainer = EmeraldDark,
    onPrimaryContainer = SoftMint,
    secondary = GoldDarkSecondary,
    onSecondary = Color(0xFF452700),
    secondaryContainer = Color(0xFF633A05),
    onSecondaryContainer = WarmApricot,
    tertiary = CoralDarkTertiary,
    onTertiary = Color(0xFF5B1B0B),
    tertiaryContainer = Color(0xFF7D2E1B),
    onTertiaryContainer = SoftCoral,
    background = ForestBackground,
    onBackground = TextOnDark,
    surface = ForestSurface,
    onSurface = TextOnDark,
    surfaceVariant = ForestSurfaceHigh,
    onSurfaceVariant = TextOnDarkMuted,
    outline = ForestOutline,
    outlineVariant = Color(0xFF233D34),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ArisanKitaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val typography = remember(fontScale) { buildAppTypography(fontScale) }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = AppShapes,
        content = content
    )
}
