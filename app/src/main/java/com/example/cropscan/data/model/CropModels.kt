package com.example.cropscan.data.model

import androidx.annotation.DrawableRes

data class PlantInfo(
    val name: String,
    @param:DrawableRes val iconRes: Int
)

data class DiseaseInfo(
    val id: String,
    val name: String,
    val cropName: String,
    val description: String,
    val treatment: String
)

data class ScanStats(
    val totalScans: Int = 0,
    val diseasesFound: Int = 0,
    val healthyCount: Int = 0
)
