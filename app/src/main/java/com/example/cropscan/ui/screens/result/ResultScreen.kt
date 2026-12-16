package com.example.cropscan.ui.screens.result

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.cropscan.R
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.ml.DetectionCandidate
import com.example.cropscan.ml.DetectionResult
import com.example.cropscan.ui.components.ConfidenceGaugeCanvas
import com.example.cropscan.ui.components.GeminiReportContent
import com.example.cropscan.ui.components.ResultShimmerSkeleton
import com.example.cropscan.ui.components.SeverityBadge
import com.example.cropscan.ui.components.WigglyProgressIndicator
import com.example.cropscan.ui.components.pressScale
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
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onSaveClick = viewModel::saveToHistory,
        onScanAgainClick = onScanAgain,
        onAnalyzeGeminiClick = viewModel::analyzeWithGemini,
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

@OptIn(ExperimentalMaterial3Api::class)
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
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.diagnosis_result),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(CropScanSpacing.lg)
        ) {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                AsyncImage(
                    model = uiState.imageUri,
                    contentDescription = "Scanned crop leaf",
                    placeholder = painterResource(R.drawable.ic_leaf_magnifier),
                    error = painterResource(R.drawable.ic_leaf_magnifier),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    val dur = if (reduceMotion) 0 else 300
                    fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                },
                label = "result_state_content"
            ) { state ->
                when (state) {
                    is ResultUiState.Loading -> {
                        Column {
                            Text(
                                text = stringResource(R.string.analyzing_image),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.detection_engine_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(CropScanSpacing.lg))
                            ResultShimmerSkeleton()
                        }
                    }

                    is ResultUiState.Error -> {
                        Column {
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
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.scan_again))
                            }
                        }
                    }

                    is ResultUiState.Success -> {
                        val diseaseDisplay = if (state.isLowConfidence) {
                            stringResource(R.string.uncertain_result_with_guess, state.result.diseaseName)
                        } else {
                            state.result.diseaseName
                        }

                        Column(modifier = Modifier.animateContentSize()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.disease_format, diseaseDisplay),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.semantics { heading() }
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.confidence_percent,
                                            state.result.confidencePercent
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(CropScanSpacing.sm))
                                    SeverityBadge(severity = state.result.severity)
                                }

                                Spacer(modifier = Modifier.width(CropScanSpacing.md))

                                ConfidenceGaugeCanvas(
                                    confidencePercent = state.result.confidencePercent,
                                    severity = state.result.severity
                                )
                            }

                            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                            Text(
                                text = stringResource(R.string.top_predictions),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() }
                            )
                            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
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
                                            reduceMotion = reduceMotion
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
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
                                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                                GeminiAnalysisCard(
                                    geminiState = state.geminiState,
                                    reduceMotion = reduceMotion,
                                    onAnalyzeClick = onAnalyzeGeminiClick
                                )
                            } else if (state.savedGeminiReport != null) {
                                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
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
                                            com.example.cropscan.ui.components.GeminiScanBadge()
                                        }
                                        Spacer(modifier = Modifier.height(CropScanSpacing.sm))
                                        GeminiReportContent(report = state.savedGeminiReport)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(CropScanSpacing.xl))

                            if (!state.fromHistory) {
                                val saveInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = onSaveClick,
                                    enabled = !state.isSaving && !state.isSaved,
                                    interactionSource = saveInteraction,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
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

                            val scanAgainInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = onScanAgainClick,
                                interactionSource = scanAgainInteraction,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .pressScale(interactionSource = scanAgainInteraction)
                            ) {
                                Text(stringResource(R.string.scan_again))
                            }

                            Spacer(modifier = Modifier.height(CropScanSpacing.xs))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                TextButton(onClick = { onShareClick(state) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.share_result))
                                }

                                TextButton(onClick = { onSearchCureClick(state) }) {
                                    Icon(Icons.Rounded.Search, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.search_cure_google))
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
private fun GeminiAnalysisCard(
    geminiState: GeminiUiState,
    reduceMotion: Boolean,
    onAnalyzeClick: () -> Unit
) {
    val remaining = geminiState.remainingQuota
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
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
                        tint = MaterialTheme.colorScheme.primary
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
                        .clip(RoundedCornerShape(50))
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
                            Text(
                                text = stringResource(R.string.analyzing_with_gemini),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            WigglyProgressIndicator()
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
                                    modifier = Modifier.fillMaxWidth()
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
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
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
