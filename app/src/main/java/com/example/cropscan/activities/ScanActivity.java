package com.example.cropscan.activities;

import android.Manifest;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.utils.BottomNavHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.common.util.concurrent.ListenableFuture;

public class ScanActivity extends AppCompatActivity {

    private PreviewView previewView;
    private ImageView ivPreview;
    private ImageCapture imageCapture;
    private Uri imageUri;
    private boolean isCameraStarting = false;
    private ProcessCameraProvider cameraProvider;

    private final ActivityResultLauncher<String> pickGalleryLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    imageUri = uri;
                    ivPreview.setVisibility(View.VISIBLE);
                    Glide.with(this).load(uri).into(ivPreview);
                    openResultScreen();
                }
            });

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean cameraGranted = result.getOrDefault(Manifest.permission.CAMERA, false);
                if (Boolean.TRUE.equals(cameraGranted)) {
                    startCamera();
                } else {
                    showSnack(getString(R.string.camera_permission_required));
                }
            });

    private final ActivityResultLauncher<String> storagePermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    pickGalleryLauncher.launch("image/*");
                } else {
                    showSnack(getString(R.string.storage_permission_required));
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        previewView = findViewById(R.id.previewView);
        // Use COMPATIBLE mode (TextureView) for better stability on Xiaomi/Samsung
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);

        ivPreview = findViewById(R.id.ivPreview);
        ImageButton btnCapture = findViewById(R.id.btnCapture);
        ImageButton btnGallery = findViewById(R.id.btnGallery);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        checkCameraPermissionAndStart();

        btnCapture.setOnClickListener(v -> captureImage());
        ivPreview.setOnClickListener(v -> openResultScreen());
        btnGallery.setOnClickListener(v -> openGalleryWithPermission());

        BottomNavHelper.setup(this, bottomNav, R.id.nav_scan);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ivPreview != null) {
            ivPreview.setVisibility(View.GONE);
        }
    }

    private void checkCameraPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            permissionLauncher.launch(new String[]{Manifest.permission.CAMERA});
        }
    }

    private void startCamera() {
        if (isCameraStarting || isFinishing() || isDestroyed()) return;
        isCameraStarting = true;

        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                if (isFinishing() || isDestroyed()) return;

                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (Exception e) {
                showSnack(getString(R.string.operation_failed));
            } finally {
                isCameraStarting = false;
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases() {
        if (cameraProvider == null || isFinishing() || isDestroyed()) return;

        try {
            cameraProvider.unbindAll();

            Preview preview = new Preview.Builder().build();
            preview.setSurfaceProvider(previewView.getSurfaceProvider());

            imageCapture = new ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build();

            CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
            cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
        } catch (Exception e) {
            showSnack(getString(R.string.operation_failed));
        }
    }

    private void captureImage() {
        if (imageCapture == null) {
            showSnack(getString(R.string.camera_not_ready));
            if (!isCameraStarting) startCamera();
            return;
        }

        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, "crop_scan_" + System.currentTimeMillis() + ".jpg");
        values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CropScan");
        }

        ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(
                getContentResolver(), MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values).build();

        imageCapture.takePicture(options, ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        if (isFinishing() || isDestroyed()) return;

                        imageUri = outputFileResults.getSavedUri();
                        if (imageUri != null) {
                            ivPreview.setVisibility(View.VISIBLE);
                            Glide.with(ScanActivity.this)
                                    .load(imageUri)
                                    .skipMemoryCache(true)
                                    .into(ivPreview);

                            // Add a small delay before navigating to ensure file availability and camera stability
                            previewView.postDelayed(() -> openResultScreen(), 300);
                        } else {
                            showSnack(getString(R.string.capture_failed));
                        }
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        if (isFinishing() || isDestroyed()) return;
                        showSnack(getString(R.string.capture_failed));
                    }
                });
    }

    private void showSnack(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show();
    }

    private void openGalleryWithPermission() {
        String permission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            pickGalleryLauncher.launch("image/*");
        } else {
            storagePermissionLauncher.launch(permission);
        }
    }

    private void openResultScreen() {
        if (imageUri == null || isFinishing() || isDestroyed()) return;

        Intent intent = new Intent(this, ResultActivity.class);
        intent.putExtra("image_uri", imageUri.toString());
        intent.setData(imageUri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }
}
