package com.example.cropscan.activities;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.database.AppDatabase;
import com.example.cropscan.database.UserProfileEntity;
import com.example.cropscan.firebase.FirebaseHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.util.concurrent.Executors;

import de.hdodenhof.circleimageview.CircleImageView;

public class EditProfileActivity extends AppCompatActivity {

    private Uri selectedImageUri;
    private CircleImageView ivAvatar;
    private TextInputEditText etName;
    private ProgressDialog progressDialog;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    Glide.with(this).load(uri).into(ivAvatar);
                }
            }
    );

    private final ActivityResultLauncher<String> storagePermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    imagePickerLauncher.launch("image/*");
                } else {
                    Snackbar.make(findViewById(android.R.id.content), R.string.storage_permission_required, Snackbar.LENGTH_LONG).show();
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        ivAvatar = findViewById(R.id.ivAvatar);
        etName = findViewById(R.id.etName);
        TextView tvPickImage = findViewById(R.id.tvPickImage);
        MaterialButton btnSave = findViewById(R.id.btnSave);

        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(getString(R.string.saving_profile));

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            String currentName = FirebaseAuth.getInstance().getCurrentUser().getDisplayName();
            etName.setText(currentName == null ? "" : currentName);
            if (FirebaseAuth.getInstance().getCurrentUser().getPhotoUrl() != null) {
                Glide.with(this).load(FirebaseAuth.getInstance().getCurrentUser().getPhotoUrl()).into(ivAvatar);
            }
        }

        tvPickImage.setOnClickListener(v -> openGalleryWithPermission());
        btnSave.setOnClickListener(v -> saveProfile());
    }

    private void saveProfile() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        String email = FirebaseAuth.getInstance().getCurrentUser().getEmail();
        String name = etName.getText() == null ? "" : etName.getText().toString().trim();

        if (name.isEmpty()) {
            Snackbar.make(findViewById(android.R.id.content), R.string.field_required, Snackbar.LENGTH_LONG).show();
            return;
        }

        progressDialog.show();

        UserProfileChangeRequest.Builder profileBuilder = new UserProfileChangeRequest.Builder()
                .setDisplayName(name);
        if (selectedImageUri != null) {
            profileBuilder.setPhotoUri(selectedImageUri);
        }
        FirebaseAuth.getInstance().getCurrentUser().updateProfile(profileBuilder.build());

        final boolean[] handled = {false};
        Runnable fallback = () -> {
            if (handled[0]) return;
            handled[0] = true;
            progressDialog.dismiss();
            Snackbar.make(findViewById(android.R.id.content), R.string.profile_updated, Snackbar.LENGTH_LONG).show();
            finish();
        };
        mainHandler.postDelayed(fallback, 7000);

        FirebaseHelper.updateUserProfile(uid, name, selectedImageUri, success -> {
            Executors.newSingleThreadExecutor().execute(() -> {
                AppDatabase.getInstance(this).userProfileDao().upsert(new UserProfileEntity(
                        uid,
                        name,
                        email,
                        selectedImageUri == null ? "" : selectedImageUri.toString()
                ));
                runOnUiThread(() -> {
                    if (handled[0]) return;
                    handled[0] = true;
                    mainHandler.removeCallbacks(fallback);
                    progressDialog.dismiss();
                    if (!success) {
                        Snackbar.make(findViewById(android.R.id.content), R.string.profile_sync_failed, Snackbar.LENGTH_LONG).show();
                    } else {
                        Snackbar.make(findViewById(android.R.id.content), R.string.profile_updated, Snackbar.LENGTH_LONG).show();
                    }
                    finish();
                });
            });
        });
    }

    private void openGalleryWithPermission() {
        String permission = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_IMAGES
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            imagePickerLauncher.launch("image/*");
        } else {
            storagePermissionLauncher.launch(permission);
        }
    }
}
