package com.example.cropscan.firebase;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import com.example.cropscan.R;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.GoogleAuthProvider;

public class AuthManager {

    private final FirebaseAuth auth;
    private final GoogleSignInClient googleSignInClient;

    public interface AuthCallback {
        void onResult(boolean success, String message);
    }

    public AuthManager(Context context) {
        auth = FirebaseAuth.getInstance();
        int webClientResId = context.getResources().getIdentifier(
            "default_web_client_id", "string", context.getPackageName());
        String webClientId = webClientResId != 0
            ? context.getString(webClientResId)
            : context.getString(R.string.default_web_client_id_placeholder);
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(context, gso);
    }

    public FirebaseAuth getAuth() {
        return auth;
    }

    public Intent getGoogleSignInIntent() {
        return googleSignInClient.getSignInIntent();
    }

    public void loginWithEmail(String email, String password, AuthCallback callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> callback.onResult(true, null))
                .addOnFailureListener(e -> callback.onResult(false, mapAuthError(e)));
    }

    public void registerWithEmail(String email, String password, AuthCallback callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> callback.onResult(true, null))
                .addOnFailureListener(e -> callback.onResult(false, mapAuthError(e)));
    }

    public void firebaseAuthWithGoogle(Task<com.google.android.gms.auth.api.signin.GoogleSignInAccount> task,
                                       AuthCallback callback) {
        try {
            com.google.android.gms.auth.api.signin.GoogleSignInAccount account = task.getResult(ApiException.class);
            AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
            auth.signInWithCredential(credential)
                    .addOnSuccessListener(authResult -> callback.onResult(true, null))
                    .addOnFailureListener(e -> callback.onResult(false, mapAuthError(e)));
        } catch (ApiException e) {
            callback.onResult(false, mapAuthError(e));
        }
    }

    private String mapAuthError(Exception e) {
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "Password is too weak. Use at least 8 characters.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Invalid email or password.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "This email is already registered. Please login.";
        }
        if (e instanceof FirebaseAuthInvalidUserException) {
            return "No account found for this email.";
        }
        if (e instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) e).getErrorCode();
            if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)) {
                return "Email/Password sign-in is disabled in Firebase Console.";
            }
            if ("ERROR_NETWORK_REQUEST_FAILED".equals(code)) {
                return "Network error. Please check your internet connection.";
            }
        }
        return e.getMessage() == null ? "Operation failed. Try again." : e.getMessage();
    }

    public void logout(Activity activity) {
        auth.signOut();
        googleSignInClient.signOut();
    }
}
