package com.example.cropscan.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = GreenPrimaryLight,
    onPrimary = OnGreenPrimaryLight,
    primaryContainer = GreenPrimaryContainerLight,
    onPrimaryContainer = OnGreenPrimaryContainerLight,
    secondary = BotanicalSecondaryLight,
    onSecondary = OnBotanicalSecondaryLight,
    secondaryContainer = BotanicalSecondaryContainerLight,
    onSecondaryContainer = OnBotanicalSecondaryContainerLight,
    tertiary = EarthTertiaryLight,
    onTertiary = OnEarthTertiaryLight,
    tertiaryContainer = EarthTertiaryContainerLight,
    onTertiaryContainer = OnEarthTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = GreenPrimaryDark,
    onPrimary = OnGreenPrimaryDark,
    primaryContainer = GreenPrimaryContainerDark,
    onPrimaryContainer = OnGreenPrimaryContainerDark,
    secondary = BotanicalSecondaryDark,
    onSecondary = OnBotanicalSecondaryDark,
    secondaryContainer = BotanicalSecondaryContainerDark,
    onSecondaryContainer = OnBotanicalSecondaryContainerDark,
    tertiary = EarthTertiaryDark,
    onTertiary = OnEarthTertiaryDark,
    tertiaryContainer = EarthTertiaryContainerDark,
    onTertiaryContainer = OnEarthTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

@Immutable
data class CropScanExtendedColors(
    val severityLow: Color,
    val severityLowContainer: Color,
    val onSeverityLowContainer: Color,
    val severityMedium: Color,
    val severityMediumContainer: Color,
    val onSeverityMediumContainer: Color,
    val severityHigh: Color,
    val severityHighContainer: Color,
    val onSeverityHighContainer: Color,
    val offlineBannerBg: Color,
    val offlineBannerText: Color
)

private val LightExtendedColors = CropScanExtendedColors(
    severityLow = SeverityLowLight,
    severityLowContainer = SeverityLowContainerLight,
    onSeverityLowContainer = OnSeverityLowContainerLight,
    severityMedium = SeverityMediumLight,
    severityMediumContainer = SeverityMediumContainerLight,
    onSeverityMediumContainer = OnSeverityMediumContainerLight,
    severityHigh = SeverityHighLight,
    severityHighContainer = SeverityHighContainerLight,
    onSeverityHighContainer = OnSeverityHighContainerLight,
    offlineBannerBg = OfflineBannerBgLight,
    offlineBannerText = OfflineBannerTextLight
)

private val DarkExtendedColors = CropScanExtendedColors(
    severityLow = SeverityLowDark,
    severityLowContainer = SeverityLowContainerDark,
    onSeverityLowContainer = OnSeverityLowContainerDark,
    severityMedium = SeverityMediumDark,
    severityMediumContainer = SeverityMediumContainerDark,
    onSeverityMediumContainer = OnSeverityMediumContainerDark,
    severityHigh = SeverityHighDark,
    severityHighContainer = SeverityHighContainerDark,
    onSeverityHighContainer = OnSeverityHighContainerDark,
    offlineBannerBg = OfflineBannerBgDark,
    offlineBannerText = OfflineBannerTextDark
)

@Immutable
object CropScanSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
val LocalReduceMotion = staticCompositionLocalOf { false }

object CropScanTheme {
    val extendedColors: CropScanExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current

    val reduceMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReduceMotion.current
}

@Composable
fun CropScanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val reduceMotion = remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale == 0f
    }

    CompositionLocalProvider(
        LocalExtendedColors provides extendedColors,
        LocalReduceMotion provides reduceMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CropScanTypography,
            shapes = CropScanShapes,
            content = content
        )
    }
}
