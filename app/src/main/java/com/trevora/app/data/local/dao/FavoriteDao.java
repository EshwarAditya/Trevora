package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.FavoriteEntity;

import java.util.List;

@Dao
public interface FavoriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(FavoriteEntity favorite);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<FavoriteEntity> favorites);

    @Update
    void update(FavoriteEntity favorite);

    @Delete
    void delete(FavoriteEntity favorite);

    @Query("SELECT * FROM favorite_places WHERE userId = :userId ORDER BY dateAddedMs DESC")
    List<FavoriteEntity> getAllByUser(String userId);

    @Query("SELECT * FROM favorite_places WHERE userId = :userId AND category = :category ORDER BY dateAddedMs DESC")
    List<FavoriteEntity> getByCategory(String userId, String category);

    @Query("SELECT * FROM favorite_places WHERE id = :id LIMIT 1")
    FavoriteEntity getById(String id);

    @Query("SELECT * FROM favorite_places WHERE syncStatus != 'SYNCED'")
    List<FavoriteEntity> getPendingSync();

    @Query("UPDATE favorite_places SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);

    @Query("DELETE FROM favorite_places WHERE id = :id")
    void hardDelete(String id);
}
