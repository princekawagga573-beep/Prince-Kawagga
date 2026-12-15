package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AndraxColorScheme = darkColorScheme(
    primary = LuminousEmerald,
    onPrimary = ObsidianBlack,
    primaryContainer = EmeraldMutedSurface,
    onPrimaryContainer = EmeraldBright,
    secondary = MetallicSilver,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedSlate,
    onSecondaryContainer = MetallicSilver,
    tertiary = InfoCyan,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = MetallicSilver,
    surface = DeepCarbon,
    onSurface = MetallicSilver,
    surfaceVariant = GraphiteSurface,
    onSurfaceVariant = BrushedSilver,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepCarbon,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = ElevatedSlate,
    outline = HairlineBorder,
    outlineVariant = MutedPewter,
    error = BearishCrimson,
    onError = ObsidianBlack,
    errorContainer = BearishDeepSurface,
    onErrorContainer = BearishCrimson
)

val AndraxShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun AndraxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AndraxColorScheme,
        typography = AndraxTypography,
        shapes = AndraxShapes,
        content = content
    )
}
