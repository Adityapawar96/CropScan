package com.example.cropscan.ui.screens.home

import android.Manifest
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.cropscan.R
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.model.ForecastDay
import com.example.cropscan.data.model.PlantInfo
import com.example.cropscan.data.model.ScanStats
import com.example.cropscan.data.model.WeatherData
import com.example.cropscan.ui.components.GeminiChatbotLogo
import com.example.cropscan.ui.components.GeminiScanBadge
import com.example.cropscan.ui.components.HealthBreakdownChart
import com.example.cropscan.ui.components.MetrolistPullToRefreshIndicator
import com.example.cropscan.ui.components.OfflineBanner
import com.example.cropscan.ui.components.ProfileAvatar
import com.example.cropscan.ui.components.WeatherShimmerPlaceholder
import com.example.cropscan.ui.components.cropSharedElement
import com.example.cropscan.ui.components.expressiveEntrance
import com.example.cropscan.ui.components.fadingEdge
import com.example.cropscan.ui.components.localizedPlantName
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.components.weatherIconRes
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.ui.theme.ScallopedBadgeShape
import org.koin.androidx.compose.koinViewModel

@Composable
fun HomeRoute(
    onOpenScan: () -> Unit,
    onOpenEncyclopedia: (String) -> Unit,
    onOpenRecentScan: (ScanRecord) -> Unit,
    onOpenGeminiChat: () -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshUserGreeting()
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarse = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onLocationPermissionResult(fine || coarse)
    }

    LaunchedEffect(uiState.weather) {
        if (uiState.weather is WeatherUiState.PermissionRequired) {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    HomeScreen(
        uiState = uiState,
        onScanBannerClick = onOpenScan,
        onPlantClick = { plant -> onOpenEncyclopedia(plant.name) },
        onRecentScanClick = onOpenRecentScan,
        onRefresh = viewModel::refreshAll,
        onRefreshWeather = { viewModel.loadWeather(forceRefresh = true) },
        onRequestLocation = {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        },
        onOpenGeminiChat = onOpenGeminiChat,
        onOpenProfile = onOpenProfile,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onScanBannerClick: () -> Unit,
    onPlantClick: (PlantInfo) -> Unit,
    onRecentScanClick: (ScanRecord) -> Unit,
    onRefresh: () -> Unit,
    onRefreshWeather: () -> Unit,
    onRequestLocation: () -> Unit,
    onOpenGeminiChat: () -> Unit,
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = CropScanTheme.extendedColors
    val haptics = rememberCropScanHaptics()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val pullToRefreshState = rememberPullToRefreshState()
    val plantRows by remember(uiState.plants) {
        derivedStateOf { uiState.plants.chunked(2) }
    }
    val fabInteraction = remember { MutableInteractionSource() }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    haptics.tick()
                    onOpenGeminiChat()
                },
                interactionSource = fabInteraction,
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .size(66.dp)
                    .pressScale(interactionSource = fabInteraction)
            ) {
                GeminiChatbotLogo(
                    size = 38.dp,
                    primaryTint = MaterialTheme.colorScheme.onPrimary,
                    accentTint = MaterialTheme.colorScheme.onPrimary,
                    showBubble = false
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.hello_user, uiState.userName),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = CropScanSpacing.sm)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.tick()
                                onOpenProfile()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        ProfileAvatar(
                            imageModel = uiState.photoUrl,
                            contentDescription = uiState.userName,
                            size = 40.dp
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CropScanSpacing.lg,
                    end = CropScanSpacing.lg,
                    top = CropScanSpacing.xs,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
            ) {
                item(key = "offline_banner", contentType = "banner") {
                    OfflineBanner(isOffline = !uiState.isOnline)
                }

                item(key = "scan_banner", contentType = "scan_banner") {
                    val bannerInteraction = remember { MutableInteractionSource() }
                    Card(
                        onClick = {
                            haptics.tick()
                            onScanBannerClick()
                        },
                        interactionSource = bannerInteraction,
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(interactionSource = bannerInteraction)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CropScanSpacing.lg, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(CropScanSpacing.md))
                            Text(
                                text = stringResource(R.string.featured_banner),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null
                            )
                        }
                    }
                }

                item(key = "weather_card", contentType = "weather") {
                    WeatherInsightsCard(
                        weatherState = uiState.weather,
                        onRefresh = {
                            haptics.tick()
                            onRefreshWeather()
                        },
                        onRequestLocation = onRequestLocation
                    )
                }

                item(key = "stats_row", contentType = "stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                    ) {
                        StatTile(
                            label = stringResource(R.string.total_scans),
                            value = uiState.stats.totalScans.toString(),
                            valueColor = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = stringResource(R.string.diseases_found),
                            value = uiState.stats.diseasesFound.toString(),
                            valueColor = extended.severityHigh,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = stringResource(R.string.crops_healthy),
                            value = uiState.stats.healthyCount.toString(),
                            valueColor = extended.severityLow,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "health_chart", contentType = "chart") {
                    HealthBreakdownChart(stats = uiState.stats)
                }

                if (uiState.recentScans.isNotEmpty()) {
                    item(key = "recent_header", contentType = "header") {
                        Text(
                            text = stringResource(R.string.recent_scans),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = CropScanSpacing.sm)
                                .semantics { heading() }
                        )
                    }

                    item(key = "recent_row", contentType = "recent_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.md),
                            modifier = Modifier.fadingEdge(end = 24.dp)
                        ) {
                            items(
                                items = uiState.recentScans,
                                key = { it.id },
                                contentType = { "recent_scan" }
                            ) { scan ->
                                RecentScanCard(
                                    scan = scan,
                                    onClick = { onRecentScanClick(scan) }
                                )
                            }
                        }
                    }
                }

                item(key = "plant_library_header", contentType = "header") {
                    Text(
                        text = stringResource(R.string.plant_library),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = CropScanSpacing.sm)
                            .semantics { heading() }
                    )
                }

                itemsIndexed(
                    items = plantRows,
                    key = { _, row -> row.joinToString("_") { it.name } },
                    contentType = { _, _ -> "plant_row" }
                ) { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .expressiveEntrance(rowIndex),
                        horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
                    ) {
                        row.forEach { plant ->
                            PlantGridTile(
                                plant = plant,
                                onClick = {
                                    haptics.tick()
                                    onPlantClick(plant)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherInsightsCard(
    weatherState: WeatherUiState,
    onRefresh: () -> Unit,
    onRequestLocation: () -> Unit
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.weather_insight),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh weather",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.xs))

            AnimatedContent(
                targetState = weatherState,
                transitionSpec = {
                    val dur = if (reduceMotion) 0 else 280
                    fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                },
                label = "weather_content"
            ) { state ->
                when (state) {
                    WeatherUiState.Loading -> WeatherShimmerPlaceholder()

                    WeatherUiState.PermissionRequired -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.allow_location_weather),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRequestLocation) {
                                Text(stringResource(R.string.enable))
                            }
                        }
                    }

                    is WeatherUiState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    is WeatherUiState.Success -> {
                        val wetAhead = remember(state.data.forecast) {
                            state.data.forecast.take(3).any { day ->
                                day.weatherCode in 51..67 ||
                                    day.weatherCode in 80..82 ||
                                    day.weatherCode in 95..99
                            }
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = state.data.currentTemp,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(CropScanSpacing.md))
                                Text(
                                    text = state.data.areaName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
                            Surface(
                                shape = CircleShape,
                                color = if (wetAhead) extended.severityMediumContainer else extended.severityLowContainer
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = CropScanSpacing.md, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (wetAhead) Icons.Rounded.WaterDrop else Icons.Rounded.Spa,
                                        contentDescription = null,
                                        tint = if (wetAhead) extended.onSeverityMediumContainer else extended.onSeverityLowContainer,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (wetAhead) {
                                            stringResource(R.string.weather_risk_high)
                                        } else {
                                            stringResource(R.string.weather_risk_low)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (wetAhead) extended.onSeverityMediumContainer else extended.onSeverityLowContainer
                                    )
                                }
                            }
                            if (state.data.forecast.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(CropScanSpacing.md))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.lg),
                                    modifier = Modifier.fadingEdge(end = 20.dp)
                                ) {
                                    items(state.data.forecast, key = { it.date }) { day ->
                                        ForecastItem(day = day)
                                    }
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
private fun ForecastItem(day: ForecastDay) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics(mergeDescendants = true) {}
    ) {
        Text(
            text = day.date,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Image(
            painter = painterResource(id = weatherIconRes(day.weatherCode)),
            contentDescription = null,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${day.maxTemp} / ${day.minTemp}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valueColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = modifier
            .height(92.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(CropScanSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valueColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RecentScanCard(
    scan: ScanRecord,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interactionSource = remember { MutableInteractionSource() }
    val imageRequest = remember(scan.imagePath) {
        ImageRequest.Builder(context)
            .data(scan.imagePath)
            .size(320)
            .crossfade(false)
            .build()
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .width(196.dp)
            .pressScale(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Column(modifier = Modifier.padding(CropScanSpacing.sm)) {
            AsyncImage(
                model = imageRequest,
                contentDescription = scan.diseaseName,
                placeholder = painterResource(R.drawable.ic_leaf_magnifier),
                error = painterResource(R.drawable.ic_leaf_magnifier),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .cropSharedElement("scan_image_${scan.id}")
                    .clip(MaterialTheme.shapes.small)
            )
            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
            Text(
                text = scan.diseaseName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = scan.date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (scan.source == ScanRecord.SOURCE_GEMINI) {
                    Spacer(modifier = Modifier.width(4.dp))
                    GeminiScanBadge()
                }
            }
        }
    }
}

@Composable
private fun PlantGridTile(
    plant: PlantInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }

    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .height(136.dp)
            .pressScale(interactionSource = interactionSource)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(CropScanSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = remember { ScallopedBadgeShape(lobes = 8, depthFraction = 0.09f) },
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.size(66.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(id = plant.iconRes),
                        contentDescription = plant.name,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(CropScanSpacing.sm))
            Text(
                text = localizedPlantName(plant.name),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Preview(name = "Home Light", showBackground = true)
@Preview(name = "Home Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenPreview() {
    CropScanTheme {
        HomeScreen(
            uiState = HomeUiState(
                userName = "Aditya",
                isOnline = true,
                stats = ScanStats(totalScans = 14, diseasesFound = 5, healthyCount = 9),
                plants = listOf(
                    PlantInfo("Banana", R.drawable.ic_plant_banana),
                    PlantInfo("Brinjal", R.drawable.ic_plant_brinjal),
                    PlantInfo("Cotton", R.drawable.ic_plant_cotton),
                    PlantInfo("Maize", R.drawable.ic_plant_maize)
                ),
                weather = WeatherUiState.Success(
                    WeatherData(
                        areaName = "Pune",
                        currentTemp = "28.4°C",
                        forecast = listOf(
                            ForecastDay("12-16", "30°", "18°", 0),
                            ForecastDay("12-17", "29°", "17°", 2),
                            ForecastDay("12-18", "26°", "16°", 61)
                        )
                    )
                )
            ),
            onScanBannerClick = {},
            onPlantClick = {},
            onRecentScanClick = {},
            onRefresh = {},
            onRefreshWeather = {},
            onRequestLocation = {},
            onOpenGeminiChat = {}
        )
    }
}
