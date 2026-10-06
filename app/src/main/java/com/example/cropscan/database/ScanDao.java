package com.example.cropscan.database;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface ScanDao {
    @Insert
    long insert(ScanRecord record);

    @Query("SELECT * FROM scan_records ORDER BY id DESC")
    List<ScanRecord> getAll();

    @Query("SELECT * FROM scan_records ORDER BY id DESC LIMIT :limit")
    List<ScanRecord> getRecentScans(int limit);

    @Query("DELETE FROM scan_records WHERE id = :id")
    void deleteById(long id);

    @Delete
    void delete(ScanRecord record);

    @Query("SELECT COUNT(*) FROM scan_records")
    int getTotalScansCount();

    @Query("SELECT COUNT(*) FROM scan_records WHERE LOWER(diseaseName) NOT LIKE '%healthy%'")
    int getDiseasesFoundCount();

    @Query("SELECT COUNT(*) FROM scan_records WHERE LOWER(diseaseName) LIKE '%healthy%'")
    int getHealthyCount();

    @Query("SELECT * FROM scan_records WHERE isSynced = 0")
    List<ScanRecord> getUnsyncedScans();

    @Query("UPDATE scan_records SET isSynced = 1 WHERE id = :id")
    void markSynced(long id);

    @Query("DELETE FROM scan_records")
    void deleteAll();
}
