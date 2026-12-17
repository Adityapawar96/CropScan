package com.example.cropscan.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue

/**
 * Smoothly animates all Material 3 ColorScheme tokens when switching theme modes,
 * dynamic color, or preset palettes, respecting the system reduced-motion setting.
 */
@Composable
fun animateColorScheme(
    target: ColorScheme,
    reduceMotion: Boolean
): ColorScheme {
    if (reduceMotion) return target

    val spec = tween<androidx.compose.ui.graphics.Color>(durationMillis = 300)

    val primary by animateColorAsState(target.primary, spec, label = "cs_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "cs_onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "cs_primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "cs_onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "cs_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "cs_onSecondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "cs_secondaryContainer")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "cs_onSecondaryContainer")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "cs_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "cs_onTertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "cs_tertiaryContainer")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, spec, label = "cs_onTertiaryContainer")
    val background by animateColorAsState(target.background, spec, label = "cs_background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "cs_onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "cs_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "cs_onSurface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "cs_surfaceVariant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "cs_onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, spec, label = "cs_scLowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "cs_scLow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "cs_sc")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "cs_scHigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "cs_scHighest")
    val outline by animateColorAsState(target.outline, spec, label = "cs_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "cs_outlineVariant")
    val error by animateColorAsState(target.error, spec, label = "cs_error")
    val onError by animateColorAsState(target.onError, spec, label = "cs_onError")
    val errorContainer by animateColorAsState(target.errorContainer, spec, label = "cs_errorContainer")
    val onErrorContainer by animateColorAsState(target.onErrorContainer, spec, label = "cs_onErrorContainer")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer
    )
}
