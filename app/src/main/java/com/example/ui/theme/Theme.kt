package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KlipFlowDarkColorScheme = darkColorScheme(
    primary = ElectricCoral,
    onPrimary = Color.White,
    primaryContainer = ElectricCoralDark,
    onPrimaryContainer = Color.White,
    secondary = NeonCyan,
    onSecondary = MidnightCanvas,
    secondaryContainer = MidnightSurfaceVariant,
    onSecondaryContainer = NeonCyan,
    tertiary = WarmAmber,
    onTertiary = MidnightCanvas,
    background = MidnightCanvas,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = MidnightBorder
)

private val KlipFlowLightColorScheme = lightColorScheme(
    primary = ElectricCoral,
    onPrimary = Color.White,
    secondary = Color(0xFF009996),
    onSecondary = Color.White,
    tertiary = WarmAmber,
    background = LightCanvas,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight
)

@Composable
fun KlipFlowTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KlipFlowDarkColorScheme else KlipFlowLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KlipFlowTypography,
        content = content
    )
}
