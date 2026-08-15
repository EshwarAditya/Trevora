package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.UserEntity;

import java.util.List;

@Dao
public interface UserDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(UserEntity user);

    @Update
    void update(UserEntity user);

    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    UserEntity getByUid(String uid);

    @Query("SELECT * FROM users WHERE syncStatus != 'SYNCED'")
    List<UserEntity> getPendingSync();

    @Query("UPDATE users SET syncStatus = :status WHERE uid = :uid")
    void updateSyncStatus(String uid, String status);

    @Query("DELETE FROM users WHERE uid = :uid")
    void deleteByUid(String uid);
}
