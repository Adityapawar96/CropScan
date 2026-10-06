package com.example.cropscan.activities;

import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.example.cropscan.R;
import com.example.cropscan.firebase.AuthManager;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.tasks.Task;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

public class LoginActivity extends AppCompatActivity {

    private TextInputEditText etEmail, etPassword;
    private View root;
    private AuthManager authManager;
    private ProgressDialog progressDialog;

    private final ActivityResultLauncher<Intent> googleLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getData() == null) {
                    progressDialog.dismiss();
                    showSnack(getString(R.string.operation_failed));
                    return;
                }
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                authManager.firebaseAuthWithGoogle(task, (success, message) -> {
                    progressDialog.dismiss();
                    if (success) {
                        startActivity(new Intent(this, HomeActivity.class));
                        finish();
                    } else {
                        showSnack(message != null ? message : getString(R.string.operation_failed));
                    }
                });
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        root = findViewById(android.R.id.content);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        MaterialButton btnLogin = findViewById(R.id.btnLogin);
        MaterialButton btnGoogle = findViewById(R.id.btnGoogle);
        TextView tvForgot = findViewById(R.id.tvForgot);
        TextView tvRegister = findViewById(R.id.tvRegister);

        authManager = new AuthManager(this);
        progressDialog = new ProgressDialog(this);
        progressDialog.setMessage(getString(R.string.please_wait));
        progressDialog.setCancelable(false);

        btnLogin.setOnClickListener(v -> login());
        btnGoogle.setOnClickListener(v -> {
            progressDialog.show();
            googleLauncher.launch(authManager.getGoogleSignInIntent());
        });
        tvForgot.setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));
        tvRegister.setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (authManager != null && authManager.getAuth().getCurrentUser() != null) {
            startActivity(new Intent(this, HomeActivity.class));
            finish();
        }
    }

    private void login() {
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        String password = etPassword.getText() == null ? "" : etPassword.getText().toString().trim();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showSnack(getString(R.string.invalid_email));
            return;
        }
        if (password.length() < 8) {
            showSnack(getString(R.string.password_short));
            return;
        }

        progressDialog.show();
        authManager.loginWithEmail(email, password, (success, message) -> {
            progressDialog.dismiss();
            if (success) {
                showSnack(getString(R.string.login_success));
                startActivity(new Intent(this, HomeActivity.class));
                finish();
            } else {
                showSnack(message != null ? message : getString(R.string.operation_failed));
            }
        });
    }

    private void showSnack(String message) {
        Snackbar.make(root, message, Snackbar.LENGTH_LONG).show();
    }
}
