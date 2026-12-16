package com.example.cropscan.data.model

data class UserProfile(
    val name: String = "",
    val email: String = "",
    val profilePicUrl: String = "",
    val totalScans: Int = 0
)
