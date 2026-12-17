package com.example.cropscan.ui.screens.profile

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cropscan.R
import com.example.cropscan.ui.components.CropScanSnackbarHost
import com.example.cropscan.ui.components.LanguagePickerDialog
import com.example.cropscan.ui.components.ProfileAvatar
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.ui.theme.paletteSwatchColor
import com.example.cropscan.ui.theme.segmentedGroupShape
import com.example.cropscan.util.LocaleHelper
import com.example.cropscan.util.ThemeMode
import com.example.cropscan.util.ThemePalette
import com.example.cropscan.util.ThemeSettings
import com.example.cropscan.util.UiSettings
import org.koin.androidx.compose.koinViewModel

@Composable
fun ProfileRoute(
    onEditProfile: () -> Unit,
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeSettings by UiSettings.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ProfileEvent.NavigateToLogin -> onLoggedOut()
                is ProfileEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    ProfileScreen(
        uiState = uiState,
        themeSettings = themeSettings,
        snackbarHostState = snackbarHostState,
        onThemeModeChange = { UiSettings.setThemeMode(context, it) },
        onDynamicColorChange = { UiSettings.setDynamicColor(context, it) },
        onPaletteChange = { UiSettings.setPalette(context, it) },
        onEditProfileClick = onEditProfile,
        onChangePasswordClick = viewModel::requestPasswordReset,
        onConfirmResetPasswordEmail = viewModel::sendPasswordResetEmail,
        onDismissResetPasswordDialog = viewModel::dismissResetPasswordDialog,
        onLogoutClick = viewModel::logout,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: ProfileUiState,
    snackbarHostState: SnackbarHostState,
    onEditProfileClick: () -> Unit,
    onChangePasswordClick: () -> Unit,
    onConfirmResetPasswordEmail: () -> Unit,
    onDismissResetPasswordDialog: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
    themeSettings: ThemeSettings = ThemeSettings(),
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    onPaletteChange: (ThemePalette) -> Unit = {}
) {
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    var showAppearanceSheet by rememberSaveable { mutableStateOf(false) }
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val context = LocalContext.current
    val haptics = rememberCropScanHaptics()
    val currentLanguage = remember(context) { LocaleHelper.getSelectedLanguage(context) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { CropScanSnackbarHost(hostState = snackbarHostState) },
        topBar = {
            MediumTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.profile),
                        style = MaterialTheme.typography.headlineMedium
                    )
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
                .verticalScroll(rememberScrollState())
                .padding(start = CropScanSpacing.lg, end = CropScanSpacing.lg, top = CropScanSpacing.md, bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProfileAvatar(
                imageModel = uiState.photoUrl,
                contentDescription = uiState.name,
                size = 96.dp
            )

            Spacer(modifier = Modifier.height(CropScanSpacing.md))

            Text(
                text = uiState.name,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )

            if (uiState.email.isNotBlank()) {
                Text(
                    text = uiState.email,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.md))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${stringResource(R.string.total_scans)}: ${uiState.totalScans}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = CropScanSpacing.lg, vertical = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

            val editInteraction = remember { MutableInteractionSource() }
            OutlinedButton(
                onClick = {
                    haptics.tick()
                    onEditProfileClick()
                },
                interactionSource = editInteraction,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .pressScale(interactionSource = editInteraction)
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                Text(stringResource(R.string.edit_profile))
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

            // Metrolist Material3SettingsGroup segmented rows
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val appInteraction = remember { MutableInteractionSource() }
                val appPressed by appInteraction.collectIsPressedAsState()
                SegmentedSettingsRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.appearance),
                    value = themeModeLabel(themeSettings.themeMode),
                    shape = segmentedGroupShape(index = 0, count = 2, isPressed = appPressed),
                    interactionSource = appInteraction,
                    onClick = {
                        haptics.tick()
                        showAppearanceSheet = true
                    }
                )

                val langInteraction = remember { MutableInteractionSource() }
                val langPressed by langInteraction.collectIsPressedAsState()
                SegmentedSettingsRow(
                    icon = Icons.Rounded.Language,
                    title = stringResource(R.string.app_language),
                    value = currentLanguage.nativeName,
                    shape = segmentedGroupShape(index = 1, count = 2, isPressed = langPressed),
                    interactionSource = langInteraction,
                    onClick = {
                        haptics.tick()
                        showLanguageDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.md))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val pwInteraction = remember { MutableInteractionSource() }
                val pwPressed by pwInteraction.collectIsPressedAsState()
                SegmentedSettingsRow(
                    icon = Icons.Rounded.LockReset,
                    title = stringResource(R.string.change_password),
                    value = null,
                    enabled = !uiState.isSendingResetEmail,
                    shape = segmentedGroupShape(index = 0, count = 2, isPressed = pwPressed),
                    interactionSource = pwInteraction,
                    onClick = {
                        haptics.tick()
                        onChangePasswordClick()
                    }
                )

                val outInteraction = remember { MutableInteractionSource() }
                val outPressed by outInteraction.collectIsPressedAsState()
                SegmentedSettingsRow(
                    icon = Icons.AutoMirrored.Rounded.Logout,
                    title = stringResource(R.string.logout),
                    value = null,
                    tint = MaterialTheme.colorScheme.error,
                    shape = segmentedGroupShape(index = 1, count = 2, isPressed = outPressed),
                    interactionSource = outInteraction,
                    onClick = {
                        haptics.tick()
                        showLogoutDialog = true
                    }
                )
            }

            Spacer(modifier = Modifier.height(CropScanSpacing.lg))

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                    Text(
                        text = stringResource(R.string.about_app),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.about_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showAppearanceSheet) {
        AppearanceBottomSheet(
            settings = themeSettings,
            onThemeModeChange = {
                haptics.tick()
                onThemeModeChange(it)
            },
            onDynamicColorChange = {
                haptics.tick()
                onDynamicColorChange(it)
            },
            onPaletteChange = {
                haptics.tick()
                onPaletteChange(it)
            },
            onDismiss = { showAppearanceSheet = false }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = currentLanguage,
            onSelectLanguage = { selected ->
                showLanguageDialog = false
                if (selected != currentLanguage) {
                    LocaleHelper.setLanguage(context, selected)
                    (context as? Activity)?.recreate()
                }
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text(stringResource(R.string.logout_confirm_title)) },
            text = { Text(stringResource(R.string.logout_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        haptics.reject()
                        onLogoutClick()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.logout),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (uiState.showResetPasswordDialog) {
        AlertDialog(
            onDismissRequest = onDismissResetPasswordDialog,
            title = { Text(stringResource(R.string.change_password)) },
            text = {
                Text(
                    "We will send a password reset link to your email (${uiState.email})."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmResetPasswordEmail) {
                    Text(stringResource(R.string.send_reset_link))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissResetPasswordDialog) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SegmentedSettingsRow(
    icon: ImageVector,
    title: String,
    value: String?,
    shape: Shape,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = CropScanSpacing.lg, vertical = CropScanSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(CropScanSpacing.md))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (tint == MaterialTheme.colorScheme.error) tint else MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (value != null) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AppearanceBottomSheet(
    settings: ThemeSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onPaletteChange: (ThemePalette) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = CropScanSpacing.lg)
                .padding(bottom = CropScanSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(CropScanSpacing.lg)
        ) {
            Text(
                text = stringResource(R.string.appearance),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)) {
                Text(
                    text = stringResource(R.string.theme_mode),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(CropScanSpacing.xs)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(themeModeLabel(mode)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null
                        )
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onDynamicColorChange(!settings.dynamicColor) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dynamic_color),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dynamic_color_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(CropScanSpacing.md))
                    Switch(
                        checked = settings.dynamicColor,
                        onCheckedChange = onDynamicColorChange
                    )
                }
            }

            val paletteEnabled = !(settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (paletteEnabled) 1f else 0.45f),
                verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.color_palette),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
                ) {
                    ThemePalette.entries.forEach { palette ->
                        val selected = settings.palette == palette
                        val swatch = paletteSwatchColor(palette)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.small)
                                .clickable(enabled = paletteEnabled) { onPaletteChange(palette) }
                                .padding(vertical = CropScanSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 3.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = paletteLabel(palette),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
    ThemeMode.BLACK -> stringResource(R.string.theme_black)
}

@Composable
private fun paletteLabel(palette: ThemePalette): String = when (palette) {
    ThemePalette.BOTANICAL -> stringResource(R.string.palette_botanical)
    ThemePalette.CRIMSON -> stringResource(R.string.palette_crimson)
    ThemePalette.OCEAN -> stringResource(R.string.palette_ocean)
    ThemePalette.AMBER -> stringResource(R.string.palette_amber)
}

@Preview(name = "Profile Light", showBackground = true)
@Preview(name = "Profile Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileScreenPreview() {
    CropScanTheme {
        ProfileScreen(
            uiState = ProfileUiState(
                name = "Aditya",
                email = "aditya@cropscan.app",
                totalScans = 14,
                isLoading = false
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onEditProfileClick = {},
            onChangePasswordClick = {},
            onConfirmResetPasswordEmail = {},
            onDismissResetPasswordDialog = {},
            onLogoutClick = {}
        )
    }
}
