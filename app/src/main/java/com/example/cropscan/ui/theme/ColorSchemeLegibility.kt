package com.example.cropscan.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/**
 * WCAG contrast helpers ensuring dynamically extracted artwork colors remain legible.
 */
fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = foreground.luminance() + 0.05f
    val l2 = background.luminance() + 0.05f
    return max(l1, l2) / min(l1, l2)
}

fun ensureContrast(
    foreground: Color,
    background: Color,
    minRatio: Float = 4.2f
): Color {
    if (contrastRatio(foreground, background) >= minRatio) return foreground

    val hsl = FloatArray(3)
    val argb = ((foreground.alpha * 255f).toInt().coerceIn(0, 255) shl 24) or
        ((foreground.red * 255f).toInt().coerceIn(0, 255) shl 16) or
        ((foreground.green * 255f).toInt().coerceIn(0, 255) shl 8) or
        (foreground.blue * 255f).toInt().coerceIn(0, 255)
    ColorUtils.colorToHSL(argb, hsl)

    val bgDark = background.luminance() < 0.5f
    var low = if (bgDark) hsl[2] else 0.05f
    var high = if (bgDark) 0.96f else hsl[2]

    var best = foreground
    repeat(14) {
        val mid = (low + high) / 2f
        val candidate = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], mid)))
        if (contrastRatio(candidate, background) >= minRatio) {
            best = candidate
            if (bgDark) high = mid else low = mid
        } else {
            if (bgDark) low = mid else high = mid
        }
    }
    return best
}
