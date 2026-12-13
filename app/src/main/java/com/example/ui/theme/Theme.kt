package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BitunixDarkColorScheme = darkColorScheme(
    primary = NeonLime,
    onPrimary = OnNeonLime,
    primaryContainer = SurfaceElevated,
    onPrimaryContainer = NeonLime,
    secondary = BullishGreen,
    onSecondary = TextPrimary,
    secondaryContainer = BullishGreenBg,
    onSecondaryContainer = BullishGreen,
    tertiary = BearishRed,
    onTertiary = TextPrimary,
    tertiaryContainer = BearishRedBg,
    onTertiaryContainer = BearishRed,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    outlineVariant = SurfaceHover,
    error = BearishRed,
    onError = TextPrimary
)

private val BitunixShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun BitunixTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BitunixDarkColorScheme,
        typography = BitunixTypography,
        shapes = BitunixShapes,
        content = content
    )
}
