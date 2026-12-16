package com.example.cropscan.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.example.cropscan.R
import com.example.cropscan.ui.navigation.BottomNavTab
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.util.AppLanguage

@Composable
fun OfflineBanner(
    isOffline: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors

    AnimatedVisibility(
        visible = isOffline,
        enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn() + expandVertically(),
        exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            color = extended.offlineBannerBg,
            shape = MaterialTheme.shapes.small
        ) {
            Row(
                modifier = Modifier.padding(horizontal = CropScanSpacing.md, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.WifiOff,
                    contentDescription = null,
                    tint = extended.offlineBannerText,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                Text(
                    text = stringResource(R.string.no_internet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = extended.offlineBannerText
                )
            }
        }
    }
}

@Composable
fun SeverityBadge(
    severity: String,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val extended = CropScanTheme.extendedColors
    val (targetBg, targetText) = when {
        severity.equals("High", ignoreCase = true) ->
            extended.severityHighContainer to extended.onSeverityHighContainer
        severity.equals("Medium", ignoreCase = true) ->
            extended.severityMediumContainer to extended.onSeverityMediumContainer
        else ->
            extended.severityLowContainer to extended.onSeverityLowContainer
    }

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reduceMotion) tween(0) else tween(300),
        label = "severity_bg"
    )
    val textColor by animateColorAsState(
        targetValue = targetText,
        animationSpec = if (reduceMotion) tween(0) else tween(300),
        label = "severity_text"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .padding(horizontal = CropScanSpacing.md, vertical = 6.dp)
    ) {
        Text(
            text = severity,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = textColor
        )
    }
}

@Composable
fun CropScanBottomBar(
    currentTab: BottomNavTab?,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion

    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp
    ) {
        BottomNavTab.entries.forEach { tab ->
            val selected = currentTab == tab
            val iconScale by animateFloatAsState(
                targetValue = if (selected && !reduceMotion) 1.15f else 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "nav_icon_scale"
            )
            val iconTint by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = if (reduceMotion) tween(0) else tween(220),
                label = "nav_icon_tint"
            )

            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = stringResource(tab.labelRes),
                        tint = iconTint,
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                    )
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@DrawableRes
fun weatherIconRes(weatherCode: Int): Int = when {
    weatherCode == 0 -> R.drawable.ic_weather_sunny
    weatherCode in 1..48 -> R.drawable.ic_weather_cloudy
    weatherCode in 51..67 || weatherCode in 80..82 -> R.drawable.ic_weather_rainy
    weatherCode in 71..77 || weatherCode in 85..86 -> R.drawable.ic_weather_snowy
    weatherCode in 95..99 -> R.drawable.ic_weather_stormy
    else -> R.drawable.ic_weather_sunny
}

@DrawableRes
fun plantIconRes(cropOrDiseaseName: String): Int {
    val lower = cropOrDiseaseName.lowercase()
    return when {
        lower.contains("brinjal") -> R.drawable.ic_plant_brinjal
        lower.contains("cotton") -> R.drawable.ic_plant_cotton
        lower.contains("maize") || lower.contains("corn") -> R.drawable.ic_plant_maize
        else -> R.drawable.ic_plant_banana
    }
}

@Composable
fun rememberGalleryPicker(
    onImagePicked: (Uri) -> Unit,
    onPermissionDenied: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val permission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) onImagePicked(uri)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            imagePickerLauncher.launch("image/*")
        } else {
            onPermissionDenied()
        }
    }

    return remember(context, permission) {
        {
            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                imagePickerLauncher.launch("image/*")
            } else {
                permissionLauncher.launch(permission)
            }
        }
    }
}

@Composable
fun ProfileAvatar(
    imageModel: Any?,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val hasValidModel = imageModel != null && !(imageModel is String && imageModel.isBlank())
    var imageLoaded by remember(imageModel) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!hasValidModel || !imageLoaded) {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.52f)
            )
        }
        if (hasValidModel) {
            AsyncImage(
                model = imageModel,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onSuccess = { imageLoaded = true },
                onError = { imageLoaded = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun localizedPlantName(plantKey: String): String = when (plantKey.lowercase()) {
    "banana" -> stringResource(R.string.plant_banana)
    "brinjal" -> stringResource(R.string.plant_brinjal)
    "cotton" -> stringResource(R.string.plant_cotton)
    "maize", "corn" -> stringResource(R.string.plant_maize)
    else -> plantKey
}

@Composable
fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.choose_language),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(AppLanguage.entries, key = { it.code }) { language ->
                    val selected = language == currentLanguage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.extraSmall)
                            .clickable { onSelectLanguage(language) }
                            .padding(horizontal = CropScanSpacing.sm, vertical = CropScanSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectLanguage(language) }
                        )
                        Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                        Column {
                            Text(
                                text = language.nativeName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (language.nativeName != language.englishName) {
                                Text(
                                    text = language.englishName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

val BottomNavTab.icon: ImageVector
    get() = when (this) {
        BottomNavTab.Home -> Icons.Rounded.Home
        BottomNavTab.Scan -> Icons.Rounded.CameraAlt
        BottomNavTab.History -> Icons.Rounded.History
        BottomNavTab.Profile -> Icons.Rounded.Person
    }
