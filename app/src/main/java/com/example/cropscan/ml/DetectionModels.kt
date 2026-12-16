package com.example.cropscan.ml

import android.net.Uri

data class DetectionCandidate(
    val label: String,
    val confidencePercent: Float
)

data class DetectionResult(
    val diseaseName: String,
    val confidencePercent: Float,
    val severity: String,
    val description: String,
    val treatment: String,
    val cropType: String,
    val topPredictions: List<DetectionCandidate>,
    val lowConfidence: Boolean
)

fun interface DiseaseDetector {
    suspend fun detect(imageUri: Uri): DetectionResult
}
