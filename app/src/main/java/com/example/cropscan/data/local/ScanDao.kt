package com.example.cropscan.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: ScanRecord): Long

    @Query("SELECT * FROM scan_records WHERE userId = :userId ORDER BY createdAt DESC, id DESC")
    fun observeAllForUser(userId: String): Flow<List<ScanRecord>>

    @Query("SELECT * FROM scan_records WHERE userId = :userId ORDER BY createdAt DESC, id DESC LIMIT :limit")
    fun observeRecentScansForUser(userId: String, limit: Int): Flow<List<ScanRecord>>

    @Query("SELECT * FROM scan_records WHERE userId = :userId")
    suspend fun getAllForUser(userId: String): List<ScanRecord>

    @Query("SELECT cloudId FROM scan_records WHERE userId = :userId AND cloudId != ''")
    suspend fun getCloudIdsForUser(userId: String): List<String>

    @Query("SELECT * FROM scan_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScanRecord?

    @Query("DELETE FROM scan_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Delete
    suspend fun delete(record: ScanRecord)

    @Query("SELECT COUNT(*) FROM scan_records WHERE userId = :userId")
    fun observeTotalScansCountForUser(userId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM scan_records WHERE userId = :userId AND LOWER(diseaseName) NOT LIKE '%healthy%'")
    fun observeDiseasesFoundCountForUser(userId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM scan_records WHERE userId = :userId AND LOWER(diseaseName) LIKE '%healthy%'")
    fun observeHealthyCountForUser(userId: String): Flow<Int>

    @Query("SELECT * FROM scan_records WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedScansForUser(userId: String): List<ScanRecord>

    @Query("UPDATE scan_records SET isSynced = 1, cloudId = :cloudId, createdAt = :createdAt WHERE id = :id")
    suspend fun markSyncedWithCloudId(id: Long, cloudId: String, createdAt: Long)

    @Query("UPDATE scan_records SET imagePath = :imagePath WHERE id = :id")
    suspend fun updateImagePath(id: Long, imagePath: String)

    @Query("DELETE FROM scan_records WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
