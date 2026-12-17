package com.example.cropscan.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.example.cropscan.util.ThemePalette

// Semantic Colors (Severity, Weather, Offline Banner)
val SeverityLowLight = Color(0xFF2E7D32)
val SeverityLowContainerLight = Color(0xFFE3F4E5)
val OnSeverityLowContainerLight = Color(0xFF114617)

val SeverityMediumLight = Color(0xFFD97706)
val SeverityMediumContainerLight = Color(0xFFFFF3DC)
val OnSeverityMediumContainerLight = Color(0xFF6B3C00)

val SeverityHighLight = Color(0xFFD32F2F)
val SeverityHighContainerLight = Color(0xFFFFE5E5)
val OnSeverityHighContainerLight = Color(0xFF7D1111)

val OfflineBannerBgLight = Color(0xFFFFF0DB)
val OfflineBannerTextLight = Color(0xFF5A391E)

val SeverityLowDark = Color(0xFF81C784)
val SeverityLowContainerDark = Color(0xFF16361D)
val OnSeverityLowContainerDark = Color(0xFFC8E6C9)

val SeverityMediumDark = Color(0xFFFFB74D)
val SeverityMediumContainerDark = Color(0xFF3A290F)
val OnSeverityMediumContainerDark = Color(0xFFFFE0B2)

val SeverityHighDark = Color(0xFFEF7A7A)
val SeverityHighContainerDark = Color(0xFF471A1A)
val OnSeverityHighContainerDark = Color(0xFFFFDAD6)

val OfflineBannerBgDark = Color(0xFF362417)
val OfflineBannerTextDark = Color(0xFFEFD6BF)

