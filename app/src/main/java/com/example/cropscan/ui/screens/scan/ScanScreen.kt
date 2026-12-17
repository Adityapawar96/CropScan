package com.example.cropscan.ui.screens.scan

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.cropscan.R
import com.example.cropscan.ui.components.CropScanSnackbarHost
import com.example.cropscan.ui.components.ExpressiveShapeLoadingIndicator
import com.example.cropscan.ui.components.ScanViewfinderOverlay
import com.example.cropscan.ui.components.pressScale
import com.example.cropscan.ui.components.rememberCropScanHaptics
import com.example.cropscan.ui.components.rememberGalleryPicker
import com.example.cropscan.ui.theme.CropScanSpacing
import com.example.cropscan.ui.theme.CropScanTheme
import com.example.cropscan.util.ImageUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

@Composable
fun ScanRoute(
    onNavigateResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScanViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setCameraPermission(granted)
        if (!granted) {
            viewModel.onError(context.getString(R.string.camera_permission_required))
        }
    }

    val pickGallery = rememberGalleryPicker(
        onImagePicked = { uri -> viewModel.onImageSelected(uri) },
        onPermissionDenied = {
            viewModel.onError(context.getString(R.string.storage_permission_required))
        }
    )

    LaunchedEffect(Unit) {
        viewModel.clearPreview()
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setCameraPermission(granted)
        if (!granted) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ScanEvent.NavigateToResult -> {
                    delay(280L)
                    onNavigateResult(event.imageUri)
                }
                is ScanEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner, uiState.hasCameraPermission) {
        if (!uiState.hasCameraPermission) {
            return@DisposableEffect onDispose {}
        }

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        var disposed = false

        cameraProviderFuture.addListener(
            {
                if (disposed) return@addListener
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    provider = cameraProvider
                    cameraProvider.unbindAll()

                    val preview = CameraPreview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        capture
                    )
                    imageCapture = capture
                    viewModel.setCameraReady(true)
                }.onFailure {
                    viewModel.onError(context.getString(R.string.operation_failed))
                }
            },
            executor
        )

        onDispose {
            disposed = true
            provider?.unbindAll()
            imageCapture = null
            viewModel.setCameraReady(false)
        }
    }

    val capturePhoto: () -> Unit = {
        val capture = imageCapture
        if (capture == null) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.camera_not_ready))
            }
        } else if (!uiState.isCapturing) {
            viewModel.setCapturing(true)
            val outputOptions = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                ImageUtils.createScanImageContentValues()
            ).build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val savedUri = outputFileResults.savedUri
                        if (savedUri != null) {
                            viewModel.onImageSelected(savedUri)
                        } else {
                            viewModel.onError(context.getString(R.string.capture_failed))
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        viewModel.onError(context.getString(R.string.capture_failed))
                    }
                }
            )
        }
    }

    ScanScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        cameraContent = {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        },
        onCaptureClick = capturePhoto,
        onGalleryClick = pickGallery,
        onRequestPermissionClick = {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        modifier = modifier
    )
}

@Composable
fun ScanScreen(
    uiState: ScanUiState,
    snackbarHostState: SnackbarHostState,
    cameraContent: @Composable () -> Unit,
    onCaptureClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onRequestPermissionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = CropScanTheme.reduceMotion
    val haptics = rememberCropScanHaptics()
    val shutterInteraction = remember { MutableInteractionSource() }
    val captureLabel = stringResource(R.string.scan)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Black,
        snackbarHost = { CropScanSnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black)
        ) {
            if (uiState.hasCameraPermission) {
                cameraContent()
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(CropScanSpacing.xl),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.camera_permission_required),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(CropScanSpacing.md))
                    Button(onClick = onRequestPermissionClick) {
                        Text(stringResource(R.string.grant_camera_permission))
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.previewImageUri != null,
                enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(),
                exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut()
            ) {
                if (uiState.previewImageUri != null) {
                    AsyncImage(
                        model = uiState.previewImageUri,
                        contentDescription = "Captured crop leaf preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            ScanViewfinderOverlay(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 48.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = CropScanSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = stringResource(R.string.center_leaf_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = CropScanSpacing.lg, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(CropScanSpacing.lg))

                Box(modifier = Modifier.fillMaxWidth()) {
                    val galleryInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = onGalleryClick,
                        interactionSource = galleryInteraction,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 36.dp)
                            .size(56.dp)
                            .pressScale(interactionSource = galleryInteraction)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_gallery_32),
                                contentDescription = stringResource(R.string.pick_from_gallery),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(80.dp)
                            .pressScale(
                                enabled = !uiState.isCapturing,
                                interactionSource = shutterInteraction,
                                pressedScale = 0.90f
                            )
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                            .border(4.dp, Color.White, CircleShape)
                            .semantics { contentDescription = captureLabel }
                            .clickable(
                                interactionSource = shutterInteraction,
                                indication = null,
                                enabled = !uiState.isCapturing,
                                role = Role.Button,
                                onClick = {
                                    haptics.confirm()
                                    onCaptureClick()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (uiState.isCapturing) {
                            ExpressiveShapeLoadingIndicator(
                                color = Color.White,
                                modifier = Modifier.size(38.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Scan Light", showBackground = true)
@Preview(name = "Scan Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ScanScreenPreview() {
    CropScanTheme {
        ScanScreen(
            uiState = ScanUiState(hasCameraPermission = true, isCameraReady = true),
            snackbarHostState = remember { SnackbarHostState() },
            cameraContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF1A291E))
                )
            },
            onCaptureClick = {},
            onGalleryClick = {},
            onRequestPermissionClick = {}
        )
    }
}
