package com.example.cropscan.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scan_records")
data class ScanRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val userId: String = "",
    val cloudId: String = "",
    val imagePath: String,
    val diseaseName: String,
    val confidence: Float,
    val date: String,
    val cropType: String,
    val source: String = SOURCE_LOCAL,
    val geminiReportJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
) {
    companion object {
        const val SOURCE_LOCAL = "LOCAL"
        const val SOURCE_GEMINI = "GEMINI"
    }
}
