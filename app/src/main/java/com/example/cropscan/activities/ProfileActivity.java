package com.example.cropscan.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.firebase.AuthManager;
import com.example.cropscan.firebase.FirebaseHelper;
import com.example.cropscan.models.UserProfile;
import com.example.cropscan.repository.ScanRepository;
import com.example.cropscan.utils.BottomNavHelper;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import de.hdodenhof.circleimageview.CircleImageView;

public class ProfileActivity extends AppCompatActivity {

    private AuthManager authManager;
    private CircleImageView ivAvatar;
    private TextView tvName;
    private TextView tvEmail;
    private TextView tvTotalScans;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        ivAvatar = findViewById(R.id.ivAvatar);
        tvName = findViewById(R.id.tvName);
        tvEmail = findViewById(R.id.tvEmail);
        tvTotalScans = findViewById(R.id.tvTotalScans);
        MaterialButton btnEditProfile = findViewById(R.id.btnEditProfile);
        MaterialButton btnChangePassword = findViewById(R.id.btnChangePassword);
        MaterialButton btnLogout = findViewById(R.id.btnLogout);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        authManager = new AuthManager(this);

        loadProfile();

        new ScanRepository(this).getStats(stats -> runOnUiThread(() ->
                tvTotalScans.setText(getString(R.string.total_scans) + ": " + stats[0])));

        btnEditProfile.setOnClickListener(v -> startActivity(new Intent(this, EditProfileActivity.class)));
        btnChangePassword.setOnClickListener(v -> {
            com.google.android.material.textfield.TextInputEditText input = new com.google.android.material.textfield.TextInputEditText(this);
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setHint("New Password");

            int padding = (int) (16 * getResources().getDisplayMetrics().density);
            android.widget.FrameLayout container = new android.widget.FrameLayout(this);
            container.setPadding(padding, padding, padding, padding);
            container.addView(input);

            new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                    .setTitle("Change Password")
                    .setView(container)
                    .setPositiveButton("Update", (dialog, which) -> {
                        String newPass = input.getText() != null ? input.getText().toString() : "";
                        if (newPass.length() < 6) {
                            Snackbar.make(findViewById(android.R.id.content), "Password too short", Snackbar.LENGTH_SHORT).show();
                            return;
                        }
                        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                        if (user != null) {
                            user.updatePassword(newPass)
                                    .addOnSuccessListener(unused -> Snackbar.make(findViewById(android.R.id.content), "Password updated successfully!", Snackbar.LENGTH_LONG).show())
                                    .addOnFailureListener(e -> {
                                        // If it requires recent login, fallback to email reset
                                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(ProfileActivity.this)
                                                .setTitle("Security Check")
                                                .setMessage("For security reasons, we need to send a password reset link to your email (" + user.getEmail() + ") to complete this action.")
                                                .setPositiveButton("Send Email", (d, w) -> {
                                                    FirebaseAuth.getInstance().sendPasswordResetEmail(user.getEmail())
                                                            .addOnSuccessListener(u -> Snackbar.make(findViewById(android.R.id.content), "Reset link sent to " + user.getEmail() + ". Check your inbox!", Snackbar.LENGTH_LONG).show())
                                                            .addOnFailureListener(e2 -> Snackbar.make(findViewById(android.R.id.content), "Failed to send email: " + e2.getMessage(), Snackbar.LENGTH_LONG).show());
                                                })
                                                .setNegativeButton("Cancel", null)
                                                .show();
                                    });
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        btnLogout.setOnClickListener(v -> {
            authManager.logout(this);
            Snackbar.make(findViewById(android.R.id.content), R.string.logout, Snackbar.LENGTH_SHORT).show();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
        });

        BottomNavHelper.setup(this, bottomNav, R.id.nav_profile);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadProfile();
    }

    private void loadProfile() {

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        tvName.setText(user.getDisplayName() == null ? getString(R.string.default_farmer_name) : user.getDisplayName());
        tvEmail.setText(user.getEmail());
        if (user.getPhotoUrl() != null) {
            Glide.with(this).load(user.getPhotoUrl()).into(ivAvatar);
        }

        FirebaseHelper.getUserProfile(user.getUid(), profile -> runOnUiThread(() -> {
            if (profile != null) {
                if (profile.name != null && !profile.name.isEmpty()) tvName.setText(profile.name);
                if (profile.email != null && !profile.email.isEmpty()) tvEmail.setText(profile.email);
                if (profile.profilePicUrl != null && !profile.profilePicUrl.isEmpty()) {
                    Glide.with(this).load(Uri.parse(profile.profilePicUrl)).into(ivAvatar);
                }
            }
        }));
    }
}
