package com.example.cropscan.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cropscan.R
import com.example.cropscan.data.remote.GeminiDiagnosisReport
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme

/**
 * Custom Gemini 4-point sparkle logo (with optional chat-bubble contour) rendered via Compose Canvas.
 */
@Composable
fun GeminiChatbotLogo(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    primaryTint: Color = MaterialTheme.colorScheme.onPrimary,
    accentTint: Color = MaterialTheme.colorScheme.primaryContainer,
    showBubble: Boolean = true
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        if (showBubble) {
            // Chat bubble contour
            val bubble = Path().apply {
                moveTo(w * 0.14f, h * 0.16f)
                lineTo(w * 0.86f, h * 0.16f)
                quadraticTo(w * 0.94f, h * 0.16f, w * 0.94f, h * 0.28f)
                lineTo(w * 0.94f, h * 0.72f)
                quadraticTo(w * 0.94f, h * 0.82f, w * 0.84f, h * 0.82f)
                lineTo(w * 0.36f, h * 0.82f)
                lineTo(w * 0.16f, h * 0.94f)
                lineTo(w * 0.20f, h * 0.82f)
                lineTo(w * 0.14f, h * 0.82f)
                quadraticTo(w * 0.06f, h * 0.82f, w * 0.06f, h * 0.72f)
                lineTo(w * 0.06f, h * 0.28f)
                quadraticTo(w * 0.06f, h * 0.16f, w * 0.14f, h * 0.16f)
                close()
            }
            drawPath(
                path = bubble,
                color = primaryTint.copy(alpha = 0.20f)
            )
        }

        // Four-point Gemini star in center
        val cx = if (showBubble) w * 0.48f else w * 0.46f
        val cy = if (showBubble) h * 0.49f else h * 0.53f
        val rOuter = if (showBubble) w * 0.24f else w * 0.36f
        val rInner = if (showBubble) w * 0.055f else w * 0.085f
        val star = Path().apply {
            moveTo(cx, cy - rOuter)
            quadraticTo(cx + rInner, cy - rInner, cx + rOuter, cy)
            quadraticTo(cx + rInner, cy + rInner, cx, cy + rOuter)
            quadraticTo(cx - rInner, cy + rInner, cx - rOuter, cy)
            quadraticTo(cx - rInner, cy - rInner, cx, cy - rOuter)
            close()
        }
        drawPath(
            path = star,
            brush = Brush.linearGradient(listOf(primaryTint, accentTint))
        )

        // Secondary mini sparkle
        val mx = if (showBubble) w * 0.75f else w * 0.78f
        val my = if (showBubble) h * 0.33f else h * 0.23f
        val mr = if (showBubble) w * 0.09f else w * 0.14f
        val miniStar = Path().apply {
            moveTo(mx, my - mr)
            quadraticTo(mx + mr * 0.2f, my - mr * 0.2f, mx + mr, my)
            quadraticTo(mx + mr * 0.2f, my + mr * 0.2f, mx, my + mr)
            quadraticTo(mx - mr * 0.2f, my + mr * 0.2f, mx - mr, my)
            quadraticTo(mx - mr * 0.2f, my - mr * 0.2f, mx, my - mr)
            close()
        }
        drawPath(path = miniStar, color = primaryTint)
    }
}

@Composable
fun GeminiScanBadge(modifier: Modifier = Modifier) {
    val bgColor = MaterialTheme.colorScheme.tertiaryContainer
    val fgColor = MaterialTheme.colorScheme.onTertiaryContainer
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.gemini_scan_badge),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor
        )
    }
}

@Composable
fun GeminiReportContent(report: GeminiDiagnosisReport) {
    val extended = CropScanTheme.extendedColors
    if (!report.imageValid) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(extended.severityMediumContainer)
                .padding(CropScanSpacing.md),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = extended.onSeverityMediumContainer
            )
            Spacer(modifier = Modifier.width(CropScanSpacing.sm))
            Text(
                text = report.imageFeedback.ifBlank {
                    stringResource(R.string.retake_clear_photo)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = extended.onSeverityMediumContainer
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (report.diseaseName.isNotBlank()) {
                Text(
                    text = report.diseaseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (report.scientificName.isNotBlank()) {
                Text(
                    text = report.scientificName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            val metaParts = listOfNotNull(
                report.crop.takeIf { it.isNotBlank() }?.let { "${stringResource(R.string.label_crop)}: $it" },
                report.healthStatus.takeIf { it.isNotBlank() },
                report.causeType.takeIf { it.isNotBlank() },
                report.confidence.takeIf { it.isNotBlank() }?.let { "${stringResource(R.string.confidence_label)}: $it" },
                report.severity.takeIf { it.isNotBlank() && !it.equals("None", true) }
                    ?.let { "${stringResource(R.string.severity)}: $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (report.explanation.isNotBlank()) {
            Text(
                text = report.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        GeminiBulletSection(stringResource(R.string.observed_symptoms), report.symptomsObserved)
        GeminiBulletSection(stringResource(R.string.alternative_possibilities), report.alternativePossibilities)

        if (
            report.immediateActions.isNotEmpty() ||
            report.organicTreatments.isNotEmpty() ||
            report.chemicalTreatments.isNotEmpty() ||
            report.culturalPractices.isNotEmpty()
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            GeminiBulletSection(stringResource(R.string.immediate_actions), report.immediateActions)
            GeminiBulletSection(stringResource(R.string.organic_remedies), report.organicTreatments)

            if (report.chemicalTreatments.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.chemical_options),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    report.chemicalTreatments.forEach { chem ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(CropScanSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = chem.activeIngredient,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val dosageLabel = stringResource(R.string.label_dosage)
                            val freqLabel = stringResource(R.string.label_frequency)
                            val details = listOfNotNull(
                                chem.dosage.takeIf { it.isNotBlank() }?.let { "$dosageLabel: $it" },
                                chem.frequency.takeIf { it.isNotBlank() }?.let { "$freqLabel: $it" }
                            ).joinToString(" • ")
                            if (details.isNotBlank()) {
                                Text(
                                    text = details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (chem.notes.isNotBlank()) {
                                Text(
                                    text = chem.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            GeminiBulletSection(stringResource(R.string.cultural_practices), report.culturalPractices)
        }

        GeminiBulletSection(stringResource(R.string.prevention_title), report.prevention)

        if (report.safetyWarnings.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(CropScanSpacing.md),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.safety_warnings),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                report.safetyWarnings.forEach { warning ->
                    Text(
                        text = "• $warning",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        if (report.expertConsultationNeeded || report.disclaimer.isNotBlank()) {
            val consultNote = stringResource(R.string.expert_consult_note)
            val footer = buildString {
                if (report.expertConsultationNeeded) {
                    append(consultNote)
                }
                if (report.disclaimer.isNotBlank()) {
                    if (isNotEmpty()) append(" ")
                    append(report.disclaimer)
                }
            }
            Text(
                text = footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GeminiBulletSection(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        items.forEach { item ->
            Text(
                text = "• $item",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
