package com.example.cropscan.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val uid: String,
    val name: String?,
    val email: String?,
    val profilePicUrl: String?
)
