package com.example.cropscan.activities;

import android.Manifest;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Patterns;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.firebase.AuthManager;
import com.example.cropscan.firebase.FirebaseHelper;
import com.example.cropscan.models.UserProfile;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.UserProfileChangeRequest;

import de.hdodenhof.circleimageview.CircleImageView;

public class RegisterActivity extends AppCompatActivity {

    private TextInputEditText etName, etEmail, etPassword, etConfirmPassword;
    private CircleImageView ivProfile;
    private Uri selectedImageUri;
    private AuthManager authManager;
    private ProgressDialog progressDialog;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<String> imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    Glide.with(this).load(uri).into(ivProfile);
                }
            }
    );

    private final ActivityResultLauncher<String> storagePermissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    imagePickerLauncher.launch("image/*");
                } else {
                    showSnack(getString(R.string.storage_permission_required));
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        ivProfile = findViewById(R.id.ivProfile);
        TextView tvPickImage = findViewById(R.id.tvPickImage);
        TextView tvLogin = findViewById(R.id.tvLogin);
        MaterialButton btnRegister = findViewById(R.id.btnRegister);

        authManager = new AuthManager(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(getString(R.string.creating_account));
        progressDialog.setCancelable(false);

        tvPickImage.setOnClickListener(v -> openGalleryWithPermission());
        tvLogin.setOnClickListener(v -> finish());
        btnRegister.setOnClickListener(v -> register());
    }

    private void register() {
        String name = textOf(etName);
        String email = textOf(etEmail);
        String password = textOf(etPassword);
        String confirmPassword = textOf(etConfirmPassword);

        if (name.isEmpty()) {
            showSnack(getString(R.string.field_required));
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showSnack(getString(R.string.invalid_email));
            return;
        }
        if (password.length() < 8) {
            showSnack(getString(R.string.password_short));
            return;
        }
        if (!password.equals(confirmPassword)) {
            showSnack(getString(R.string.password_mismatch));
            return;
        }

        progressDialog.show();
        authManager.registerWithEmail(email, password, (success, message) -> {
            if (!success) {
                progressDialog.dismiss();
                showSnack(message != null ? message : getString(R.string.operation_failed));
                return;
            }
            if (FirebaseAuth.getInstance().getCurrentUser() == null) {
                progressDialog.dismiss();
                showSnack(getString(R.string.operation_failed));
                return;
            }

                UserProfileChangeRequest.Builder profileBuilder = new UserProfileChangeRequest.Builder()
                    .setDisplayName(name);
                if (selectedImageUri != null) {
                profileBuilder.setPhotoUri(selectedImageUri);
                }
                FirebaseAuth.getInstance().getCurrentUser().updateProfile(profileBuilder.build());

            String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            UserProfile profile = new UserProfile(name, email,
                    selectedImageUri == null ? "" : selectedImageUri.toString(), 0);

            final boolean[] handled = {false};
            Runnable fallback = () -> {
                if (handled[0]) return;
                handled[0] = true;
                progressDialog.dismiss();
                showSnack(getString(R.string.registration_success));
                startActivity(new Intent(this, HomeActivity.class));
                finishAffinity();
            };
            mainHandler.postDelayed(fallback, 7000);

            FirebaseHelper.saveUserProfile(uid, profile, isSaved -> runOnUiThread(() -> {
                if (handled[0]) return;
                handled[0] = true;
                mainHandler.removeCallbacks(fallback);
                progressDialog.dismiss();
                if (isSaved) {
                    showSnack(getString(R.string.registration_success));
                } else {
                    showSnack(getString(R.string.profile_sync_failed));
                }
                startActivity(new Intent(this, HomeActivity.class));
                finishAffinity();
            }));
        });
    }

    private String textOf(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }

    private void showSnack(String text) {
        Snackbar.make(findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show();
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
