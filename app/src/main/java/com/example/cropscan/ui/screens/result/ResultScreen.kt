package com.example.cropscan.ui.screens.result

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.cropscan.R
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.ml.DetectionCandidate
import com.example.cropscan.ml.DetectionResult
import com.example.cropscan.ui.components.CropScanSnackbarHost
import com.example.cropscan.ui.components.ExpressiveContainedLoadingIndicator
import com.example.cropscan.ui.components.ExpressiveShapeLoadingIndicator
import com.example.cropscan.ui.components.GeminiReportContent
import com.example.cropscan.ui.components.GeminiScanBadge
import com.example.cropscan.ui.components.LiquidLeafBackground
import com.example.cropscan.ui.components.MetrolistSquircleIconButton
import com.example.cropscan.ui.components.ResultShimmerSkeleton
import com.example.cropscan.ui.components.SeverityBadge
import com.example.cropscan.ui.components.WavyCircularProgressRing
import com.example.cropscan.ui.components.WigglyProgressBar
import com.example.cropscan.ui.components.WigglyProgressIndicator
import com.example.cropscan.ui.components.cropSharedElement
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.components.rememberImageTonalColors
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import org.koin.androidx.compose.koinViewModel
import java.util.Locale

@Composable
fun ResultRoute(
    imageUri: String,
    fromHistory: Boolean,
    scanId: Long,
    onNavigateBack: () -> Unit,
    onNavigateHistory: () -> Unit,
    onScanAgain: () -> Unit,
    onAskGemini: (String) -> Unit = {},
    onOpenEncyclopedia: (String) -> Unit = {},
    viewModel: ResultViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(imageUri, fromHistory, scanId) {
        viewModel.analyze(imageUri, fromHistory, scanId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ResultEvent.NavigateToHistory -> onNavigateHistory()
                is ResultEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    ResultScreen(
        uiState = uiState,
        scanId = scanId,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onSaveClick = viewModel::saveToHistory,
        onScanAgainClick = onScanAgain,
        onAnalyzeGeminiClick = viewModel::analyzeWithGemini,
        onAskGeminiClick = { state ->
            val crop = state.result.cropType.ifBlank { "crop" }
            onAskGemini("My $crop plant was diagnosed with ${state.result.diseaseName} (${state.result.severity} severity). What immediate actions and organic treatments should I follow?")
        },
        onOpenEncyclopediaClick = onOpenEncyclopedia,
        onShareClick = { state ->
            val shareText = buildString {
                appendLine("CropScan Diagnosis:")
                appendLine()
                appendLine("Disease: ${state.result.diseaseName}")
                appendLine("Confidence: ${String.format(Locale.US, "%.1f%%", state.result.confidencePercent)}")
                appendLine("Severity: ${state.result.severity}")
                appendLine()
                appendLine("Treatment:")
                append(state.result.treatment)
                val gemini = state.geminiState
                if (gemini is GeminiUiState.Success) {
                    appendLine()
                    appendLine()
                    appendLine("Detailed AI Analysis:")
                    append(gemini.report.toPlainSummary())
                }
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_subject))
                type = "text/plain"
            }
            context.startActivity(Intent.createChooser(sendIntent, null))
        },
        onSearchCureClick = { state ->
            val query = "${state.result.diseaseName} treatment cure"
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
            )
            context.startActivity(intent)
        }
    )
}

