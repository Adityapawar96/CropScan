package com.example.cropscan.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val CropScanShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/**
 * Computes segmented group item shape (20dp outer corners, 6dp inner corners)
 * that morphs smoothly toward 12dp on press.
 */
@Composable
fun segmentedGroupShape(
    index: Int,
    count: Int,
    isPressed: Boolean = false,
    outerRadius: Dp = 20.dp,
    innerRadius: Dp = 6.dp
): RoundedCornerShape {
    val reduceMotion = CropScanTheme.reduceMotion
    val targetInner = if (isPressed) 14.dp else innerRadius
    val animatedInner by animateDpAsState(
        targetValue = targetInner,
        animationSpec = if (reduceMotion) spring(stiffness = Spring.StiffnessHigh) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "seg_corner"
    )
    if (count <= 1) return RoundedCornerShape(outerRadius)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outerRadius,
            topEnd = outerRadius,
            bottomStart = animatedInner,
            bottomEnd = animatedInner
        )
        count - 1 -> RoundedCornerShape(
            topStart = animatedInner,
            topEnd = animatedInner,
            bottomStart = outerRadius,
            bottomEnd = outerRadius
        )
        else -> RoundedCornerShape(animatedInner)
    }
}

/**
 * Parametric scalloped botanical/cookie polygon shape (Metrolist-inspired) in pure Compose.
 */
class ScallopedBadgeShape(
    private val lobes: Int = 8,
    private val depthFraction: Float = 0.11f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val baseR = min(w, h) / 2f * (1f - depthFraction)
        val amp = min(w, h) / 2f * depthFraction
        val steps = (lobes * 14).coerceAtLeast(48)

        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps).toFloat()
            val r = baseR + amp * cos(lobes * theta)
            val x = cx + r * cos(theta)
            val y = cy + r * sin(theta)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}
