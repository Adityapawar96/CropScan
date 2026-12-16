package com.example.cropscan.data.remote

import android.net.Uri
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

data class CloudScanRecord(
    val cloudId: String,
    val diseaseName: String,
    val confidence: Float,
    val date: String,
    val cropType: String,
    val source: String,
    val geminiReportJson: String,
    val createdAt: Long,
    val localImagePath: String,
    val thumbnailBytes: ByteArray?
)

data class RemoteUserProfile(
    val profile: UserProfile,
    val photoBytes: ByteArray?
)

/**
 * Coroutine-based Firestore helper for user profiles and 2-way scan history sync.
 */
class FirebaseHelper(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun saveUserProfile(
        uid: String,
        profile: UserProfile,
        photoBytes: ByteArray? = null
    ): Boolean = runCatching {
        val data = buildMap<String, Any> {
            put("name", profile.name)
            put("email", profile.email)
            put("profilePicUrl", profile.profilePicUrl)
            put("totalScans", profile.totalScans)
            if (photoBytes != null && photoBytes.isNotEmpty()) {
                put("profilePhotoBlob", Blob.fromBytes(photoBytes))
            }
        }
        withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
            firestore.collection("users")
                .document(uid)
                .set(data, SetOptions.merge())
                .await()
        } != null
    }.getOrDefault(false)

    suspend fun getUserProfile(uid: String): RemoteUserProfile? = runCatching {
        val doc = withTimeoutOrNull(FIRESTORE_TIMEOUT_MS) {
            firestore.collection("users")
                .document(uid)
                .get()
                .await()
        } ?: return null
        if (!doc.exists()) return null

        val profile = UserProfile(
            name = doc.getString("name").orEmpty(),
            email = doc.getString("email").orEmpty(),
            profilePicUrl = doc.getString("profilePicUrl").orEmpty(),
            totalScans = (doc.getLong("totalScans") ?: 0L).toInt()
        )
        val photoBytes = doc.getBlob("profilePhotoBlob")?.toBytes()
        RemoteUserProfile(profile = profile, photoBytes = photoBytes)
    }.getOrNull()

    suspend fun pushScanToCloud(scan: ScanRecord, thumbnailBytes: ByteArray? = null): String? {
        val user = auth.currentUser ?: return null
        val docId = scan.cloudId.ifBlank { UUID.randomUUID().toString() }
        val scanMap = buildMap<String, Any> {
            put("cloudId", docId)
            put("diseaseName", scan.diseaseName)
            put("confidence", scan.confidence.toDouble())
            put("date", scan.date)
            put("cropType", scan.cropType)
            put("source", scan.source)
            if (scan.geminiReportJson.isNotBlank()) {
                put("geminiReportJson", scan.geminiReportJson)
            }
            put("createdAt", scan.createdAt)
            put("localImagePath", scan.imagePath)
            if (thumbnailBytes != null && thumbnailBytes.isNotEmpty()) {
                put("thumbnail", Blob.fromBytes(thumbnailBytes))
            }
        }
        val succeeded = runCatching {
            withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
                firestore.collection("users")
                    .document(user.uid)
                    .collection("scans")
                    .document(docId)
                    .set(scanMap)
                    .await()
            } != null
        }.getOrDefault(false)
        return if (succeeded) docId else null
    }

    suspend fun fetchScansFromCloud(uid: String): List<CloudScanRecord> = runCatching {
        val snapshot = withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
            firestore.collection("users")
                .document(uid)
                .collection("scans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()
        } ?: return emptyList()

        snapshot.documents.mapNotNull { doc ->
            val disease = doc.getString("diseaseName")
                ?: doc.getString("result")
                ?: return@mapNotNull null
            val confidence = (doc.getDouble("confidence") ?: 0.0).toFloat()
            val date = doc.getString("date").orEmpty()
            val cropType = doc.getString("cropType").orEmpty().ifBlank { "Unknown" }
            val source = doc.getString("source").orEmpty().ifBlank { ScanRecord.SOURCE_LOCAL }
            val geminiReportJson = doc.getString("geminiReportJson").orEmpty()
            val createdAt = doc.getLong("createdAt") ?: 0L
            val localPath = doc.getString("localImagePath")
                ?: doc.getString("imagePath")
                ?: ""
            val thumbnailBytes = doc.getBlob("thumbnail")?.toBytes()
            CloudScanRecord(
                cloudId = doc.id,
                diseaseName = disease,
                confidence = confidence,
                date = date,
                cropType = cropType,
                source = source,
                geminiReportJson = geminiReportJson,
                createdAt = createdAt,
                localImagePath = localPath,
                thumbnailBytes = thumbnailBytes
            )
        }
    }.getOrDefault(emptyList())

    suspend fun deleteScanFromCloud(uid: String, cloudId: String): Boolean {
        if (uid.isBlank() || cloudId.isBlank()) return false
        return runCatching {
            withTimeoutOrNull(FIRESTORE_TIMEOUT_MS) {
                firestore.collection("users")
                    .document(uid)
                    .collection("scans")
                    .document(cloudId)
                    .delete()
                    .await()
            } != null
        }.getOrDefault(false)
    }

    suspend fun clearUserScansFromCloud(uid: String): Boolean {
        if (uid.isBlank()) return false
        return runCatching {
            withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
                val scansCollection = firestore.collection("users")
                    .document(uid)
                    .collection("scans")
                val docs = scansCollection.get().await().documents
                docs.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit().await()
                }
                true
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun updateUserProfile(
        uid: String,
        name: String,
        profileUri: Uri?,
        photoBytes: ByteArray? = null
    ): Boolean {
        val updates = buildMap<String, Any> {
            put("name", name)
            if (profileUri != null) {
                put("profilePicUrl", profileUri.toString())
            }
            if (photoBytes != null && photoBytes.isNotEmpty()) {
                put("profilePhotoBlob", Blob.fromBytes(photoBytes))
            }
        }
        return runCatching {
            withTimeoutOrNull(FIRESTORE_SYNC_TIMEOUT_MS) {
                firestore.collection("users")
                    .document(uid)
                    .set(updates, SetOptions.merge())
                    .await()
            } != null
        }.getOrDefault(false)
    }

    companion object {
        private const val FIRESTORE_TIMEOUT_MS = 2_500L
        private const val FIRESTORE_SYNC_TIMEOUT_MS = 6_000L
    }
}
