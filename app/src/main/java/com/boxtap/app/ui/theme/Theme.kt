package com.boxtap.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val BoxTapLightColorScheme = lightColorScheme(
    primary = BoxTapTeal,
    onPrimary = BoxTapOnTeal,
    primaryContainer = BoxTapTealContainer,
    onPrimaryContainer = BoxTapOnTealContainer,
    secondary = BoxTapTeal,
    onSecondary = BoxTapOnTeal,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightOnSurface,
    tertiary = BoxTapTeal,
    onTertiary = BoxTapOnTeal,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

private val BoxTapDarkColorScheme = darkColorScheme(
    primary = BoxTapTealDark,
    onPrimary = BoxTapOnTealDark,
    primaryContainer = BoxTapTealContainerDark,
    onPrimaryContainer = BoxTapOnTealContainerDark,
    secondary = BoxTapTealDark,
    onSecondary = BoxTapOnTealDark,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = BoxTapTealDark,
    onTertiary = BoxTapOnTealDark,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

@Composable
fun BoxTapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) BoxTapDarkColorScheme else BoxTapLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = BoxTapTypography,
        content = content,
    )
}
