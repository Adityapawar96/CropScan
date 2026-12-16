package com.example.cropscan.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.cropscan.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

sealed interface AuthOutcome {
    data object Success : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}

/**
 * Coroutine-based wrapper around FirebaseAuth and Google Sign-In.
 */
@Suppress("DEPRECATION")
class AuthManager(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val googleSignInClient: GoogleSignInClient
    val isGoogleSignInConfigured: Boolean

    init {
        val webClientResId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        val placeholder = context.getString(R.string.default_web_client_id_placeholder)
        val webClientId = if (webClientResId != 0) {
            context.getString(webClientResId)
        } else {
            placeholder
        }
        isGoogleSignInConfigured = webClientResId != 0 &&
            webClientId.isNotBlank() &&
            webClientId != placeholder
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .apply {
                if (isGoogleSignInConfigured) {
                    requestIdToken(webClientId)
                }
            }
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(context, gso)
    }

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun getGoogleSignInIntent(): Intent = googleSignInClient.signInIntent

    suspend fun loginWithEmail(email: String, password: String): AuthOutcome = try {
        auth.signInWithEmailAndPassword(email, password).await()
        AuthOutcome.Success
    } catch (e: Exception) {
        AuthOutcome.Error(mapAuthError(e))
    }

    suspend fun registerWithEmail(email: String, password: String): AuthOutcome = try {
        auth.createUserWithEmailAndPassword(email, password).await()
        AuthOutcome.Success
    } catch (e: Exception) {
        AuthOutcome.Error(mapAuthError(e))
    }

    suspend fun firebaseAuthWithGoogle(data: Intent?): AuthOutcome {
        if (data == null) return AuthOutcome.Error("Operation failed. Try again.")
        return try {
            if (!isGoogleSignInConfigured) {
                return AuthOutcome.Error(
                    "Google Sign-In is not configured in Firebase Console (add SHA-1 & update google-services.json)."
                )
            }
            val task: Task<GoogleSignInAccount> = GoogleSignIn.getSignedInAccountFromIntent(data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
                ?: return AuthOutcome.Error("Google Sign-In failed: Missing ID token.")
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential).await()
            AuthOutcome.Success
        } catch (e: ApiException) {
            AuthOutcome.Error(mapGoogleApiError(e))
        } catch (e: Exception) {
            AuthOutcome.Error(mapAuthError(e))
        }
    }

    suspend fun updateDisplayAndPhoto(name: String, photoUri: Uri?): AuthOutcome {
        val user = auth.currentUser ?: return AuthOutcome.Error("User not signed in.")
        return try {
            val request = UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .apply { if (photoUri != null) setPhotoUri(photoUri) }
                .build()
            user.updateProfile(request).await()
            AuthOutcome.Success
        } catch (e: Exception) {
            AuthOutcome.Error(mapAuthError(e))
        }
    }

    suspend fun sendPasswordResetEmail(email: String): AuthOutcome = try {
        auth.sendPasswordResetEmail(email).await()
        AuthOutcome.Success
    } catch (e: Exception) {
        AuthOutcome.Error(mapAuthError(e))
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("User not signed in."))
        return runCatching {
            user.updatePassword(newPassword).await()
        }
    }

    fun logout() {
        auth.signOut()
        googleSignInClient.signOut()
    }

    private fun mapGoogleApiError(e: ApiException): String {
        return when (e.statusCode) {
            CommonStatusCodes.DEVELOPER_ERROR ->
                "Google Sign-In configuration error (SHA-1 / google-services.json mismatch)."
            CommonStatusCodes.NETWORK_ERROR ->
                "Network error. Please check your internet connection."
            GoogleSignInStatusCodes.SIGN_IN_CANCELLED ->
                "Sign-in cancelled."
            else -> "Google Sign-In failed (code ${e.statusCode})."
        }
    }

    private fun mapAuthError(e: Exception): String {
        return when (e) {
            is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Use at least 8 characters."
            is FirebaseAuthInvalidCredentialsException ->
                "Invalid email or password."
            is FirebaseAuthUserCollisionException ->
                "This email is already registered. Please login."
            is FirebaseAuthInvalidUserException ->
                "No account found for this email."
            is FirebaseAuthException -> when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Email/Password sign-in is disabled in Firebase Console."
                "ERROR_NETWORK_REQUEST_FAILED" ->
                    "Network error. Please check your internet connection."
                else -> e.message ?: "Operation failed. Try again."
            }
            else -> e.message ?: "Operation failed. Try again."
        }
    }
}
