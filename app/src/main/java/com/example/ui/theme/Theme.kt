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

private val LightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = PureWhite,
    primaryContainer = SoftMint,
    onPrimaryContainer = EmeraldDark,
    secondary = WarmGold,
    onSecondary = PureWhite,
    secondaryContainer = WarmApricot,
    onSecondaryContainer = Color(0xFF5A3306),
    tertiary = Terracotta,
    onTertiary = PureWhite,
    tertiaryContainer = SoftCoral,
    onTertiaryContainer = Color(0xFF5A1E0F),
    background = IvoryBackground,
    onBackground = InkDark,
    surface = PureWhite,
    onSurface = InkDark,
    surfaceVariant = CreamSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = WarmOutline,
    outlineVariant = Color(0xFFE6E1D7),
    error = Color(0xFFBA1A1A),
    onError = PureWhite,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