private val BotanicalLightScheme = lightColorScheme(
    primary = Color(0xFF236B39),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFBDF0C7),
    onPrimaryContainer = Color(0xFF062911),
    secondary = Color(0xFF4E6353),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1E8D5),
    onSecondaryContainer = Color(0xFF0E1F13),
    tertiary = Color(0xFF3E6373),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC2E8FA),
    onTertiaryContainer = Color(0xFF001F29),
    background = Color(0xFFF6FBF6),
    onBackground = Color(0xFF171D18),
    surface = Color(0xFFF6FBF6),
    onSurface = Color(0xFF171D18),
    surfaceVariant = Color(0xFFDCE5DD),
    onSurfaceVariant = Color(0xFF414942),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5F0),
    surfaceContainer = Color(0xFFEAEFEA),
    surfaceContainerHigh = Color(0xFFE4EAE4),
    surfaceContainerHighest = Color(0xFFDEE4DE),
    outline = Color(0xFF717972),
    outlineVariant = Color(0xFFC1C9C1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val BotanicalDarkScheme = darkColorScheme(
    primary = Color(0xFF8CD69B),
    onPrimary = Color(0xFF003917),
    primaryContainer = Color(0xFF0A5226),
    onPrimaryContainer = Color(0xFFBDF0C7),
    secondary = Color(0xFFB5CCB9),
    onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF374B3C),
    onSecondaryContainer = Color(0xFFD1E8D5),
    tertiary = Color(0xFFA6CCDE),
    onTertiary = Color(0xFF083544),
    tertiaryContainer = Color(0xFF254B5B),
    onTertiaryContainer = Color(0xFFC2E8FA),
    background = Color(0xFF101511),
    onBackground = Color(0xFFE0E4DF),
    surface = Color(0xFF101511),
    onSurface = Color(0xFFE0E4DF),
    surfaceVariant = Color(0xFF414942),
    onSurfaceVariant = Color(0xFFC1C9C1),
    surfaceContainerLowest = Color(0xFF0B0F0C),
    surfaceContainerLow = Color(0xFF181D19),
    surfaceContainer = Color(0xFF1C211D),
    surfaceContainerHigh = Color(0xFF262B27),
    surfaceContainerHighest = Color(0xFF313632),
    outline = Color(0xFF8B938C),
    outlineVariant = Color(0xFF414942),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

// Warm berry / blush palette inspired by the Metrolist screenshots
private val CrimsonLightScheme = lightColorScheme(
    primary = Color(0xFF8F221C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD5),
    onPrimaryContainer = Color(0xFF3B0907),
    secondary = Color(0xFF775652),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDAD5),
    onSecondaryContainer = Color(0xFF2C1513),
    tertiary = Color(0xFF715B2E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEDFA6),
    onTertiaryContainer = Color(0xFF261900),
    background = Color(0xFFFFF8F7),
    onBackground = Color(0xFF231918),
    surface = Color(0xFFFFF8F7),
    onSurface = Color(0xFF231918),
    surfaceVariant = Color(0xFFF5DDDA),
    onSurfaceVariant = Color(0xFF534341),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF0EE),
    surfaceContainer = Color(0xFFFCEAE8),
    surfaceContainerHigh = Color(0xFFF6E4E2),
    surfaceContainerHighest = Color(0xFFF0DEDC),
    outline = Color(0xFF857371),
    outlineVariant = Color(0xFFD8C2BF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val CrimsonDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB4AB),
    onPrimary = Color(0xFF56110E),
    primaryContainer = Color(0xFF731E18),
    onPrimaryContainer = Color(0xFFFFDAD5),
    secondary = Color(0xFFE7BDB8),
    onSecondary = Color(0xFF442926),
    secondaryContainer = Color(0xFF5D3F3C),
    onSecondaryContainer = Color(0xFFFFDAD5),
    tertiary = Color(0xFFE0C38C),
    onTertiary = Color(0xFF3F2E04),
    tertiaryContainer = Color(0xFF574419),
    onTertiaryContainer = Color(0xFFFEDFA6),
    background = Color(0xFF1A1110),
    onBackground = Color(0xFFF0DEDC),
    surface = Color(0xFF1A1110),
    onSurface = Color(0xFFF0DEDC),
    surfaceVariant = Color(0xFF534341),
    onSurfaceVariant = Color(0xFFD8C2BF),
    surfaceContainerLowest = Color(0xFF140C0B),
    surfaceContainerLow = Color(0xFF231918),
    surfaceContainer = Color(0xFF271D1C),
    surfaceContainerHigh = Color(0xFF322826),
    surfaceContainerHighest = Color(0xFF3D3231),
    outline = Color(0xFFA08C8A),
    outlineVariant = Color(0xFF534341),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val OceanLightScheme = lightColorScheme(
    primary = Color(0xFF00658E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7E7FF),
    onPrimaryContainer = Color(0xFF001E2E),
    secondary = Color(0xFF4E616D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1E5F4),
    onSecondaryContainer = Color(0xFF0A1E28),
    tertiary = Color(0xFF5E5A7D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE4DFFF),
    onTertiaryContainer = Color(0xFF1B1736),
    background = Color(0xFFF6FAFE),
    onBackground = Color(0xFF171C20),
    surface = Color(0xFFF6FAFE),
    onSurface = Color(0xFF171C20),
    surfaceVariant = Color(0xFFDDE3EA),
    onSurfaceVariant = Color(0xFF41484D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F8),
    surfaceContainer = Color(0xFFEAEFF3),
    surfaceContainerHigh = Color(0xFFE4E9ED),
    surfaceContainerHighest = Color(0xFFDFE3E7),
    outline = Color(0xFF71787E),
    outlineVariant = Color(0xFFC1C7CE),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val OceanDarkScheme = darkColorScheme(
    primary = Color(0xFF84CFFF),
    onPrimary = Color(0xFF00344C),
    primaryContainer = Color(0xFF004C6C),
    onPrimaryContainer = Color(0xFFC7E7FF),
    secondary = Color(0xFFB6C9D8),
    onSecondary = Color(0xFF20333E),
    secondaryContainer = Color(0xFF374955),
    onSecondaryContainer = Color(0xFFD1E5F4),
    tertiary = Color(0xFFC7C2EA),
    onTertiary = Color(0xFF302C4C),
    tertiaryContainer = Color(0xFF464264),
    onTertiaryContainer = Color(0xFFE4DFFF),
    background = Color(0xFF0F1418),
    onBackground = Color(0xFFDFE3E7),
    surface = Color(0xFF0F1418),
    onSurface = Color(0xFFDFE3E7),
    surfaceVariant = Color(0xFF41484D),
    onSurfaceVariant = Color(0xFFC1C7CE),
    surfaceContainerLowest = Color(0xFF0A0F12),
    surfaceContainerLow = Color(0xFF171C20),
    surfaceContainer = Color(0xFF1B2024),
    surfaceContainerHigh = Color(0xFF262B2F),
    surfaceContainerHighest = Color(0xFF31363A),
    outline = Color(0xFF8B9298),
    outlineVariant = Color(0xFF41484D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val AmberLightScheme = lightColorScheme(
    primary = Color(0xFF875200),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDDBA),
    onPrimaryContainer = Color(0xFF2B1700),
    secondary = Color(0xFF705A43),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFCDDC0),
    onSecondaryContainer = Color(0xFF281806),
    tertiary = Color(0xFF53643B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6EAB6),
    onTertiaryContainer = Color(0xFF121F02),
    background = Color(0xFFFFF8F4),
    onBackground = Color(0xFF211A13),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF211A13),
    surfaceVariant = Color(0xFFF0DFD0),
    onSurfaceVariant = Color(0xFF4F453B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFCF2E8),
    surfaceContainer = Color(0xFFF6ECE2),
    surfaceContainerHigh = Color(0xFFF0E6DC),
    surfaceContainerHighest = Color(0xFFEBE0D7),
    outline = Color(0xFF817569),
    outlineVariant = Color(0xFFD4C4B5),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val AmberDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB865),
    onPrimary = Color(0xFF482900),
    primaryContainer = Color(0xFF673D00),
    onPrimaryContainer = Color(0xFFFFDDBA),
    secondary = Color(0xFFDEC2A5),
    onSecondary = Color(0xFF3E2D18),
    secondaryContainer = Color(0xFF57432D),
    onSecondaryContainer = Color(0xFFFCDDC0),
    tertiary = Color(0xFFBACD9B),
    onTertiary = Color(0xFF263511),
    tertiaryContainer = Color(0xFF3C4C26),
    onTertiaryContainer = Color(0xFFD6EAB6),
    background = Color(0xFF18120C),
    onBackground = Color(0xFFEBE0D7),
    surface = Color(0xFF18120C),
    onSurface = Color(0xFFEBE0D7),
    surfaceVariant = Color(0xFF4F453B),
    onSurfaceVariant = Color(0xFFD4C4B5),
    surfaceContainerLowest = Color(0xFF120D08),
    surfaceContainerLow = Color(0xFF211A13),
    surfaceContainer = Color(0xFF251E17),
    surfaceContainerHigh = Color(0xFF302921),
    surfaceContainerHighest = Color(0xFF3B332C),
    outline = Color(0xFF9C8F81),
    outlineVariant = Color(0xFF4F453B),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

fun paletteSwatchColor(palette: ThemePalette): Color = when (palette) {
    ThemePalette.BOTANICAL -> Color(0xFF236B39)
    ThemePalette.CRIMSON -> Color(0xFF8F221C)
    ThemePalette.OCEAN -> Color(0xFF00658E)
    ThemePalette.AMBER -> Color(0xFF875200)
}

fun presetColorScheme(palette: ThemePalette, dark: Boolean): ColorScheme = when (palette) {
    ThemePalette.BOTANICAL -> if (dark) BotanicalDarkScheme else BotanicalLightScheme
    ThemePalette.CRIMSON -> if (dark) CrimsonDarkScheme else CrimsonLightScheme
    ThemePalette.OCEAN -> if (dark) OceanDarkScheme else OceanLightScheme
    ThemePalette.AMBER -> if (dark) AmberDarkScheme else AmberLightScheme
}

fun ColorScheme.toAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1B1B1B),
    surfaceContainerHighest = Color(0xFF242424)
)
