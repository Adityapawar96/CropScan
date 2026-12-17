package com.example.cropscan.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts a harmonized dominant color from an image model (URI/file path) using Coil 3
 * and returns smoothly animated tonal backdrop and accent colors suitable for Light, Dark,
 * and Black (AMOLED) themes.
 */
@Composable
fun rememberImageTonalColors(
    imageModel: Any?,
    fallbackSeed: Color = MaterialTheme.colorScheme.primary
): Pair<Color, Color> {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val isPureBlack = CropScanTheme.extendedColors.isPureBlack
    val isDark = colorScheme.background.luminance() < 0.4f
    val reduceMotion = CropScanTheme.reduceMotion

    var extractedSeed by remember(imageModel) { mutableStateOf<Color?>(null) }

    LaunchedEffect(imageModel) {
        if (imageModel == null || (imageModel is String && imageModel.isBlank())) {
            extractedSeed = null
            return@LaunchedEffect
        }
        extractedSeed = withContext(Dispatchers.Default) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(imageModel)
                    .size(48)
                    .allowHardware(false)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap = result.image.toBitmap()
                extractDominantSeedColor(bitmap)
            }.getOrNull()
        }
    }

    val seed = extractedSeed ?: fallbackSeed

    val targetBackdrop = remember(seed, colorScheme.background, isDark, isPureBlack) {
        when {
            isPureBlack -> lerp(Color.Black, seed, 0.08f)
            isDark -> lerp(colorScheme.background, seed, 0.18f)
            else -> lerp(colorScheme.surfaceContainerLowest, seed, 0.13f)
        }
    }

    val targetAccent = remember(seed, colorScheme.primary, isDark) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(seed.toArgbInt(), hsl)
        hsl[1] = hsl[1].coerceIn(0.32f, 0.72f)
        hsl[2] = if (isDark) hsl[2].coerceIn(0.62f, 0.78f) else hsl[2].coerceIn(0.28f, 0.44f)
        Color(ColorUtils.HSLToColor(hsl))
    }

    val animDuration = if (reduceMotion) 0 else 420
    val animatedBackdrop by animateColorAsState(
        targetValue = targetBackdrop,
        animationSpec = tween(animDuration),
        label = "dominant_backdrop"
    )
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(animDuration),
        label = "dominant_accent"
    )

    return animatedBackdrop to animatedAccent
}

private fun extractDominantSeedColor(bitmap: Bitmap): Color? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null

    val stepX = (w / 16).coerceAtLeast(1)
    val stepY = (h / 16).coerceAtLeast(1)
    val hsl = FloatArray(3)

    var bestScore = -1f
    var bestColor = 0
    var sumR = 0L
    var sumG = 0L
    var sumB = 0L
    var count = 0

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
            val sat = hsl[1]
            val lum = hsl[2]
            if (lum in 0.14f..0.86f) {
                val lumScore = 1f - kotlin.math.abs(lum - 0.5f) * 1.4f
                val score = sat * 2.2f + lumScore
                if (score > bestScore) {
                    bestScore = score
                    bestColor = pixel
                }
            }
        }
    }

    if (count == 0) return null
    if (bestScore > 0f) return Color(bestColor)
    return Color(
        red = (sumR / count).toInt().coerceIn(0, 255),
        green = (sumG / count).toInt().coerceIn(0, 255),
        blue = (sumB / count).toInt().coerceIn(0, 255)
    )
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
