package com.example.cropscan.activities;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.cropscan.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        TextInputEditText etEmail = findViewById(R.id.etEmail);
        MaterialButton btnSend = findViewById(R.id.btnSend);
        TextView tvBack = findViewById(R.id.tvBackLogin);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            String currentEmail = FirebaseAuth.getInstance().getCurrentUser().getEmail();
            if (currentEmail != null) {
                etEmail.setText(currentEmail);
            }
        }

        btnSend.setOnClickListener(v -> {
            String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                showSnack(getString(R.string.invalid_email));
                return;
            }
            
            btnSend.setEnabled(false);
            btnSend.setText(R.string.please_wait);
            
            FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener(unused -> {
                        showSnack(getString(R.string.reset_link_sent));
                        btnSend.setText("Email Sent");
                    })
                    .addOnFailureListener(e -> {
                        btnSend.setEnabled(true);
                        btnSend.setText(R.string.send_reset_link);
                        showSnack(e.getMessage() == null ? getString(R.string.operation_failed) : e.getMessage());
                    });
        });

        tvBack.setOnClickListener(v -> finish());
    }

    private void showSnack(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG).show();
    }
}
