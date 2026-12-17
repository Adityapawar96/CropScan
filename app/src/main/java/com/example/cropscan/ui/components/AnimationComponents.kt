package com.example.cropscan.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.pill
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.example.cropscan.R
import com.example.cropscan.data.model.ScanStats
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * CompositionLocals for lightweight shared-element transitions between list cards and ResultScreen.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.cropSharedElement(key: Any): Modifier {
    val reduceMotion = CropScanTheme.reduceMotion
    if (reduceMotion) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val animatedScope = LocalAnimatedVisibilityScope.current ?: return this
    return with(sharedScope) {
        this@cropSharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedScope
        )
    }
}

/**
 * Applies a subtle 60fps press-scale micro-interaction without Modifier.composed overhead.
 */
@Composable
fun Modifier.pressScale(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    pressedScale: Float = 0.96f
): Modifier {
    val reduceMotion = CropScanTheme.reduceMotion
    if (!enabled || reduceMotion || interactionSource == null) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "press_scale"
    )
    return this.graphicsLayer {
        val s = scaleState.value
        scaleX = s
        scaleY = s
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.small
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val baseColor = MaterialTheme.colorScheme.surfaceVariant
    val highlightColor = MaterialTheme.colorScheme.surface

    if (reduceMotion) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(baseColor)
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateState = transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val offset = translateState.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(baseColor, highlightColor, baseColor),
                        start = Offset(offset, 0f),
                        end = Offset(offset + 300f, 160f)
                    )
                )
            }
    )
}

@Composable
fun WeatherShimmerPlaceholder(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(modifier = Modifier.size(width = 88.dp, height = 36.dp))
            Spacer(modifier = Modifier.width(CropScanSpacing.md))
            ShimmerBox(modifier = Modifier.size(width = 140.dp, height = 18.dp))
        }
        Spacer(modifier = Modifier.height(CropScanSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.md)) {
            repeat(5) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShimmerBox(modifier = Modifier.size(width = 36.dp, height = 12.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    ShimmerBox(
                        modifier = Modifier.size(24.dp),
                        shape = CircleShape
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ShimmerBox(modifier = Modifier.size(width = 44.dp, height = 14.dp))
                }
            }
        }
    }
}

@Composable
fun ResultShimmerSkeleton(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(26.dp))
        Spacer(modifier = Modifier.height(CropScanSpacing.sm))
        ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(18.dp))
        Spacer(modifier = Modifier.height(CropScanSpacing.md))
        ShimmerBox(
            modifier = Modifier.size(width = 84.dp, height = 28.dp),
            shape = RoundedCornerShape(50)
        )
        Spacer(modifier = Modifier.height(CropScanSpacing.xl))
        repeat(3) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(16.dp))
            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
        }
        Spacer(modifier = Modifier.height(CropScanSpacing.lg))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(84.dp))
    }
}

@Composable
fun HistoryShimmerList(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CropScanSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
    ) {
        repeat(5) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CropScanSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShimmerBox(modifier = Modifier.size(72.dp))
                    Spacer(modifier = Modifier.width(CropScanSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.4f).height(18.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
                        Spacer(modifier = Modifier.height(6.dp))
                        ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(12.dp))
                    }
                }
            }
        }
    }
}

/**
 * Animated Canvas arc gauge displaying model prediction confidence.
 */