@Composable
fun ResultScreen(
    uiState: ResultUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onSaveClick: () -> Unit,
    onScanAgainClick: () -> Unit,
    onAnalyzeGeminiClick: () -> Unit,
    onShareClick: (ResultUiState.Success) -> Unit,
    onSearchCureClick: (ResultUiState.Success) -> Unit,
    modifier: Modifier = Modifier,
    scanId: Long = -1L,
    onAskGeminiClick: (ResultUiState.Success) -> Unit = {},
    onOpenEncyclopediaClick: (String) -> Unit = {}
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val isPureBlack = CropScanTheme.extendedColors.isPureBlack
    val haptics = rememberCropScanHaptics()
    val tonalPalette = rememberImageTonalColors(uiState.imageUri)
    val backdropColor = tonalPalette.backdrop
    val accentColor = tonalPalette.accent

    val surfaceContainerLow = MaterialTheme.colorScheme.surfaceContainerLow
    val tonalSurface = remember(backdropColor, surfaceContainerLow, isPureBlack) {
        if (isPureBlack) Color(0xFF0E0E0E) else lerp(backdropColor, surfaceContainerLow, 0.56f)
    }
    val tonalChipSurface = remember(accentColor, backdropColor, isPureBlack) {
        if (isPureBlack) Color(0xFF1A1A1A) else lerp(backdropColor, accentColor, 0.16f)
    }
    val onAccent = if (accentColor.luminance() > 0.45f) Color(0xFF141414) else Color.White

    var heroExpanded by rememberSaveable { mutableStateOf(true) }
    var showZoomViewer by rememberSaveable { mutableStateOf(false) }
    val heroMaxHeight by animateDpAsState(
        targetValue = if (heroExpanded) 276.dp else 164.dp,
        animationSpec = if (reduceMotion) tween(0) else tween(280, easing = FastOutSlowInEasing),
        label = "hero_artwork_height"
    )

    Box(modifier = modifier.fillMaxSize()) {
        LiquidLeafBackground(
            baseColor = backdropColor,
            poolColorA = tonalPalette.secondaryPool,
            poolColorB = accentColor.copy(alpha = if (isPureBlack) 0.12f else 0.18f),
            modifier = Modifier.fillMaxSize()
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { CropScanSnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = CropScanSpacing.lg, vertical = CropScanSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetrolistSquircleIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Back",
                        onClick = {
                            haptics.tick()
                            onNavigateBack()
                        },
                        containerColor = tonalChipSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = CircleShape,
                        size = 48.dp
                    )

                    Surface(
                        shape = CircleShape,
                        color = tonalChipSurface,
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.diagnosis_result),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = CropScanSpacing.lg, vertical = 8.dp)
                        )
                    }

                    if (uiState is ResultUiState.Success) {
                        MetrolistSquircleIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.share_result),
                            onClick = {
                                haptics.tick()
                                onShareClick(uiState)
                            },
                            containerColor = tonalChipSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = CircleShape,
                            size = 48.dp
                        )
                    } else {
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = CropScanSpacing.lg, vertical = CropScanSpacing.sm)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (uiState is ResultUiState.Loading) {
                            WavyCircularProgressRing(
                                color = accentColor,
                                modifier = Modifier.size(heroMaxHeight + 22.dp)
                            )
                        }

                        val imageModifier = Modifier
                            .height(heroMaxHeight)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .let { base ->
                                if (scanId > 0L) base.cropSharedElement("scan_image_$scanId") else base
                            }
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                haptics.tick()
                                heroExpanded = !heroExpanded
                            }

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = tonalSurface,
                            tonalElevation = 2.dp,
                            modifier = imageModifier
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = uiState.imageUri,
                                    contentDescription = "Scanned crop leaf",
                                    placeholder = painterResource(R.drawable.ic_leaf_magnifier),
                                    error = painterResource(R.drawable.ic_leaf_magnifier),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (uiState.imageUri.isNotBlank()) {
                                    Surface(
                                        onClick = {
                                            haptics.tick()
                                            showZoomViewer = true
                                        },
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.52f),
                                        contentColor = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(10.dp)
                                            .size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ZoomIn,
                                                contentDescription = "Zoom leaf photo",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(CropScanSpacing.xl))

                AnimatedContent(
                    targetState = uiState,
                    transitionSpec = {
                        val dur = if (reduceMotion) 0 else 280
                        fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                    },
                    label = "result_state_content"
                ) { state ->
                    when (state) {
                        is ResultUiState.Loading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                                ) {
                                    ExpressiveContainedLoadingIndicator(
                                        containerColor = tonalChipSurface,
                                        indicatorColor = accentColor,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.analyzing_image),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = accentColor
                                    )
                                }
                                WigglyProgressIndicator(
                                    primaryColor = accentColor,
                                    secondaryColor = MaterialTheme.colorScheme.primary,
                                    accentColor = MaterialTheme.colorScheme.tertiary
                                )
                                Text(
                                    text = stringResource(R.string.detection_engine_message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                ResultShimmerSkeleton()
                            }
                        }

                        is ResultUiState.Error -> {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = tonalSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                                    Text(
                                        text = stringResource(R.string.disease_format, "Failed"),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.height(CropScanSpacing.xs))
                                    Text(
                                        text = stringResource(R.string.error_format, state.message),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(CropScanSpacing.md))
                                    Text(
                                        text = stringResource(R.string.analysis_unavailable),
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = stringResource(R.string.retake_and_try),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(CropScanSpacing.lg))
                                    OutlinedButton(
                                        onClick = onScanAgainClick,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.scan_again))
                                    }
                                }
                            }
                        }

                        is ResultUiState.Success -> {
                            val diseaseDisplay = if (state.isLowConfidence) {
                                stringResource(R.string.uncertain_result_with_guess, state.result.diseaseName)
                            } else {
                                state.result.diseaseName
                            }
                            var predictionsExpanded by rememberSaveable { mutableStateOf(false) }
                            val chevronRotation by animateFloatAsState(
                                targetValue = if (predictionsExpanded) 180f else 0f,
                                animationSpec = if (reduceMotion) tween(0) else tween(220),
                                label = "pred_chevron"
                            )

                            Column(modifier = Modifier.animateContentSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = diseaseDisplay,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.semantics { heading() }
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                                        ) {
                                            Text(
                                                text = state.result.cropType,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            SeverityBadge(severity = state.result.severity)
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(CropScanSpacing.sm))

                                    // Connected squircle action cluster (Metrolist PlayerConnectedButtonGroup pattern)
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        MetrolistSquircleIconButton(
                                            icon = Icons.Rounded.AutoAwesome,
                                            contentDescription = stringResource(R.string.ask_ai_about_result),
                                            onClick = {
                                                haptics.tick()
                                                onAskGeminiClick(state)
                                            },
                                            containerColor = tonalChipSurface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(
                                                topStart = 14.dp,
                                                bottomStart = 14.dp,
                                                topEnd = 6.dp,
                                                bottomEnd = 6.dp
                                            ),
                                            size = 48.dp
                                        )
                                        MetrolistSquircleIconButton(
                                            icon = Icons.Rounded.Search,
                                            contentDescription = stringResource(R.string.search_cure_google),
                                            onClick = {
                                                haptics.tick()
                                                onSearchCureClick(state)
                                            },
                                            containerColor = tonalChipSurface,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                            shape = RoundedCornerShape(6.dp),
                                            size = 48.dp
                                        )
                                        if (!state.fromHistory) {
                                            val isSaved = state.isSaved
                                            MetrolistSquircleIconButton(
                                                icon = if (isSaved) Icons.Rounded.BookmarkAdded else Icons.Rounded.Bookmark,
                                                contentDescription = if (isSaved) {
                                                    stringResource(R.string.saved)
                                                } else {
                                                    stringResource(R.string.save_history)
                                                },
                                                onClick = {
                                                    haptics.confirm()
                                                    onSaveClick()
                                                },
                                                enabled = !state.isSaving && !state.isSaved,
                                                containerColor = if (isSaved) accentColor else tonalChipSurface,
                                                contentColor = if (isSaved) onAccent else MaterialTheme.colorScheme.onSurface,
                                                shape = RoundedCornerShape(
                                                    topStart = 6.dp,
                                                    bottomStart = 6.dp,
                                                    topEnd = 14.dp,
                                                    bottomEnd = 14.dp
                                                ),
                                                size = 48.dp
                                            )
                                        } else {
                                            MetrolistSquircleIconButton(
                                                icon = Icons.Rounded.Share,
                                                contentDescription = stringResource(R.string.share_result),
                                                onClick = {
                                                    haptics.tick()
                                                    onShareClick(state)
                                                },
                                                containerColor = tonalChipSurface,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                shape = RoundedCornerShape(
                                                    topStart = 6.dp,
                                                    bottomStart = 6.dp,
                                                    topEnd = 14.dp,
                                                    bottomEnd = 14.dp
                                                ),
                                                size = 48.dp
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                                WigglyProgressBar(
                                    progress = (state.result.confidencePercent / 100f).coerceIn(0f, 1f),
                                    activeColor = accentColor,
                                    trackColor = accentColor.copy(alpha = 0.22f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.confidence_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", state.result.confidencePercent),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                }

                                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                                Surface(
                                    onClick = {
                                        haptics.tick()
                                        predictionsExpanded = !predictionsExpanded
                                    },
                                    shape = MaterialTheme.shapes.large,
                                    color = tonalSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = stringResource(R.string.top_predictions),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.semantics { heading() }
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = if (predictionsExpanded) "Collapse" else "Expand",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = predictionsExpanded,
                                            enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn() + expandVertically(),
                                            exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut() + shrinkVertically()
                                        ) {
                                            Column(modifier = Modifier.padding(top = CropScanSpacing.md)) {
                                                if (state.result.topPredictions.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.top_predictions_unavailable),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)) {
                                                        state.result.topPredictions.forEachIndexed { index, candidate ->
                                                            PredictionBarRow(
                                                                rank = index + 1,
                                                                candidate = candidate,
                                                                accentColor = accentColor,
                                                                reduceMotion = reduceMotion
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(CropScanSpacing.md))

                                Card(
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = tonalSurface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                                        Text(
                                            text = stringResource(R.string.description),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.semantics { heading() }
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = state.result.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Spacer(modifier = Modifier.height(CropScanSpacing.md))

                                        Text(
                                            text = stringResource(R.string.treatment),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.semantics { heading() }
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = state.result.treatment,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (!state.fromHistory) {
                                    Spacer(modifier = Modifier.height(CropScanSpacing.md))

                                    GeminiAnalysisCard(
                                        geminiState = state.geminiState,
                                        tonalSurface = tonalSurface,
                                        accentColor = accentColor,
                                        reduceMotion = reduceMotion,
                                        onAnalyzeClick = {
                                            haptics.tick()
                                            onAnalyzeGeminiClick()
                                        }
                                    )
                                } else if (state.savedGeminiReport != null) {
                                    Spacer(modifier = Modifier.height(CropScanSpacing.md))

                                    Card(
                                        shape = MaterialTheme.shapes.large,
                                        colors = CardDefaults.cardColors(containerColor = tonalSurface),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.gemini_analysis_title),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                GeminiScanBadge()
                                            }
                                            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
                                            GeminiReportContent(report = state.savedGeminiReport)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                                if (!state.fromHistory) {
                                    val saveInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = {
                                            haptics.confirm()
                                            onSaveClick()
                                        },
                                        enabled = !state.isSaving && !state.isSaved,
                                        interactionSource = saveInteraction,
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = accentColor,
                                            contentColor = onAccent
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .pressScale(
                                                enabled = !state.isSaving && !state.isSaved,
                                                interactionSource = saveInteraction
                                            )
                                    ) {
                                        Text(
                                            text = if (state.isSaved) {
                                                stringResource(R.string.saved_to_history)
                                            } else {
                                                stringResource(R.string.save_history)
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(CropScanSpacing.sm))
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                                ) {
                                    val scanAgainInteraction = remember { MutableInteractionSource() }
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tick()
                                            onScanAgainClick()
                                        },
                                        interactionSource = scanAgainInteraction,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .pressScale(interactionSource = scanAgainInteraction)
                                    ) {
                                        Text(stringResource(R.string.scan_again))
                                    }

                                    val knownCrop = remember(state.result.cropType) {
                                        val c = state.result.cropType.trim()
                                        when {
                                            c.contains("banana", ignoreCase = true) -> "Banana"
                                            c.contains("brinjal", ignoreCase = true) ||
                                                c.contains("eggplant", ignoreCase = true) -> "Brinjal"
                                            c.contains("cotton", ignoreCase = true) -> "Cotton"
                                            c.contains("maize", ignoreCase = true) ||
                                                c.contains("corn", ignoreCase = true) -> "Maize"
                                            else -> null
                                        }
                                    }
                                    if (knownCrop != null) {
                                        FilledTonalButton(
                                            onClick = {
                                                haptics.tick()
                                                onOpenEncyclopediaClick(knownCrop)
                                            },
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 50.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.view_encyclopedia))
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = CropScanSpacing.xs),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    TextButton(
                                        onClick = {
                                            haptics.tick()
                                            onAskGeminiClick(state)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.ask_ai_about_result))
                                    }
                                }

                                Spacer(modifier = Modifier.height(CropScanSpacing.md))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showZoomViewer && uiState.imageUri.isNotBlank()) {
        ZoomableImageDialog(
            imageUri = uiState.imageUri,
            onDismiss = { showZoomViewer = false }
        )
    }
}

@Composable
private fun ZoomableImageDialog(
    imageUri: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.4f
                            }
                        },
                        onTap = {
                            if (scale <= 1.05f) onDismiss()
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                    }
                }
        ) {
            AsyncImage(
                model = imageUri,
                contentDescription = "Zoomed crop leaf",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(CropScanSpacing.lg)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close zoom",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun GeminiAnalysisCard(
    geminiState: GeminiUiState,
    tonalSurface: Color,
    accentColor: Color,
    reduceMotion: Boolean,
    onAnalyzeClick: () -> Unit
) {
    val remaining = geminiState.remainingQuota
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = tonalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor
                    )
                    Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                    Text(
                        text = stringResource(R.string.gemini_analysis_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (remaining > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        )
                        .padding(horizontal = CropScanSpacing.sm, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.gemini_daily_limit_badge,
                            remaining,
                            GeminiDiseaseAnalyzer.MAX_DAILY_SCANS
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (remaining > 0) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.sm))

            AnimatedContent(
                targetState = geminiState,
                transitionSpec = {
                    val dur = if (reduceMotion) 0 else 240
                    fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                },
                label = "gemini_analysis_state"
            ) { state ->
                when (state) {
                    is GeminiUiState.Idle -> {
                        Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)) {
                            val interaction = remember { MutableInteractionSource() }
                            val enabled = state.remainingQuota > 0
                            FilledTonalButton(
                                onClick = onAnalyzeClick,
                                enabled = enabled,
                                interactionSource = interaction,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .pressScale(enabled = enabled, interactionSource = interaction)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                                Text(stringResource(R.string.analyze_with_gemini))
                            }
                            if (!enabled) {
                                Text(
                                    text = stringResource(R.string.gemini_daily_limit_reached),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    is GeminiUiState.Loading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                            ) {
                                ExpressiveShapeLoadingIndicator(
                                    color = accentColor,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = stringResource(R.string.analyzing_with_gemini),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = accentColor
                                )
                            }
                            WigglyProgressIndicator(
                                primaryColor = accentColor,
                                secondaryColor = MaterialTheme.colorScheme.primary,
                                accentColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    is GeminiUiState.Success -> {
                        GeminiReportContent(report = state.report)
                    }

                    is GeminiUiState.Error -> {
                        Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            if (!state.limitReached && state.remainingQuota > 0) {
                                OutlinedButton(
                                    onClick = onAnalyzeClick,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(stringResource(R.string.retry_gemini_analysis))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PredictionBarRow(
    rank: Int,
    candidate: DetectionCandidate,
    accentColor: Color,
    reduceMotion: Boolean
) {
    var ready by remember(candidate.label) { mutableStateOf(reduceMotion) }
    LaunchedEffect(candidate.label) { ready = true }

    val progress by animateFloatAsState(
        targetValue = if (ready) (candidate.confidencePercent / 100f).coerceIn(0f, 1f) else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(650, easing = FastOutSlowInEasing),
        label = "candidate_bar"
    )

    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "$rank. ${candidate.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = String.format(Locale.US, "%.1f%%", candidate.confidencePercent),
                style = MaterialTheme.typography.labelLarge,
                color = accentColor
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accentColor)
            )
        }
    }
}

@Preview(name = "Result Light", showBackground = true)
@Preview(name = "Result Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultScreenPreview() {
    CropScanTheme {
        ResultScreen(
            uiState = ResultUiState.Success(
                imageUri = "",
                result = DetectionResult(
                    diseaseName = "Banana Sigatoka",
                    confidencePercent = 87.4f,
                    severity = "High",
                    description = "Visual patterns suggest the presence of spot-like lesions on the leaf surface.",
                    treatment = "Remove infected leaves, improve air circulation, and apply recommended fungicides.",
                    cropType = "Banana",
                    topPredictions = listOf(
                        DetectionCandidate("Banana Sigatoka", 87.4f),
                        DetectionCandidate("Banana Healthy", 9.8f),
                        DetectionCandidate("Brinjal Leaf Spot", 2.8f)
                    ),
                    lowConfidence = false
                ),
                isLowConfidence = false,
                fromHistory = false
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onSaveClick = {},
            onScanAgainClick = {},
            onAnalyzeGeminiClick = {},
            onShareClick = {},
            onSearchCureClick = {}
        )
    }
}
