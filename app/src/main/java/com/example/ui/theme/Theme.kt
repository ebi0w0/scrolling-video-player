package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FrameColorScheme = darkColorScheme(
    primary = PrimaryWhite,
    onPrimary = PureBlack,
    primaryContainer = GlassFillElevated,
    onPrimaryContainer = PrimaryWhite,
    secondary = SecondaryGray,
    onSecondary = PureBlack,
    secondaryContainer = SurfaceDark,
    onSecondaryContainer = PrimaryWhite,
    tertiary = AmbientTeal,
    onTertiary = PureBlack,
    background = PureBlack,
    onBackground = PrimaryWhite,
    surface = PureBlack,
    onSurface = PrimaryWhite,
    surfaceVariant = SurfaceDark,
    onSurfaceVariant = SecondaryGray,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = NearBlack,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = SurfaceElevated,
    outline = HairlineDivider,
    outlineVariant = HairlineDivider,
    error = PrimaryWhite,
    onError = PureBlack,
)

@Composable
fun FrameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FrameColorScheme,
        typography = FrameTypography,
        content = content,
    )
}
