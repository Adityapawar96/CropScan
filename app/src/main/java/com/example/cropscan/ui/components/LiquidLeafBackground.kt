package com.example.cropscan.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.example.cropscan.ui.theme.CropScanTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val LIQUID_LEAF_AGSL = """
uniform float2 iResolution;
uniform float iTime;
uniform half4 uBaseColor;
uniform half4 uPoolA;
uniform half4 uPoolB;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
    float t = iTime * 0.35;

    float2 c1 = float2(0.28 + 0.14 * sin(t), 0.24 + 0.10 * cos(t * 0.8));
    float2 c2 = float2(0.76 + 0.14 * cos(t * 0.7), 0.42 + 0.12 * sin(t * 1.1));
    float2 c3 = float2(0.45 + 0.16 * sin(t * 0.6 + 1.5), 0.78 + 0.10 * cos(t * 0.9));

    float d1 = smoothstep(0.78, 0.0, length(uv - c1));
    float d2 = smoothstep(0.74, 0.0, length(uv - c2));
    float d3 = smoothstep(0.82, 0.0, length(uv - c3));

    half4 col = uBaseColor;
    col = mix(col, uPoolA, half(d1 * 0.55));
    col = mix(col, uPoolB, half(d2 * 0.50));
    col = mix(col, uPoolA, half(d3 * 0.32));
    return col;
}
"""

/**
 * Ambient liquid tonal backdrop using AGSL RuntimeShader on Android 13+ (API 33+)
 * and a multi-stop radial gradient fallback on older versions.
 */
@Composable
fun LiquidLeafBackground(
    baseColor: Color,
    poolColorA: Color,
    poolColorB: Color,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val timeState = if (reduceMotion) {
        remember { mutableFloatStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "liquid_backdrop")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "liquid_time"
        )
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(LIQUID_LEAF_AGSL) }
        Canvas(modifier = modifier.fillMaxSize()) {
            shader.setFloatUniform("iResolution", size.width, size.height)
            shader.setFloatUniform("iTime", timeState.value)
            shader.setColorUniform("uBaseColor", baseColor.toArgbInt())
            shader.setColorUniform("uPoolA", poolColorA.toArgbInt())
            shader.setColorUniform("uPoolB", poolColorB.toArgbInt())
            drawRect(brush = ShaderBrush(shader))
        }
    } else {
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(color = baseColor)
            val t = timeState.value * 0.35f
            val c1 = Offset(
                size.width * (0.28f + 0.12f * sin(t)),
                size.height * (0.24f + 0.08f * cos(t))
            )
            val c2 = Offset(
                size.width * (0.76f + 0.12f * cos(t * 0.7f)),
                size.height * (0.42f + 0.10f * sin(t))
            )
            val radius = size.maxDimension * 0.7f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(poolColorA.copy(alpha = 0.55f), Color.Transparent),
                    center = c1,
                    radius = radius
                ),
                center = c1,
                radius = radius
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(poolColorB.copy(alpha = 0.45f), Color.Transparent),
                    center = c2,
                    radius = radius
                ),
                center = c2,
                radius = radius
            )
        }
    }
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
