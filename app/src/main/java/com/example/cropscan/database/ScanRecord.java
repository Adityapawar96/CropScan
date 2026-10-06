package com.example.cropscan.database;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "scan_records")
public class ScanRecord {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    public String imagePath;
    @NonNull
    public String diseaseName;
    public float confidence;
    @NonNull
    public String date;
    @NonNull
    public String cropType;
    public boolean isSynced;

    public ScanRecord(@NonNull String imagePath, @NonNull String diseaseName, float confidence,
                      @NonNull String date, @NonNull String cropType, boolean isSynced) {
        this.imagePath = imagePath;
        this.diseaseName = diseaseName;
        this.confidence = confidence;
        this.date = date;
        this.cropType = cropType;
        this.isSynced = isSynced;
    }
}
