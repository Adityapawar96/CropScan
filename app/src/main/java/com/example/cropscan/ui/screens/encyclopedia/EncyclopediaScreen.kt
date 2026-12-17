package com.example.cropscan.ui.screens.encyclopedia

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cropscan.R
import com.example.cropscan.data.model.DiseaseInfo
import com.example.cropscan.ui.components.CropScanSearchPill
import com.example.cropscan.ui.components.EmptyStateView
import com.example.cropscan.ui.components.expressiveEntrance
import com.example.cropscan.ui.components.fadingEdge
import com.example.cropscan.ui.components.plantIconRes
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import org.koin.androidx.compose.koinViewModel

@Composable
fun EncyclopediaRoute(
    plantName: String?,
    onNavigateBack: () -> Unit,
    viewModel: EncyclopediaViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(plantName) {
        viewModel.setPlantFilter(plantName)
    }

    EncyclopediaScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onToggleExpanded = viewModel::toggleExpanded
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EncyclopediaScreen(
    uiState: EncyclopediaUiState,
    onNavigateBack: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleExpanded: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val title = if (uiState.plantFilter != null) {
        "${uiState.plantFilter} Information"
    } else {
        stringResource(R.string.encyclopedia)
    }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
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
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = stringResource(R.string.encyclopedia_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = CropScanSpacing.lg)
            )

            Spacer(modifier = Modifier.height(CropScanSpacing.md))

            CropScanSearchPill(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = stringResource(R.string.search_diseases_hint),
                modifier = Modifier.padding(horizontal = CropScanSpacing.lg)
            )

            Spacer(modifier = Modifier.height(CropScanSpacing.sm))

            if (uiState.diseases.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateView(
                        icon = Icons.Rounded.SearchOff,
                        title = stringResource(R.string.no_matching_diseases),
                        subtitle = stringResource(R.string.encyclopedia_desc),
                        actionLabel = if (uiState.searchQuery.isNotEmpty()) {
                            stringResource(R.string.clear_filters)
                        } else {
                            null
                        },
                        onActionClick = { onSearchQueryChange("") }
                    )
                }
            } else {
                val haptics = rememberCropScanHaptics()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .fadingEdge(top = 8.dp, bottom = 12.dp),
                    contentPadding = PaddingValues(CropScanSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
                ) {
                    itemsIndexed(
                        items = uiState.diseases,
                        key = { _, item -> item.id },
                        contentType = { _, _ -> "disease" }
                    ) { index, disease ->
                        DiseaseCard(
                            disease = disease,
                            expanded = disease.id in uiState.expandedIds,
                            onClick = {
                                haptics.tick()
                                onToggleExpanded(disease.id)
                            },
                            modifier = Modifier.expressiveEntrance(index)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiseaseCard(
    disease: DiseaseInfo,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors
    val interactionSource = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) tween(0) else tween(250),
        label = "chevron_rotation"
    )

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource = interactionSource)
            .animateContentSize(
                animationSpec = if (reduceMotion) tween(0) else tween(250)
            )
            .semantics {
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = plantIconRes(disease.name)),
                        contentDescription = disease.cropName,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.width(CropScanSpacing.lg))

                Text(
                    text = disease.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation }
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn() + expandVertically(),
                exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(CropScanSpacing.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(CropScanSpacing.md))

                    Text(
                        text = disease.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(CropScanSpacing.md))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(extended.severityLowContainer)
                            .padding(horizontal = CropScanSpacing.md, vertical = CropScanSpacing.sm)
                    ) {
                        Text(
                            text = "Treatment",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = extended.onSeverityLowContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = disease.treatment,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onSeverityLowContainer
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Encyclopedia Light", showBackground = true)
@Preview(name = "Encyclopedia Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EncyclopediaScreenPreview() {
    CropScanTheme {
        EncyclopediaScreen(
            uiState = EncyclopediaUiState(
                plantFilter = "Banana",
                diseases = listOf(
                    DiseaseInfo(
                        id = "1",
                        cropName = "Banana",
                        name = "Banana Sigatoka",
                        description = "Fungal leaf spot disease causing dark streaks that turn necrotic.",
                        treatment = "Prune heavily infected leaves and improve orchard airflow."
                    )
                ),
                expandedIds = setOf("1")
            ),
            onNavigateBack = {},
            onSearchQueryChange = {},
            onToggleExpanded = {}
        )
    }
}
