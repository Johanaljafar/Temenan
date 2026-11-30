package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TheaterColorScheme = darkColorScheme(
    primary = StageIndigo,
    onPrimary = TextPrimary,
    primaryContainer = StageIndigoTint,
    onPrimaryContainer = StageIndigoSoft,
    secondary = SpotlightAmber,
    onSecondary = ColorTokens.OnAmber,
    secondaryContainer = SpotlightAmberContainer,
    onSecondaryContainer = SpotlightAmberSoft,
    tertiary = StageEmerald,
    onTertiary = TextPrimary,
    tertiaryContainer = StageEmeraldContainer,
    onTertiaryContainer = StageEmeraldBright,
    background = ObsidianStage,
    onBackground = TextPrimary,
    surface = VelvetSurface,
    onSurface = TextPrimary,
    surfaceVariant = BackstageCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianStage,
    surfaceContainerLow = VelvetSurface,
    surfaceContainer = BackstageCard,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = HighestSlate,
    outline = StrongBorder,
    outlineVariant = HairlineBorder,
    error = CurtainRed,
    onError = ColorTokens.OnErrorDark,
    errorContainer = CurtainRedContainer,
    onErrorContainer = CurtainRedSoft
)

private object ColorTokens {
    val OnAmber = androidx.compose.ui.graphics.Color(0xFF1A1204)
    val OnErrorDark = androidx.compose.ui.graphics.Color(0xFF2B090B)
}

@Composable
fun TheaterFulldayTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TheaterColorScheme,
        typography = TheaterTypography,
        shapes = TheaterShapes,
        content = content
    )
}
