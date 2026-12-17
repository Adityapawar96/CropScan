package com.example.cropscan.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.ui.theme.ensureContrast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Immutable
data class ImageTonalPalette(
    val backdrop: Color,
    val secondaryPool: Color,
    val accent: Color
)

/**
 * Extracts harmonized primary & secondary seed colors from an image model using Coil 3
 * and returns WCAG-guarded tonal backdrop, liquid pool, and accent colors.
 */
@Composable
fun rememberImageTonalColors(
    imageModel: Any?,
    fallbackSeed: Color = MaterialTheme.colorScheme.primary
): ImageTonalPalette {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val isPureBlack = CropScanTheme.extendedColors.isPureBlack
    val isDark = colorScheme.background.luminance() < 0.4f
    val reduceMotion = CropScanTheme.reduceMotion

    var extractedSeeds by remember(imageModel) { mutableStateOf<Pair<Color, Color>?>(null) }

    LaunchedEffect(imageModel) {
        if (imageModel == null || (imageModel is String && imageModel.isBlank())) {
            extractedSeeds = null
            return@LaunchedEffect
        }
        extractedSeeds = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(imageModel)
                    .size(48)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = result.image.toBitmap()
                extractPrimaryAndSecondarySeeds(bitmap)
            }.getOrNull()
        }
    }

    val primarySeed = extractedSeeds?.first ?: fallbackSeed
    val secondarySeed = extractedSeeds?.second ?: colorScheme.tertiary

    val targetBackdrop = remember(primarySeed, colorScheme.background, colorScheme.surfaceContainerLowest, isDark, isPureBlack) {
        when {
            isPureBlack -> lerp(Color.Black, primarySeed, 0.08f)
            isDark -> lerp(colorScheme.background, primarySeed, 0.18f)
            else -> lerp(colorScheme.surfaceContainerLowest, primarySeed, 0.13f)
        }
    }

    val targetPool = remember(secondarySeed, primarySeed, colorScheme.background, isDark, isPureBlack) {
        val mixed = lerp(primarySeed, secondarySeed, 0.55f)
        when {
            isPureBlack -> lerp(Color.Black, mixed, 0.16f)
            isDark -> lerp(colorScheme.background, mixed, 0.30f)
            else -> lerp(colorScheme.surfaceContainerLowest, mixed, 0.24f)
        }
    }

    val targetAccent = remember(primarySeed, targetBackdrop, isDark) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(primarySeed.toArgbInt(), hsl)
        hsl[1] = hsl[1].coerceIn(0.32f, 0.72f)
        hsl[2] = if (isDark) hsl[2].coerceIn(0.62f, 0.78f) else hsl[2].coerceIn(0.28f, 0.44f)
        val raw = Color(ColorUtils.HSLToColor(hsl))
        ensureContrast(foreground = raw, background = targetBackdrop, minRatio = 3.8f)
    }

    val animDuration = if (reduceMotion) 0 else 420
    val animatedBackdrop by animateColorAsState(
        targetValue = targetBackdrop,
        animationSpec = tween(animDuration),
        label = "dominant_backdrop"
    )
    val animatedPool by animateColorAsState(
        targetValue = targetPool,
        animationSpec = tween(animDuration),
        label = "dominant_pool"
    )
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(animDuration),
        label = "dominant_accent"
    )

    return ImageTonalPalette(
        backdrop = animatedBackdrop,
        secondaryPool = animatedPool,
        accent = animatedAccent
    )
}

private fun extractPrimaryAndSecondarySeeds(bitmap: Bitmap): Pair<Color, Color>? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null

    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)
    val hsl = FloatArray(3)

    var bestScore = -1f
    var bestColor = 0
    var bestHue = 0f

    var secondScore = -1f
    var secondColor = 0

    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0

    val candidates = mutableListOf<Triple<Int, Float, Float>>()

    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val pixel = bitmap.getPixel(x, y)
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue

            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            sumR += r
            sumG += g
            sumB += b
            count++

            ColorUtils.RGBToHSL(r, g, b, hsl)
            val hue = hsl[0]
            val sat = hsl[1]
            val lum = hsl[2]
            if (lum in 0.14f..0.86f) {
                val lumScore = 1f - abs(lum - 0.5f) * 1.4f
                val score = sat * 2.2f + lumScore
                candidates += Triple(pixel, hue, score)
                if (score > bestScore) {
                    bestScore = score
                    bestColor = pixel
                    bestHue = hue
                }
            }
        }
    }

    if (count == 0) return null

    val primary = if (bestScore > 0f) {
        Color(bestColor)
    } else {
        Color(
            red = (sumR / count).toInt().coerceIn(0, 255),
            green = (sumG / count).toInt().coerceIn(0, 255),
            blue = (sumB / count).toInt().coerceIn(0, 255)
        )
    }

    for ((pixel, hue, score) in candidates) {
        val hueDiff = abs(hue - bestHue).let { if (it > 180f) 360f - it else it }
        if (hueDiff >= 28f && score > secondScore) {
            secondScore = score
            secondColor = pixel
        }
    }

    val secondary = if (secondScore > 0f) Color(secondColor) else primary
    return primary to secondary
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
