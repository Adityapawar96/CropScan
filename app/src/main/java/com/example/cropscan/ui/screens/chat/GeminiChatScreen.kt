package com.example.cropscan.ui.screens.chat

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.cropscan.R
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.ui.components.GeminiChatbotLogo
import com.example.cropscan.ui.components.GeminiReportContent
import com.example.cropscan.ui.components.WigglyProgressIndicator
import com.example.cropscan.ui.components.rememberGalleryPicker
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.util.ImageUtils
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

private val ChatbotAccentStart = Color(0xFFF39C12)
private val ChatbotAccentEnd = Color(0xFFD95F18)

@Composable
fun GeminiChatRoute(
    onNavigateBack: () -> Unit,
    viewModel: GeminiChatViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refreshQuota()
    }

    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (uri != null) {
            if (success) {
                viewModel.onAttachImage(uri)
            } else {
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }
    }

    val launchCameraCapture = remember(context) {
        {
            val uri = ImageUtils.createImageUri(context)
            if (uri != null) {
                pendingCameraUri = uri
                takePictureLauncher.launch(uri)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(context.getString(R.string.capture_failed))
                }
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.camera_permission_required))
            }
        }
    }

    val onCameraClick: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val pickImage = rememberGalleryPicker(
        onImagePicked = viewModel::onAttachImage,
        onPermissionDenied = {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.storage_permission_required))
            }
        }
    )

    GeminiChatScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onNavigateBack = onNavigateBack,
        onInputChange = viewModel::onInputChange,
        onCameraClick = onCameraClick,
        onAttachImageClick = pickImage,
        onClearAttachment = viewModel::clearAttachment,
        onQuickPromptClick = viewModel::sendQuickPrompt,
        onSendClick = viewModel::sendMessage
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GeminiChatScreen(
    uiState: GeminiChatUiState,
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onCameraClick: () -> Unit,
    onAttachImageClick: () -> Unit,
    onClearAttachment: () -> Unit,
    onQuickPromptClick: (String) -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isSending) {
        val lastIdx = uiState.messages.size + (if (uiState.isSending) 1 else 0)
        if (lastIdx > 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        brush = Brush.linearGradient(
                                            colors = listOf(ChatbotAccentStart, ChatbotAccentEnd)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                GeminiChatbotLogo(
                                    size = 21.dp,
                                    primaryTint = Color.White,
                                    accentTint = Color(0xFFFFF3E0)
                                )
                            }
                            Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                            Column {
                                Text(
                                    text = stringResource(R.string.gemini_assistant_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Gemini 3.5 Flash-Lite",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        Box(
                            modifier = Modifier
                                .padding(end = CropScanSpacing.md)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (uiState.remainingDailyScans > 0) {
                                        ChatbotAccentEnd.copy(alpha = 0.12f)
                                    } else {
                                        MaterialTheme.colorScheme.errorContainer
                                    }
                                )
                                .padding(horizontal = CropScanSpacing.sm, vertical = 5.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.gemini_daily_limit_badge,
                                    uiState.remainingDailyScans,
                                    GeminiDiseaseAnalyzer.MAX_DAILY_SCANS
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.remainingDailyScans > 0) {
                                    ChatbotAccentEnd
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                        }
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
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(
                            horizontal = CropScanSpacing.md,
                            vertical = CropScanSpacing.sm
                        )
                ) {
                    if (!uiState.attachedImageUri.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = CropScanSpacing.sm)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                .padding(CropScanSpacing.xs)
                        ) {
                            AsyncImage(
                                model = uiState.attachedImageUri,
                                contentDescription = "Selected crop photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                            )
                            Spacer(modifier = Modifier.width(CropScanSpacing.sm))
                            Text(
                                text = stringResource(R.string.photo_attached),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onClearAttachment,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove photo",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val canSend = !uiState.isSending &&
                        (uiState.inputText.isNotBlank() || !uiState.attachedImageUri.isNullOrBlank())

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(28.dp)
                            )
                            .padding(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        IconButton(
                            onClick = onCameraClick,
                            enabled = !uiState.isSending && uiState.remainingDailyScans > 0,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Take crop photo",
                                tint = if (uiState.remainingDailyScans > 0) {
                                    ChatbotAccentEnd
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }

                        IconButton(
                            onClick = onAttachImageClick,
                            enabled = !uiState.isSending && uiState.remainingDailyScans > 0,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Attach crop photo",
                                tint = if (uiState.remainingDailyScans > 0) {
                                    ChatbotAccentEnd
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                }
                            )
                        }

                        TextField(
                            value = uiState.inputText,
                            onValueChange = onInputChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.gemini_chat_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 4,
                            enabled = !uiState.isSending,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { if (canSend) onSendClick() }),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(4.dp))

                        FilledIconButton(
                            onClick = onSendClick,
                            enabled = canSend,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = ChatbotAccentEnd,
                                contentColor = Color.White,
                                disabledContainerColor = MaterialTheme.colorScheme.outlineVariant,
                                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = CropScanSpacing.lg,
                vertical = CropScanSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(CropScanSpacing.md)
        ) {
            item(key = "welcome_header", contentType = "welcome") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(CropScanSpacing.lg)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ChatbotAccentEnd.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = ChatbotAccentEnd
                                )
                            }
                            Spacer(modifier = Modifier.width(CropScanSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.gemini_welcome_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = stringResource(R.string.gemini_welcome_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (uiState.messages.isEmpty()) {
                            Spacer(modifier = Modifier.height(CropScanSpacing.md))
                            val suggestions = listOf(
                                stringResource(R.string.chat_prompt_banana),
                                stringResource(R.string.chat_prompt_organic),
                                stringResource(R.string.chat_prompt_cotton)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(CropScanSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(CropScanSpacing.xs)
                            ) {
                                suggestions.forEach { prompt ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { onQuickPromptClick(prompt) }
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(
                                                horizontal = CropScanSpacing.md,
                                                vertical = 8.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(
                items = uiState.messages,
                key = { it.id },
                contentType = { if (it.isUser) "user_msg" else "bot_msg" }
            ) { msg ->
                ChatMessageBubble(message = msg)
            }

            if (uiState.isSending) {
                item(key = "typing_indicator", contentType = "typing") {
                    Card(
                        shape = RoundedCornerShape(4.dp, 18.dp, 18.dp, 18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        Column(
                            modifier = Modifier.padding(CropScanSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(CropScanSpacing.sm)
                        ) {
                            Text(
                                text = stringResource(R.string.analyzing_with_gemini),
                                style = MaterialTheme.typography.labelMedium,
                                color = ChatbotAccentEnd
                            )
                            WigglyProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(message: ChatMessage) {
    val context = LocalContext.current
    if (message.isUser) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            Card(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    topEnd = 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 4.dp
                ),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Column(modifier = Modifier.padding(CropScanSpacing.md)) {
                    if (!message.imageUri.isNullOrBlank()) {
                        val req = remember(message.imageUri) {
                            ImageRequest.Builder(context)
                                .data(message.imageUri)
                                .size(360)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = req,
                            contentDescription = "Uploaded crop photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Spacer(modifier = Modifier.height(CropScanSpacing.xs))
                    }
                    val displayText = message.text.ifBlank {
                        if (!message.imageUri.isNullOrBlank()) {
                            stringResource(R.string.photo_attached)
                        } else {
                            ""
                        }
                    }
                    if (displayText.isNotBlank()) {
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }
    } else {
        Card(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (message.isError) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            border = if (message.isError) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(CropScanSpacing.md)) {
                if (!message.isError) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        GeminiChatbotLogo(
                            size = 16.dp,
                            primaryTint = ChatbotAccentEnd,
                            accentTint = ChatbotAccentStart
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.gemini_assistant_title),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ChatbotAccentEnd
                        )
                    }
                }
                val report = message.report
                if (report != null) {
                    GeminiReportContent(report = report)
                } else {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 21.sp,
                        color = if (message.isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}

@Preview(name = "Gemini Chat Light", showBackground = true)
@Preview(name = "Gemini Chat Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun GeminiChatPreview() {
    CropScanTheme {
        GeminiChatScreen(
            uiState = GeminiChatUiState(
                messages = listOf(
                    ChatMessage(id = 1L, isUser = true, text = "Why do my banana leaves have yellow streaks?"),
                    ChatMessage(
                        id = 2L,
                        isUser = false,
                        text = "Yellow streaks turning brown often indicate Banana Sigatoka fungal leaf spot. Remove badly infected lower leaves and avoid water splash."
                    )
                ),
                remainingDailyScans = 4
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onNavigateBack = {},
            onInputChange = {},
            onCameraClick = {},
            onAttachImageClick = {},
            onClearAttachment = {},
            onQuickPromptClick = {},
            onSendClick = {}
        )
    }
}
