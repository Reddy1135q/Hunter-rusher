package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HunterDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = TextPrimary,
    primaryContainer = ElectricBlueContainer,
    onPrimaryContainer = ElectricBlueBright,
    secondary = CyberPurple,
    onSecondary = TextPrimary,
    secondaryContainer = CyberPurpleContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = GoldBright,
    onTertiary = NavyAbyss,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = GoldSoft,
    background = NavyAbyss,
    onBackground = TextPrimary,
    surface = NavyDeep,
    onSurface = TextPrimary,
    surfaceVariant = NavySurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = NavyAbyss,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavySurface,
    surfaceContainerHigh = NavySurfaceElevated,
    outline = NavyBorder,
    outlineVariant = NavyBorder,
    error = CrimsonError,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = TextPrimary
)

val HunterShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CodeHunterTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HunterDarkColorScheme,
        typography = AppTypography,
        shapes = HunterShapes,
        content = content
    )
}
