package com.jarvis.ai.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisBlue,
    onPrimary = JarvisBlack,
    secondary = JarvisCyan,
    onSecondary = JarvisBlack,
    background = JarvisBlack,
    onBackground = JarvisIce,
    surface = JarvisInk,
    onSurface = JarvisIce,
    surfaceVariant = JarvisPanel,
    onSurfaceVariant = JarvisTextDim,
)

/** Root theme for the whole app. Always dark: JARVIS is black and blue. */
@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        content = content,
    )
}
