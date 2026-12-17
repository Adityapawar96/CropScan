package com.example.cropscan.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.cropscan.util.ThemeMode
import com.example.cropscan.util.ThemePalette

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
    val offlineBannerText: Color,
    val isPureBlack: Boolean = false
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
    offlineBannerText = OfflineBannerTextLight,
    isPureBlack = false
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
    offlineBannerText = OfflineBannerTextDark,
    isPureBlack = false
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
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    palette: ThemePalette = ThemePalette.BOTANICAL,
    dynamicColor: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> darkTheme
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.BLACK -> true
    }
    val isPureBlack = themeMode == ThemeMode.BLACK

    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> presetColorScheme(palette = palette, dark = isDark)
    }

    val baseColorScheme = if (isPureBlack) baseScheme.toAmoledBlack() else baseScheme
    val extendedColors = (if (isDark) DarkExtendedColors else LightExtendedColors)
        .copy(isPureBlack = isPureBlack)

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

    val colorScheme = animateColorScheme(target = baseColorScheme, reduceMotion = reduceMotion)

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
