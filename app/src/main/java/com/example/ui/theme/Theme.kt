package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = androidx.compose.ui.graphics.Color(0xFF1F3049)

private val JarvisDarkColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = OnArcCyan,
    primaryContainer = ArcCyanContainer,
    onPrimaryContainer = ArcCyanSoft,
    secondary = SolarAmber,
    onSecondary = OnSolarAmber,
    secondaryContainer = SolarAmberContainer,
    onSecondaryContainer = SolarAmber,
    tertiary = EmeraldPulse,
    onTertiary = OnArcCyan,
    background = VoidObsidian,
    onBackground = IceWhite,
    surface = DeepSlate,
    onSurface = IceWhite,
    surfaceVariant = PanelNavy,
    onSurfaceVariant = SteelText,
    surfaceContainerLowest = VoidObsidian,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = PanelNavy,
    surfaceContainerHigh = ElevatedGlass,
    surfaceContainerHighest = ColorElevatedHighest,
    outline = HudOutline,
    outlineVariant = HudOutline.copy(alpha = 0.55f),
    error = CrimsonAlert,
    onError = IceWhite,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert,
)

val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit,
) {
    // Intentionally dark-first futuristic HUD aesthetic regardless of system setting
    MaterialTheme(
        colorScheme = JarvisDarkColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content,
    )
}
