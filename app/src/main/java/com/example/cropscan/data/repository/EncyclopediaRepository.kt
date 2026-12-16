package com.example.cropscan.data.repository

import com.example.cropscan.R
import com.example.cropscan.data.model.DiseaseInfo
import com.example.cropscan.data.model.PlantInfo

/**
 * Provides supported crop entries and disease encyclopedia items.
 */
class EncyclopediaRepository {

    fun getPlants(): List<PlantInfo> = listOf(
        PlantInfo(name = "Banana", iconRes = R.drawable.ic_plant_banana),
        PlantInfo(name = "Brinjal", iconRes = R.drawable.ic_plant_brinjal),
        PlantInfo(name = "Cotton", iconRes = R.drawable.ic_plant_cotton),
        PlantInfo(name = "Maize", iconRes = R.drawable.ic_plant_maize)
    )

    fun getDiseases(plantFilter: String? = null): List<DiseaseInfo> {
        val all = ALL_DISEASES
        if (plantFilter.isNullOrBlank()) return all
        return all.filter {
            it.name.contains(plantFilter, ignoreCase = true) ||
                it.cropName.equals(plantFilter, ignoreCase = true)
        }
    }

    companion object {
        private val ALL_DISEASES = listOf(
            DiseaseInfo(
                id = "banana_healthy",
                name = "Banana Healthy",
                cropName = "Banana",
                description = "A healthy banana plant with large, vibrant green leaves.",
                treatment = "Maintain proper watering, adequate sunlight, and routine fertilization."
            ),
            DiseaseInfo(
                id = "banana_sigatoka",
                name = "Banana Sigatoka",
                cropName = "Banana",
                description = "Fungal disease causing yellow or brown spots and streaks on banana leaves.",
                treatment = "Apply appropriate fungicides, remove and destroy infected leaves, and improve field drainage."
            ),
            DiseaseInfo(
                id = "brinjal_healthy",
                name = "Brinjal Healthy",
                cropName = "Brinjal",
                description = "A healthy eggplant (brinjal) with vibrant, unblemished leaves.",
                treatment = "Ensure adequate fertilization, consistent watering, and regular pest monitoring."
            ),
            DiseaseInfo(
                id = "brinjal_leaf_spot",
                name = "Brinjal Leaf Spot",
                cropName = "Brinjal",
                description = "Circular or irregular brown spots on eggplant leaves, often leading to defoliation.",
                treatment = "Use copper-based fungicides, avoid overhead watering, and remove diseased plant debris."
            ),
            DiseaseInfo(
                id = "cotton_bacterial_blight",
                name = "Cotton Bacterial Blight",
                cropName = "Cotton",
                description = "Water-soaked angular spots on cotton leaves that turn dark brown or black.",
                treatment = "Plant resistant varieties, use certified disease-free seeds, and practice crop rotation."
            ),
            DiseaseInfo(
                id = "cotton_healthy",
                name = "Cotton Healthy",
                cropName = "Cotton",
                description = "A healthy cotton plant showing vigorous growth.",
                treatment = "Maintain standard pest control practices and balanced soil nutrition."
            ),
            DiseaseInfo(
                id = "maize_common_rust",
                name = "Maize Common Rust",
                cropName = "Maize",
                description = "Reddish-brown, elongated pustules appearing on both upper and lower corn leaf surfaces.",
                treatment = "Plant rust-resistant hybrids and apply foliar fungicides early in the season if infection is severe."
            ),
            DiseaseInfo(
                id = "maize_healthy",
                name = "Maize Healthy",
                cropName = "Maize",
                description = "Healthy corn stalks and leaves with deep green coloration.",
                treatment = "Maintain optimal soil moisture and ensure adequate nitrogen levels for continued growth."
            )
        )
    }
}
