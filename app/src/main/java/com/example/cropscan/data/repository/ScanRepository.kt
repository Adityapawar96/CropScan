package com.example.cropscan.data.repository

import android.content.Context
import android.net.Uri
import com.example.cropscan.data.local.ScanDao
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.model.ScanStats
import com.example.cropscan.data.remote.AuthManager
import com.example.cropscan.data.remote.FirebaseHelper
import com.example.cropscan.data.remote.GeminiDiseaseAnalyzer
import com.example.cropscan.util.ImageUtils
import com.example.cropscan.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Coordinates local Room scan persistence (scoped per signed-in user) and 2-way Firestore sync.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ScanRepository(
    private val context: Context,
    private val scanDao: ScanDao,
    private val firebaseHelper: FirebaseHelper,
    private val networkMonitor: NetworkMonitor,
    private val authManager: AuthManager
) {
    private val syncMutex = Mutex()

    private val activeUserIdFlow: Flow<String> = authManager.observeAuthState()
        .map { it?.uid.orEmpty() }
        .distinctUntilChanged()

    private val currentUserId: String
        get() = authManager.currentUser?.uid.orEmpty()

    fun observeAllScans(): Flow<List<ScanRecord>> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid.isBlank()) flowOf(emptyList()) else scanDao.observeAllForUser(uid)
    }

    fun observeRecentScans(limit: Int = 5): Flow<List<ScanRecord>> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid.isBlank()) flowOf(emptyList()) else scanDao.observeRecentScansForUser(uid, limit)
    }

    fun observeStats(): Flow<ScanStats> = activeUserIdFlow.flatMapLatest { uid ->
        if (uid.isBlank()) {
            flowOf(ScanStats())
        } else {
            scanDao.observeAllForUser(uid).map { records ->
                val healthy = records.count { it.isHealthyScan() }
                ScanStats(
                    totalScans = records.size,
                    diseasesFound = records.size - healthy,
                    healthyCount = healthy
                )
            }
        }
    }

    suspend fun getScanById(id: Long): ScanRecord? = scanDao.getById(id)

    suspend fun insertScan(record: ScanRecord): Long {
        val docId = record.cloudId.ifBlank { UUID.randomUUID().toString() }
        val durablePath = withContext(Dispatchers.IO) {
            persistDurableScanImageIfNeeded(docId, record.imagePath)
        }
        val scopedRecord = record.copy(
            userId = record.userId.ifBlank { currentUserId },
            cloudId = docId,
            imagePath = durablePath,
            createdAt = if (record.createdAt > 0L) record.createdAt else System.currentTimeMillis()
        )
        return scanDao.insert(scopedRecord)
    }

    suspend fun deleteById(id: Long) {
        val existing = scanDao.getById(id)
        scanDao.deleteById(id)
        if (existing != null) {
            withContext(Dispatchers.IO) {
                ImageUtils.deleteLocalThumbnailIfOwned(context, existing.imagePath)
                if (existing.cloudId.isNotBlank() && networkMonitor.isOnline) {
                    val uid = existing.userId.ifBlank { currentUserId }
                    if (uid.isNotBlank()) {
                        firebaseHelper.deleteScanFromCloud(uid, existing.cloudId)
                    }
                }
            }
        }
    }

    suspend fun deleteAll() {
        val uid = currentUserId
        if (uid.isBlank()) return
        withContext(Dispatchers.IO) {
            val localRecords = scanDao.getAllForUser(uid)
            localRecords.forEach { ImageUtils.deleteLocalThumbnailIfOwned(context, it.imagePath) }
            scanDao.deleteAllForUser(uid)
            if (networkMonitor.isOnline) {
                firebaseHelper.clearUserScansFromCloud(uid)
            }
        }
    }

    suspend fun syncUnsyncedScans() {
        val uid = currentUserId
        if (uid.isBlank() || !networkMonitor.isOnline) return
        syncMutex.withLock {
            withContext(Dispatchers.IO) {
                // 1. Push any local unsynced scans for this user to Firestore.
                val unsynced = scanDao.getUnsyncedScansForUser(uid)
                for (scan in unsynced) {
                    val docId = scan.cloudId.ifBlank { UUID.randomUUID().toString() }
                    val createdAt = if (scan.createdAt > 0L) scan.createdAt else System.currentTimeMillis()
                    val durablePath = persistDurableScanImageIfNeeded(docId, scan.imagePath)
                    if (durablePath != scan.imagePath && scan.id > 0L) {
                        scanDao.updateImagePath(scan.id, durablePath)
                    }
                    val scanToUpload = scan.copy(
                        cloudId = docId,
                        imagePath = durablePath,
                        createdAt = createdAt
                    )
                    val thumbBytes = ImageUtils.createCompressedThumbnailBytes(context, durablePath)
                    val uploadedId = firebaseHelper.pushScanToCloud(scanToUpload, thumbBytes)
                    if (uploadedId != null) {
                        scanDao.markSyncedWithCloudId(scan.id, uploadedId, createdAt)
                    }
                }

                // 2. Pull any remote scans missing locally (or restore unreadable local thumbnails from cloud).
                val remoteScans = firebaseHelper.fetchScansFromCloud(uid)
                if (remoteScans.isEmpty()) return@withContext
                val localByCloudId = scanDao.getAllForUser(uid)
                    .filter { it.cloudId.isNotBlank() }
                    .associateBy { it.cloudId }
                val existingCloudIds = localByCloudId.keys.toHashSet()

                for (remote in remoteScans) {
                    val existingLocal = localByCloudId[remote.cloudId]
                    if (existingLocal != null) {
                        if (!isUriReadable(existingLocal.imagePath) && remote.thumbnailBytes != null) {
                            val restoredPath = ImageUtils.saveRestoredThumbnail(
                                context,
                                remote.cloudId,
                                remote.thumbnailBytes
                            )
                            if (!restoredPath.isNullOrBlank()) {
                                scanDao.updateImagePath(existingLocal.id, restoredPath)
                            }
                        }
                        continue
                    }

                    val restoredImagePath = resolveRestoredImagePath(remote.cloudId, remote.localImagePath, remote.thumbnailBytes)
                    scanDao.insert(
                        ScanRecord(
                            userId = uid,
                            cloudId = remote.cloudId,
                            imagePath = restoredImagePath,
                            diseaseName = remote.diseaseName,
                            confidence = remote.confidence,
                            date = remote.date,
                            cropType = remote.cropType,
                            source = remote.source,
                            geminiReportJson = remote.geminiReportJson,
                            createdAt = remote.createdAt,
                            isSynced = true
                        )
                    )
                    existingCloudIds.add(remote.cloudId)
                }
            }
        }
    }

    private fun persistDurableScanImageIfNeeded(cloudId: String, rawPath: String): String {
        if (rawPath.isBlank()) return rawPath
        if (rawPath.contains("/scan_thumbs/") && isUriReadable(rawPath)) {
            return rawPath
        }
        val bytes = ImageUtils.createCompressedThumbnailBytes(
            context = context,
            imageUriString = rawPath,
            maxSizePx = 720,
            maxBytes = 150_000
        ) ?: return rawPath
        return ImageUtils.saveRestoredThumbnail(context, cloudId, bytes) ?: rawPath
    }

    private fun resolveRestoredImagePath(
        cloudId: String,
        localImagePath: String,
        thumbnailBytes: ByteArray?
    ): String {
        if (localImagePath.isNotBlank() && isUriReadable(localImagePath)) {
            return persistDurableScanImageIfNeeded(cloudId, localImagePath)
        }
        if (thumbnailBytes != null) {
            ImageUtils.saveRestoredThumbnail(context, cloudId, thumbnailBytes)?.let { return it }
        }
        return ""
    }

    private fun isUriReadable(path: String): Boolean {
        val uri = Uri.parse(path)
        return when (uri.scheme) {
            "file" -> uri.path?.let { File(it).exists() } == true
            "content" -> runCatching {
                context.contentResolver.openInputStream(uri)?.use { true } == true
            }.getOrDefault(false)
            else -> false
        }
    }
}

private fun ScanRecord.isHealthyScan(): Boolean {
    if (geminiReportJson.isNotBlank()) {
        val report = GeminiDiseaseAnalyzer.parseReportJsonOrNull(geminiReportJson)
        if (report != null) {
            return report.isHealthy()
        }
    }
    val lower = diseaseName.trim().lowercase(Locale.ROOT)
    return lower.contains("healthy") ||
        lower.contains("no disease") ||
        lower == "none" ||
        lower == "none detected"
}
