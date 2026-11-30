package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = AmberGold,
    onPrimary = Color(0xFF1A1100),
    primaryContainer = AmberGoldSoft,
    onPrimaryContainer = AmberGoldBright,
    secondary = AnamorphicCyan,
    onSecondary = Color(0xFF001E2B),
    secondaryContainer = AnamorphicCyanSoft,
    onSecondaryContainer = AnamorphicCyan,
    tertiary = CoralCrimson,
    onTertiary = Color(0xFF2E040E),
    tertiaryContainer = CoralCrimsonSoft,
    onTertiaryContainer = CoralCrimson,
    background = ObsidianCanvas,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceContainer,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = SlateSurfaceLow,
    surfaceContainer = SlateSurfaceContainer,
    surfaceContainerHigh = SlateSurfaceHigh,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = CoralCrimson,
    onError = Color(0xFF2E040E),
    errorContainer = CoralCrimsonSoft,
    onErrorContainer = CoralCrimson
)

private val StudioLightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = CyanDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = CoralDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4E6),
    onTertiaryContainer = Color(0xFF881337),
    background = StudioLightBg,
    onBackground = LightInkPrimary,
    surface = StudioLightSurface,
    onSurface = LightInkPrimary,
    surfaceVariant = StudioLightContainer,
    onSurfaceVariant = LightInkSecondary,
    outline = StudioLightOutline,
    error = CoralDeep,
    onError = Color.White
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GokuStudioTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