@Composable
fun ConfidenceGaugeCanvas(
    confidencePercent: Float,
    severity: String,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors
    val clamped = confidencePercent.coerceIn(0f, 100f)

    var started by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(clamped) { started = true }

    val animatedFractionState = animateFloatAsState(
        targetValue = if (started) clamped / 100f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(800, easing = FastOutSlowInEasing),
        label = "confidence_sweep"
    )

    val activeColorState = animateColorAsState(
        targetValue = when {
            severity.equals("High", ignoreCase = true) -> extended.severityHigh
            severity.equals("Medium", ignoreCase = true) -> extended.severityMedium
            else -> extended.severityLow
        },
        animationSpec = if (reduceMotion) tween(0) else tween(400),
        label = "confidence_color"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) {
                contentDescription = String.format(
                    Locale.US,
                    "Confidence %.1f percent, severity %s",
                    clamped,
                    severity
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColorState.value,
                startAngle = 135f,
                sweepAngle = 270f * animatedFractionState.value,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%.0f%%", clamped),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.confidence_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Animated Canvas donut chart breaking down Healthy vs Diseased scans.
 */
@Composable
fun HealthBreakdownChart(
    stats: ScanStats,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors
    val total = stats.totalScans.coerceAtLeast(0)
    val healthyRatio = if (total > 0) stats.healthyCount.toFloat() / total else 0f
    val diseaseRatio = if (total > 0) stats.diseasesFound.toFloat() / total else 0f

    var animateReady by remember { mutableStateOf(reduceMotion) }
    LaunchedEffect(total) { animateReady = true }

    val progressState = animateFloatAsState(
        targetValue = if (animateReady) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(750, easing = FastOutSlowInEasing),
        label = "donut_progress"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val healthyColor = extended.severityLow
    val diseaseColor = extended.severityHigh

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription =
                    "Crop health summary: ${stats.healthyCount} healthy, ${stats.diseasesFound} diseased out of ${stats.totalScans} scans"
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(CropScanSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(84.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(84.dp)) {
                    val stroke = 11.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    if (total > 0) {
                        val p = progressState.value
                        val healthySweep = 360f * healthyRatio * p
                        val diseaseSweep = 360f * diseaseRatio * p
                        drawArc(
                            color = healthyColor,
                            startAngle = -90f,
                            sweepAngle = healthySweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                        drawArc(
                            color = diseaseColor,
                            startAngle = -90f + healthySweep,
                            sweepAngle = diseaseSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Butt)
                        )
                    }
                }
                Text(
                    text = if (total > 0) "${(healthyRatio * 100).toInt()}%" else "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(CropScanSpacing.lg))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.crop_health_overview),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                LegendRow(
                    color = healthyColor,
                    label = stringResource(R.string.healthy_crops_label),
                    count = stats.healthyCount
                )
                Spacer(modifier = Modifier.height(4.dp))
                LegendRow(
                    color = diseaseColor,
                    label = stringResource(R.string.diseases_detected_label),
                    count = stats.diseasesFound
                )
            }
        }
    }
}

@Composable
private fun LegendRow(
    color: Color,
    label: String,
    count: Int
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(CropScanSpacing.sm))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Compose Canvas replacement for bg_scan_frame.xml with animated corner brackets and scan line.
 */
@Composable
fun ScanViewfinderOverlay(
    modifier: Modifier = Modifier,
    frameSize: Dp = 250.dp
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val accentColor = MaterialTheme.colorScheme.primary

    val beamProgressState = if (reduceMotion) {
        remember { mutableStateOf(0.5f) }
    } else {
        val transition = rememberInfiniteTransition(label = "scan_beam")
        transition.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "beam_y"
        )
    }

    Canvas(modifier = modifier.size(frameSize)) {
        val cornerRadius = 24.dp.toPx()
        val dashLength = 10.dp.toPx()
        val dashGap = 10.dp.toPx()

        drawRoundRect(
            color = Color.White.copy(alpha = 0.65f),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(
                width = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, dashGap), 0f)
            )
        )

        val bracketLen = 28.dp.toPx()
        val bracketStroke = 3.5.dp.toPx()
        val w = size.width
        val h = size.height

        // Top-left
        drawLine(accentColor, Offset(0f, bracketLen), Offset(0f, 0f), bracketStroke, StrokeCap.Round)
        drawLine(accentColor, Offset(0f, 0f), Offset(bracketLen, 0f), bracketStroke, StrokeCap.Round)
        // Top-right
        drawLine(accentColor, Offset(w - bracketLen, 0f), Offset(w, 0f), bracketStroke, StrokeCap.Round)
        drawLine(accentColor, Offset(w, 0f), Offset(w, bracketLen), bracketStroke, StrokeCap.Round)
        // Bottom-left
        drawLine(accentColor, Offset(0f, h - bracketLen), Offset(0f, h), bracketStroke, StrokeCap.Round)
        drawLine(accentColor, Offset(0f, h), Offset(bracketLen, h), bracketStroke, StrokeCap.Round)
        // Bottom-right
        drawLine(accentColor, Offset(w - bracketLen, h), Offset(w, h), bracketStroke, StrokeCap.Round)
        drawLine(accentColor, Offset(w, h - bracketLen), Offset(w, h), bracketStroke, StrokeCap.Round)

        // Scanning beam
        val y = h * beamProgressState.value
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, accentColor.copy(alpha = 0.85f), Color.Transparent)
            ),
            start = Offset(16.dp.toPx(), y),
            end = Offset(w - 16.dp.toPx(), y),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Metrolist-inspired determinate wiggly progress bar drawn in Canvas draw phase:
 * active sinusoidal wave up to a circular thumb dot, followed by a straight rounded track.
 */
