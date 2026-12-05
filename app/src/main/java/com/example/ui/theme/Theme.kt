package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ViceDriftColorScheme = darkColorScheme(
    primary = ElectricCoral,
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFF4A1912),
    onPrimaryContainer = Color(0xFFFFDAD2),
    secondary = NeonCyan,
    onSecondary = AsphaltNight,
    secondaryContainer = Color(0xFF0A3A47),
    onSecondaryContainer = Color(0xFFB5F4FF),
    tertiary = SodiumAmber,
    onTertiary = AsphaltNight,
    background = AsphaltNight,
    onBackground = CrispWhite,
    surface = AsphaltSurface,
    onSurface = CrispWhite,
    surfaceVariant = AsphaltElevated,
    onSurfaceVariant = MutedSlate,
    outline = AsphaltBorder,
    error = DangerCrimson,
    onError = CrispWhite
)

private val ViceDriftShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun ViceDriftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ViceDriftColorScheme,
        typography = ViceDriftTypography,
        shapes = ViceDriftShapes,
        content = content
    )
}
