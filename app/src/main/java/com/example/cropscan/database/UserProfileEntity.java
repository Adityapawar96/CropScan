package com.example.cropscan.database;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "user_profile")
public class UserProfileEntity {
    @PrimaryKey
    @NonNull
    public String uid;
    public String name;
    public String email;
    public String profilePicUrl;

    public UserProfileEntity(@NonNull String uid, String name, String email, String profilePicUrl) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.profilePicUrl = profilePicUrl;
    }
}
