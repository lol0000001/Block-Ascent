package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val BlockAscentColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OnBrightAccent,
    primaryContainer = ElevatedPlinth,
    onPrimaryContainer = TextPrimary,
    secondary = SolarGold,
    onSecondary = OnBrightAccent,
    secondaryContainer = CardSlate,
    onSecondaryContainer = SolarGold,
    tertiary = CoralBlaze,
    onTertiary = TextPrimary,
    tertiaryContainer = Color(0xFF4A1936),
    onTertiaryContainer = TextPrimary,
    background = AbyssIndigo,
    onBackground = TextPrimary,
    surface = DeepTwilight,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurface,
    onSurfaceVariant = TextSecondary,
    outline = OutlineGlow,
    outlineVariant = ElevatedPlinth,
    error = CrimsonBoss,
    onError = TextPrimary
)

private val BlockAscentShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BlockAscentTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlockAscentColorScheme,
        typography = BlockAscentTypography,
        shapes = BlockAscentShapes,
        content = content
    )
}
