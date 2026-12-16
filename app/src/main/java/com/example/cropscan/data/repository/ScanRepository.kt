package com.example.cropscan.data.repository

import android.content.Context
import android.net.Uri
import com.example.cropscan.data.local.ScanDao
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.model.ScanStats
import com.example.cropscan.data.remote.AuthManager
import com.example.cropscan.data.remote.FirebaseHelper
import com.example.cropscan.util.ImageUtils
import com.example.cropscan.util.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
            combine(
                scanDao.observeTotalScansCountForUser(uid),
                scanDao.observeDiseasesFoundCountForUser(uid),
                scanDao.observeHealthyCountForUser(uid)
            ) { total, diseases, healthy ->
                ScanStats(
                    totalScans = total,
                    diseasesFound = diseases,
                    healthyCount = healthy
                )
            }
        }
    }

    suspend fun getScanById(id: Long): ScanRecord? = scanDao.getById(id)

    suspend fun insertScan(record: ScanRecord): Long {
        val scopedRecord = record.copy(
            userId = record.userId.ifBlank { currentUserId },
            cloudId = record.cloudId.ifBlank { UUID.randomUUID().toString() },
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
                    val scanToUpload = scan.copy(cloudId = docId, createdAt = createdAt)
                    val thumbBytes = ImageUtils.createCompressedThumbnailBytes(context, scan.imagePath)
                    val uploadedId = firebaseHelper.pushScanToCloud(scanToUpload, thumbBytes)
                    if (uploadedId != null) {
                        scanDao.markSyncedWithCloudId(scan.id, uploadedId, createdAt)
                    }
                }

                // 2. Pull any remote scans missing locally (new device / reinstall / fresh login).
                val remoteScans = firebaseHelper.fetchScansFromCloud(uid)
                if (remoteScans.isEmpty()) return@withContext
                val existingCloudIds = scanDao.getCloudIdsForUser(uid).toHashSet()

                for (remote in remoteScans) {
                    if (remote.cloudId in existingCloudIds) continue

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

    private fun resolveRestoredImagePath(
        cloudId: String,
        localImagePath: String,
        thumbnailBytes: ByteArray?
    ): String {
        if (localImagePath.isNotBlank() && isUriReadable(localImagePath)) {
            return localImagePath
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
