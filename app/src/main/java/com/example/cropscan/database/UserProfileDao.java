package com.example.cropscan.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface UserProfileDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(UserProfileEntity userProfileEntity);

    @Query("SELECT * FROM user_profile WHERE uid = :uid LIMIT 1")
    UserProfileEntity getByUid(String uid);
}
