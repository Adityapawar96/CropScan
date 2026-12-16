package com.example.cropscan.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.cropscan.data.local.UserProfileDao
import com.example.cropscan.data.local.UserProfileEntity
import com.example.cropscan.data.model.UserProfile
import com.example.cropscan.data.remote.AuthManager
import com.example.cropscan.data.remote.AuthOutcome
import com.example.cropscan.data.remote.FirebaseHelper
import com.example.cropscan.util.ImageUtils
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Coordinates Firebase Authentication, Firestore user profile sync (including compressed avatar),
 * and local profile cache.
 */
class AuthRepository(
    private val context: Context,
    private val authManager: AuthManager,
    private val firebaseHelper: FirebaseHelper,
    private val userProfileDao: UserProfileDao
) {
    val currentUser: FirebaseUser?
        get() = authManager.currentUser

    fun observeAuthState(): Flow<FirebaseUser?> = authManager.observeAuthState()

    fun getGoogleSignInIntent(): Intent = authManager.getGoogleSignInIntent()

    suspend fun loginWithEmail(email: String, password: String): AuthOutcome =
        authManager.loginWithEmail(email, password)

    suspend fun handleGoogleSignInResult(data: Intent?): AuthOutcome =
        authManager.firebaseAuthWithGoogle(data)

    suspend fun register(
        name: String,
        email: String,
        password: String,
        photoUri: Uri?
    ): RegistrationResult {
        when (val outcome = authManager.registerWithEmail(email, password)) {
            is AuthOutcome.Error -> return RegistrationResult.Error(outcome.message)
            is AuthOutcome.Success -> Unit
        }

        val user = authManager.currentUser
            ?: return RegistrationResult.Error("Operation failed. Try again.")

        val photoBytes = withContext(Dispatchers.IO) {
            photoUri?.let { ImageUtils.createCompressedThumbnailBytes(context, it.toString()) }
        }
        val persistedLocalUri = withContext(Dispatchers.IO) {
            photoBytes?.let { ImageUtils.saveProfileAvatarBytes(context, user.uid, it) }
        }
        val finalPhotoString = persistedLocalUri ?: photoUri?.toString().orEmpty()
        val authPhotoUri = persistedLocalUri?.let { Uri.parse(it) } ?: photoUri

        authManager.updateDisplayAndPhoto(name, authPhotoUri)

        val profile = UserProfile(
            name = name,
            email = email,
            profilePicUrl = finalPhotoString,
            totalScans = 0
        )

        userProfileDao.upsert(
            UserProfileEntity(
                uid = user.uid,
                name = name,
                email = email,
                profilePicUrl = finalPhotoString
            )
        )

        val synced = withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
            firebaseHelper.saveUserProfile(user.uid, profile, photoBytes)
        } ?: true

        return RegistrationResult.Success(profileSynced = synced)
    }

    suspend fun sendPasswordResetEmail(email: String): AuthOutcome =
        authManager.sendPasswordResetEmail(email)

    suspend fun loadUserProfile(): UserProfile? {
        val user = authManager.currentUser ?: return null
        val local = userProfileDao.getByUid(user.uid)
        val remoteResult = firebaseHelper.getUserProfile(user.uid)
        val remote = remoteResult?.profile

        val resolvedName = remote?.name?.takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: local?.name.orEmpty()
        val resolvedEmail = remote?.email?.takeIf { it.isNotBlank() }
            ?: user.email
            ?: local?.email.orEmpty()

        val restoredFromCloud = withContext(Dispatchers.IO) {
            val remoteBytes = remoteResult?.photoBytes
            val existingLocal = local?.profilePicUrl?.takeIf { isReadableLocalOrRemotePhoto(it) }
            if (existingLocal != null && (remote?.profilePicUrl.isNullOrBlank() || existingLocal == remote?.profilePicUrl)) {
                existingLocal
            } else if (remoteBytes != null && remoteBytes.isNotEmpty()) {
                ImageUtils.saveProfileAvatarBytes(context, user.uid, remoteBytes)
            } else {
                null
            }
        }

        val resolvedPhoto = restoredFromCloud
            ?: local?.profilePicUrl?.takeIf { isReadableLocalOrRemotePhoto(it) }
            ?: remote?.profilePicUrl?.takeIf { isReadableLocalOrRemotePhoto(it) }
            ?: user.photoUrl?.toString()?.takeIf { isReadableLocalOrRemotePhoto(it) }
            ?: ""

        val merged = UserProfile(
            name = resolvedName,
            email = resolvedEmail,
            profilePicUrl = resolvedPhoto,
            totalScans = remote?.totalScans ?: 0
        )

        userProfileDao.upsert(
            UserProfileEntity(
                uid = user.uid,
                name = resolvedName,
                email = resolvedEmail,
                profilePicUrl = resolvedPhoto
            )
        )

        return merged
    }

    suspend fun updateProfile(name: String, photoUri: Uri?): UpdateProfileResult {
        val user = authManager.currentUser
            ?: return UpdateProfileResult.Error("User not signed in.")

        val photoBytes = withContext(Dispatchers.IO) {
            photoUri?.let { ImageUtils.createCompressedThumbnailBytes(context, it.toString()) }
        }
        val persistedLocalUri = withContext(Dispatchers.IO) {
            photoBytes?.let { ImageUtils.saveProfileAvatarBytes(context, user.uid, it) }
        }

        val existingLocal = userProfileDao.getByUid(user.uid)
        val resolvedPhoto = persistedLocalUri
            ?: photoUri?.toString()
            ?: existingLocal?.profilePicUrl?.takeIf { isReadableLocalOrRemotePhoto(it) }
            ?: user.photoUrl?.toString()?.takeIf { isReadableLocalOrRemotePhoto(it) }
            ?: ""

        val authPhotoUri = (persistedLocalUri ?: photoUri?.toString())?.let { Uri.parse(it) }
        authManager.updateDisplayAndPhoto(name, authPhotoUri)

        userProfileDao.upsert(
            UserProfileEntity(
                uid = user.uid,
                name = name,
                email = user.email,
                profilePicUrl = resolvedPhoto
            )
        )

        val synced = withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
            firebaseHelper.updateUserProfile(
                uid = user.uid,
                name = name,
                profileUri = authPhotoUri,
                photoBytes = photoBytes
            )
        } ?: true

        return UpdateProfileResult.Success(profileSynced = synced)
    }

    private fun isReadableLocalOrRemotePhoto(path: String): Boolean {
        if (path.isBlank()) return false
        val uri = Uri.parse(path)
        return when (uri.scheme) {
            "https", "http" -> true
            "file" -> uri.path?.let { File(it).exists() } == true
            "content" -> runCatching {
                context.contentResolver.openInputStream(uri)?.use { true } == true
            }.getOrDefault(false)
            else -> false
        }
    }

    suspend fun updatePassword(newPassword: String): Result<Unit> =
        authManager.updatePassword(newPassword)

    fun logout() {
        authManager.logout()
    }

    sealed interface RegistrationResult {
        data class Success(val profileSynced: Boolean) : RegistrationResult
        data class Error(val message: String) : RegistrationResult
    }

    sealed interface UpdateProfileResult {
        data class Success(val profileSynced: Boolean) : UpdateProfileResult
        data class Error(val message: String) : UpdateProfileResult
    }

    companion object {
        private const val FIRESTORE_SYNC_TIMEOUT_MS = 7_000L
    }
}