@Composable
fun WigglyProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    height: Dp = 24.dp,
    waveAmplitude: Dp = 3.5.dp,
    waveLength: Dp = 24.dp,
    strokeWidth: Dp = 3.5.dp,
    thumbRadius: Dp = 5.5.dp,
    animated: Boolean = true
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val clamped = progress.coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reduceMotion) tween(0) else tween(750, easing = FastOutSlowInEasing),
        label = "wiggly_progress"
    )

    val phaseState = if (!animated || reduceMotion || clamped <= 0.01f) {
        remember { mutableStateOf(0f) }
    } else {
        val transition = rememberInfiniteTransition(label = "wiggly_bar_phase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wiggly_bar_phase_val"
        )
    }

    val ampFactor by animateFloatAsState(
        targetValue = if (animated && !reduceMotion && animatedProgress > 0.02f) 1f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(450, easing = FastOutSlowInEasing),
        label = "wiggly_amp_factor"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h / 2f
        val thumbR = thumbRadius.toPx()
        val strokePx = strokeWidth.toPx()
        val usableStart = thumbR
        val usableEnd = (w - thumbR).coerceAtLeast(usableStart)
        val thumbX = usableStart + (usableEnd - usableStart) * animatedProgress

        // Inactive straight track from thumb to right edge
        val inactiveStart = (thumbX + thumbR + 2.dp.toPx()).coerceAtMost(usableEnd)
        if (inactiveStart < usableEnd) {
            drawLine(
                color = trackColor,
                start = Offset(inactiveStart, centerY),
                end = Offset(usableEnd, centerY),
                strokeWidth = strokePx * 0.85f,
                cap = StrokeCap.Round
            )
            // Subtle end dot matching Metrolist slider aesthetic
            drawCircle(
                color = activeColor.copy(alpha = 0.7f),
                radius = strokePx * 0.45f,
                center = Offset(usableEnd, centerY)
            )
        }

        // Active sinusoidal wave from start to thumb
        if (thumbX > usableStart + 1f) {
            val maxAmp = (h / 2f - strokePx).coerceAtLeast(0f)
            val amp = waveAmplitude.toPx().coerceAtMost(maxAmp) * ampFactor
            val wavelengthPx = waveLength.toPx().coerceAtLeast(16f)
            val freq = (2f * PI / wavelengthPx).toFloat()
            val phase = phaseState.value
            val span = (thumbX - usableStart).coerceAtLeast(1f)

            val path = Path()
            val step = 3f
            var x = usableStart
            while (x <= thumbX) {
                val t = (x - usableStart) / span
                // Smoothly taper wave right at start and thumb so it joins cleanly
                val taper = (sin(t * PI).toFloat() * 1.4f).coerceIn(0f, 1f)
                val y = centerY + sin((x - usableStart) * freq - phase) * amp * taper
                if (x == usableStart) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            path.lineTo(thumbX, centerY)

            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // Circular thumb dot
        drawCircle(
            color = activeColor,
            radius = thumbR,
            center = Offset(thumbX, centerY)
        )
    }
}

/**
 * Metrolist-style indeterminate wiggly progress bar for Gemini analysis & loading periods:
 * sweeps smoothly with the same sinusoidal wave, circular thumb dot, and straight inactive track.
 */
@Composable
fun WigglyProgressIndicator(
    modifier: Modifier = Modifier,
    height: Dp = 24.dp,
    primaryColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.primary,
    accentColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val reduceMotion = CropScanTheme.reduceMotion

    if (reduceMotion) {
        WigglyProgressBar(
            progress = 0.6f,
            activeColor = primaryColor,
            trackColor = primaryColor.copy(alpha = 0.22f),
            height = height,
            animated = false,
            modifier = modifier
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "wiggly_indeterminate")
    val sweepProgress by transition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wiggly_sweep"
    )
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wiggly_indet_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val centerY = h / 2f
        val thumbR = 5.5.dp.toPx()
        val strokePx = 3.5.dp.toPx()
        val usableStart = thumbR
        val usableEnd = (w - thumbR).coerceAtLeast(usableStart)
        val thumbX = usableStart + (usableEnd - usableStart) * sweepProgress

        // Inactive straight track from thumb to end
        val inactiveStart = (thumbX + thumbR + 2.dp.toPx()).coerceAtMost(usableEnd)
        if (inactiveStart < usableEnd) {
            drawLine(
                color = primaryColor.copy(alpha = 0.22f),
                start = Offset(inactiveStart, centerY),
                end = Offset(usableEnd, centerY),
                strokeWidth = strokePx * 0.85f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.65f),
                radius = strokePx * 0.45f,
                center = Offset(usableEnd, centerY)
            )
        }

        // Active sinusoidal wave up to thumb
        if (thumbX > usableStart + 1f) {
            val maxAmp = (h / 2f - strokePx).coerceAtLeast(0f)
            val amp = 3.5.dp.toPx().coerceAtMost(maxAmp)
            val wavelengthPx = 24.dp.toPx().coerceAtLeast(16f)
            val freq = (2f * PI / wavelengthPx).toFloat()
            val phase = phaseState.value
            val span = (thumbX - usableStart).coerceAtLeast(1f)

            val path = Path()
            val step = 3f
            var x = usableStart
            while (x <= thumbX) {
                val t = (x - usableStart) / span
                val taper = (sin(t * PI).toFloat() * 1.4f).coerceIn(0f, 1f)
                val y = centerY + sin((x - usableStart) * freq - phase) * amp * taper
                if (x == usableStart) path.moveTo(x, y) else path.lineTo(x, y)
                x += step
            }
            path.lineTo(thumbX, centerY)

            drawPath(
                path = path,
                color = primaryColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        // Circular thumb dot
        drawCircle(
            color = primaryColor,
            radius = thumbR,
            center = Offset(thumbX, centerY)
        )
    }
}

/**
 * Material 3 Expressive shape-morphing loading indicator built with androidx.graphics.shapes.
 * Smoothly morphs through SoftBurst -> Cookie9 -> Pentagon -> Pill -> Sunny -> Cookie4 -> Circle
 * while rotating. Supports both indeterminate mode and determinate pull-to-refresh progress.
 */
@Composable
fun ExpressiveShapeLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    progress: (() -> Float)? = null
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val morphs = remember {
        val polygons = listOf(
            RoundedPolygon.star(
                numVerticesPerRadius = 10,
                innerRadius = 0.72f,
                rounding = CornerRounding(0.24f)
            ).normalized(),
            RoundedPolygon.star(
                numVerticesPerRadius = 9,
                innerRadius = 0.78f,
                rounding = CornerRounding(0.32f)
            ).normalized(),
            RoundedPolygon(
                numVertices = 5,
                rounding = CornerRounding(0.28f)
            ).normalized(),
            RoundedPolygon.pill(
                width = 1.6f,
                height = 0.9f
            ).normalized(),
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.66f,
                rounding = CornerRounding(0.26f)
            ).normalized(),
            RoundedPolygon.star(
                numVerticesPerRadius = 4,
                innerRadius = 0.72f,
                rounding = CornerRounding(0.38f)
            ).normalized(),
            RoundedPolygon.circle(numVertices = 8).normalized()
        )
        List(polygons.size) { i ->
            Morph(polygons[i], polygons[(i + 1) % polygons.size])
        }
    }

    val androidPath = remember { android.graphics.Path() }
    val scaleMatrix = remember { android.graphics.Matrix() }

    val animProgressState = if (progress == null && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "expressive_shape_morph")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = morphs.size.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = morphs.size * 650, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "morph_cycle"
        )
    } else {
        null
    }

    val spinState = if (progress == null && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "expressive_shape_spin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin_angle"
        )
    } else {
        null
    }

    Canvas(modifier = modifier.size(38.dp)) {
        val total = when {
            progress != null -> (progress().coerceIn(0f, 1.4f) * (morphs.size - 1)).coerceAtLeast(0f)
            reduceMotion -> 0f
            else -> animProgressState?.value ?: 0f
        }
        val idx = total.toInt().coerceIn(0, morphs.lastIndex)
        val localFraction = (total - idx).coerceIn(0f, 1f)
        val rotation = when {
            progress != null -> progress().coerceIn(0f, 1.4f) * 220f
            reduceMotion -> 0f
            else -> (spinState?.value ?: 0f) + total * 55f
        }

        val pad = size.minDimension * 0.12f
        val drawDim = (size.minDimension - pad * 2f).coerceAtLeast(1f)
        val offsetX = (size.width - drawDim) / 2f
        val offsetY = (size.height - drawDim) / 2f

        androidPath.rewind()
        morphs[idx].toPath(localFraction, androidPath)
        scaleMatrix.reset()
        scaleMatrix.setScale(drawDim, drawDim)
        scaleMatrix.postTranslate(offsetX, offsetY)
        androidPath.transform(scaleMatrix)

        rotate(degrees = rotation) {
            drawPath(
                path = androidPath.asComposePath(),
                color = color
            )
        }
    }
}

