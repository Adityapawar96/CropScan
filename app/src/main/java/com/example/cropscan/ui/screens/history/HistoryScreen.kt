package com.example.cropscan.ui.screens.history

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.example.cropscan.R
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.ui.components.CropScanSearchPill
import com.example.cropscan.ui.components.CropScanSnackbarHost
import com.example.cropscan.ui.components.EmptyStateView
import com.example.cropscan.ui.components.GeminiScanBadge
import com.example.cropscan.ui.components.HistoryShimmerList
import com.example.cropscan.ui.components.MetrolistPullToRefreshIndicator
import com.example.cropscan.ui.components.SelectionTopBar
import com.example.cropscan.ui.components.cropSharedElement
import com.example.cropscan.ui.components.expressiveEntrance
import com.example.cropscan.ui.components.fadingEdge
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import kotlin.math.roundToInt

private enum class HistoryFilter {
    ALL,
    GEMINI_AI,
    HIGH_SEVERITY
}

@Composable
fun HistoryRoute(
    onOpenRecord: (ScanRecord) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HistoryViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    DisposableEffect(viewModel) {
        onDispose {
            snackbarHostState.currentSnackbarData?.dismiss()
            viewModel.flushPendingDeletes()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HistoryEvent.ShowUndoDelete -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    launch {
                        val result = snackbarHostState.showSnackbar(
                            message = context.getString(R.string.deleted),
                            actionLabel = context.getString(R.string.undo),
                            duration = SnackbarDuration.Long
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.undoDelete(event.recordId)
                        } else {
                            viewModel.commitDelete(event.recordId)
                        }
                    }
                }
                is HistoryEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    launch {
                        snackbarHostState.showSnackbar(event.message)
                    }
                }
            }
        }
    }

    HistoryScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onRecordClick = onOpenRecord,
        onDeleteRecord = viewModel::deleteScan,
        onDeleteSelected = viewModel::deleteMultiple,
        onClearHistory = viewModel::clearAll,
        onRefresh = viewModel::refresh,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    snackbarHostState: SnackbarHostState,
    onRecordClick: (ScanRecord) -> Unit,
    onDeleteRecord: (ScanRecord) -> Unit,
    onClearHistory: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteSelected: (Set<Long>) -> Unit = {}
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.empty_history)
    )
    val reduceMotion = CropScanTheme.reduceMotion
    val haptics = rememberCropScanHaptics()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val pullToRefreshState = rememberPullToRefreshState()

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteSelectedDialog by rememberSaveable { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val inSelectionMode = selectedIds.isNotEmpty()

    BackHandler(enabled = inSelectionMode) {
        selectedIds = emptySet()
    }

    val filteredRecords by remember(uiState.records, query, filter) {
        derivedStateOf {
            val q = query.trim()
            uiState.records.filter { record ->
                val matchesFilter = when (filter) {
                    HistoryFilter.ALL -> true
                    HistoryFilter.GEMINI_AI -> record.source == ScanRecord.SOURCE_GEMINI
                    HistoryFilter.HIGH_SEVERITY -> {
                        val lower = record.diseaseName.lowercase()
                        !lower.contains("healthy") && !lower.contains("no disease") &&
                            lower != "none" && record.confidence >= 75f
                    }
                }
                val matchesQuery = q.isEmpty() ||
                    record.diseaseName.contains(q, ignoreCase = true) ||
                    record.cropType.contains(q, ignoreCase = true) ||
                    record.date.contains(q, ignoreCase = true)
                matchesFilter && matchesQuery
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { CropScanSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (inSelectionMode) {
                SelectionTopBar(
                    selectedCount = selectedIds.size,
                    onClearSelection = { selectedIds = emptySet() },
                    onSelectAll = {
                        haptics.tick()
                        selectedIds = if (selectedIds.size == filteredRecords.size) {
                            emptySet()
                        } else {
                            filteredRecords.map { it.id }.toSet()
                        }
                    },
                    onShareSelected = {
                        val chosen = uiState.records.filter { it.id in selectedIds }
                        if (chosen.isNotEmpty()) {
                            val summary = buildString {
                                appendLine("CropScan History Summary (${chosen.size} scans):")
                                appendLine()
                                chosen.forEachIndexed { idx, rec ->
                                    appendLine("${idx + 1}. ${rec.cropType} — ${rec.diseaseName} (${rec.confidence.roundToInt()}%) • ${rec.date}")
                                }
                            }
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, summary)
                                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_subject))
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                            selectedIds = emptySet()
                        }
                    },
                    onDeleteSelected = { showDeleteSelectedDialog = true }
                )
            } else {
                MediumTopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.history),
                            style = MaterialTheme.typography.headlineMedium
                        )
                    },
                    actions = {
                        if (uiState.records.isNotEmpty()) {
                            IconButton(onClick = { showClearDialog = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.clear_history),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                )
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            indicator = {
                MetrolistPullToRefreshIndicator(
                    state = pullToRefreshState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clipToBounds()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!uiState.isLoading && uiState.records.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CropScanSpacing.lg)
                            .padding(bottom = CropScanSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                    ) {
                        CropScanSearchPill(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = stringResource(R.string.search_history_hint)
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm),
                            modifier = Modifier.fadingEdge(end = 16.dp)
                        ) {
                            item(key = "filter_all") {
                                FilterChip(
                                    selected = filter == HistoryFilter.ALL,
                                    onClick = {
                                        haptics.tick()
                                        filter = HistoryFilter.ALL
                                    },
                                    label = { Text(stringResource(R.string.filter_all)) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    border = null
                                )
                            }
                            item(key = "filter_gemini") {
                                FilterChip(
                                    selected = filter == HistoryFilter.GEMINI_AI,
                                    onClick = {
                                        haptics.tick()
                                        filter = if (filter == HistoryFilter.GEMINI_AI) {
                                            HistoryFilter.ALL
                                        } else {
                                            HistoryFilter.GEMINI_AI
                                        }
                                    },
                                    label = { Text(stringResource(R.string.gemini_scan_badge)) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    border = null
                                )
                            }
                            item(key = "filter_high_sev") {
                                FilterChip(
                                    selected = filter == HistoryFilter.HIGH_SEVERITY,
                                    onClick = {
                                        haptics.tick()
                                        filter = if (filter == HistoryFilter.HIGH_SEVERITY) {
                                            HistoryFilter.ALL
                                        } else {
                                            HistoryFilter.HIGH_SEVERITY
                                        }
                                    },
                                    label = { Text(stringResource(R.string.filter_high_severity)) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    border = null
                                )
                            }
                        }
                    }
                }

                val contentState = when {
                    uiState.isLoading -> "loading"
                    uiState.records.isEmpty() -> "empty"
                    filteredRecords.isEmpty() -> "no_match"
                    else -> "list"
                }

                AnimatedContent(
                    targetState = contentState,
                    transitionSpec = {
                        val dur = if (reduceMotion) 0 else 250
                        fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                    },
                    label = "history_state",
                    modifier = Modifier.weight(1f)
                ) { mode ->
                    when (mode) {
                        "loading" -> HistoryShimmerList()

                        "empty" -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(CropScanSpacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            LottieAnimation(
                                composition = composition,
                                iterations = if (reduceMotion) 1 else LottieConstants.IterateForever,
                                isPlaying = !reduceMotion,
                                modifier = Modifier.size(200.dp)
                            )
                            Spacer(modifier = Modifier.height(CropScanSpacing.md))
                            Text(
                                text = stringResource(R.string.empty_history_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_history_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        "no_match" -> Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                icon = Icons.Rounded.SearchOff,
                                title = stringResource(R.string.no_matching_scans),
                                subtitle = stringResource(R.string.empty_history_subtitle),
                                actionLabel = stringResource(R.string.clear_filters),
                                onActionClick = {
                                    query = ""
                                    filter = HistoryFilter.ALL
                                }
                            )
                        }

                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CropScanSpacing.lg,
                                end = CropScanSpacing.lg,
                                top = CropScanSpacing.sm,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
                        ) {
                            itemsIndexed(
                                items = filteredRecords,
                                key = { _, item -> item.id },
                                contentType = { _, _ -> "history_record" }
                            ) { index, record ->
                                val isSelected = record.id in selectedIds
                                val dismissState = rememberSwipeToDismissBoxState()
                                val currentOnDelete by rememberUpdatedState(onDeleteRecord)

                                LaunchedEffect(record.id, uiState.undoCount) {
                                    if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                                        dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                                    }
                                    snapshotFlow { dismissState.currentValue }
                                        .collect { value ->
                                            if (value == SwipeToDismissBoxValue.StartToEnd ||
                                                value == SwipeToDismissBoxValue.EndToStart
                                            ) {
                                                haptics.reject()
                                                currentOnDelete(record)
                                            }
                                        }
                                }

                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = !inSelectionMode,
                                    enableDismissFromEndToStart = !inSelectionMode,
                                    modifier = Modifier
                                        .animateItem()
                                        .expressiveEntrance(index),
                                    backgroundContent = {
                                        val alignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                                            Alignment.CenterStart
                                        } else {
                                            Alignment.CenterEnd
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(MaterialTheme.shapes.medium)
                                                .background(MaterialTheme.colorScheme.errorContainer)
                                                .padding(horizontal = CropScanSpacing.lg),
                                            contentAlignment = alignment
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = stringResource(R.string.deleted),
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                ) {
                                    HistoryScanCard(
                                        record = record,
                                        selected = isSelected,
                                        onClick = {
                                            if (inSelectionMode) {
                                                haptics.tick()
                                                selectedIds = if (isSelected) {
                                                    selectedIds - record.id
                                                } else {
                                                    selectedIds + record.id
                                                }
                                            } else {
                                                onRecordClick(record)
                                            }
                                        },
                                        onLongClick = {
                                            haptics.longPress()
                                            selectedIds = if (isSelected) {
                                                selectedIds - record.id
                                            } else {
                                                selectedIds + record.id
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_history_confirm_title)) },
            text = { Text(stringResource(R.string.clear_history_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        haptics.reject()
                        onClearHistory()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.clear_history),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteSelectedDialog) {
        val count = selectedIds.size
        AlertDialog(
            onDismissRequest = { showDeleteSelectedDialog = false },
            title = { Text(stringResource(R.string.delete_selected_title)) },
            text = { Text(stringResource(R.string.delete_selected_body, count)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteSelectedDialog = false
                        haptics.reject()
                        val toDelete = selectedIds
                        selectedIds = emptySet()
                        onDeleteSelected(toDelete)
                    }
                ) {
                    Text(
                        text = stringResource(R.string.deleted),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelectedDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryScanCard(
    record: ScanRecord,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val imageRequest = remember(record.imagePath) {
        ImageRequest.Builder(context)
            .data(record.imagePath)
            .size(256)
            .crossfade(false)
            .build()
    }
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "history_card_sel"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interactionSource = interactionSource)
            .semantics(mergeDescendants = true) {}
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(CropScanSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = record.diseaseName,
                    placeholder = painterResource(R.drawable.ic_leaf_magnifier),
                    error = painterResource(R.drawable.ic_leaf_magnifier),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .cropSharedElement("scan_image_${record.id}")
                        .clip(MaterialTheme.shapes.small)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(Color.Black.copy(alpha = 0.36f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(CropScanSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = record.cropType,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (record.source == ScanRecord.SOURCE_GEMINI) {
                        Spacer(modifier = Modifier.width(6.dp))
                        GeminiScanBadge()
                    }
                }
                Text(
                    text = "${record.diseaseName} • ${record.confidence.roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = record.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "History Light", showBackground = true)
@Preview(name = "History Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HistoryScreenPreview() {
    CropScanTheme {
        HistoryScreen(
            uiState = HistoryUiState(
                isLoading = false,
                records = listOf(
                    ScanRecord(
                        id = 1L,
                        imagePath = "",
                        diseaseName = "Banana Sigatoka",
                        confidence = 89.2f,
                        date = "15 Dec 2026, 04:20 PM",
                        cropType = "Banana"
                    ),
                    ScanRecord(
                        id = 2L,
                        imagePath = "",
                        diseaseName = "Cotton Healthy",
                        confidence = 95.4f,
                        date = "14 Dec 2026, 11:05 AM",
                        cropType = "Cotton"
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onRecordClick = {},
            onDeleteRecord = {},
            onClearHistory = {},
            onRefresh = {}
        )
    }
}