/**
 * Contained Material 3 Expressive shape-morphing loading indicator inside a tonal circular surface.
 */
@Composable
fun ExpressiveContainedLoadingIndicator(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    elevation: Dp = 0.dp
) {
    androidx.compose.material3.Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = elevation,
        tonalElevation = if (elevation > 0.dp) 2.dp else 0.dp,
        modifier = modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            ExpressiveShapeLoadingIndicator(
                color = indicatorColor,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

/**
 * Circular sinusoidal wavy progress ring (Metrolist WavyCircularProgressIndicator pattern).
 */
@Composable
fun WavyCircularProgressRing(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 3.dp,
    waveAmplitude: Dp = 2.5.dp,
    lobes: Int = 10
) {
    val reduceMotion = CropScanTheme.reduceMotion
    if (reduceMotion) {
        Canvas(modifier = modifier) {
            drawCircle(
                color = color.copy(alpha = 0.7f),
                style = Stroke(width = strokeWidth.toPx())
            )
        }
        return
    }

    val transition = rememberInfiniteTransition(label = "wavy_circle")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavy_circle_phase"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokePx = strokeWidth.toPx()
        val amp = waveAmplitude.toPx()
        val baseR = (kotlin.math.min(w, h) / 2f - strokePx - amp).coerceAtLeast(8f)
        val steps = 120
        val path = Path()
        for (i in 0..steps) {
            val theta = (2f * PI * i / steps).toFloat()
            val r = baseR + amp * sin(lobes * theta - phase)
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}

/**
 * Applies soft DstIn gradient fading edges to scrollable rows/columns without heavy shadows.
 */
fun Modifier.fadingEdge(
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithContent

        val startPx = start.toPx().coerceAtMost(w / 2f)
        val endPx = end.toPx().coerceAtMost(w / 2f)
        val topPx = top.toPx().coerceAtMost(h / 2f)
        val bottomPx = bottom.toPx().coerceAtMost(h / 2f)

        if (startPx > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startX = 0f,
                    endX = startPx
                ),
                size = Size(startPx, h),
                blendMode = BlendMode.DstIn
            )
        }
        if (endPx > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startX = w - endPx,
                    endX = w
                ),
                topLeft = Offset(w - endPx, 0f),
                size = Size(endPx, h),
                blendMode = BlendMode.DstIn
            )
        }
        if (topPx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx
                ),
                size = Size(w, topPx),
                blendMode = BlendMode.DstIn
            )
        }
        if (bottomPx > 0f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = h - bottomPx,
                    endY = h
                ),
                topLeft = Offset(0f, h - bottomPx),
                size = Size(w, bottomPx),
                blendMode = BlendMode.DstIn
            )
        }
    }

/**
 * Staggered slide + scale + fade entrance animated purely on graphicsLayer.
 */
@Composable
fun Modifier.expressiveEntrance(index: Int): Modifier {
    val reduceMotion = CropScanTheme.reduceMotion
    if (reduceMotion) return this

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val delay = (index.coerceIn(0, 6) * 45)
    val anim by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 280, delayMillis = delay, easing = FastOutSlowInEasing),
        label = "expr_entrance"
    )
    return this.graphicsLayer {
        val v = anim
        alpha = v
        val s = 0.96f + 0.04f * v
        scaleX = s
        scaleY = s
        translationY = (1f - v) * 20f
    }
}

@Preview(name = "Charts Light", showBackground = true)
@Preview(name = "Charts Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ChartsPreview() {
    CropScanTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HealthBreakdownChart(stats = ScanStats(totalScans = 14, diseasesFound = 5, healthyCount = 9))
            ConfidenceGaugeCanvas(confidencePercent = 87.4f, severity = "High")
        }
    }
}
