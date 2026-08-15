package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.PackingItemEntity;

import java.util.List;

/**
 * Data Access Object operating on `packing_checklist` table.
 */
@Dao
public interface PackingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(PackingItemEntity item);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<PackingItemEntity> items);

    @Update
    void update(PackingItemEntity item);

    @Query("UPDATE packing_checklist SET isCompleted = :isCompleted, syncStatus = :syncStatus WHERE id = :id")
    void updateCompletionStatus(String id, boolean isCompleted, String syncStatus);

    @Query("SELECT * FROM packing_checklist WHERE userId = :userId")
    List<PackingItemEntity> getAllItemsForUser(String userId);

    @Query("SELECT * FROM packing_checklist WHERE userId = :userId AND isCompleted = 1")
    List<PackingItemEntity> getPackedItemsForUser(String userId);

    @Query("SELECT * FROM packing_checklist WHERE tripId = :tripId ORDER BY isCompleted ASC, createdAtMs ASC")
    List<PackingItemEntity> getItemsForTrip(String tripId);

    @Query("SELECT * FROM packing_checklist WHERE tripId = :tripId ORDER BY isCompleted ASC, createdAtMs ASC")
    LiveData<List<PackingItemEntity>> getItemsLiveData(String tripId);

    @Query("SELECT COUNT(*) FROM packing_checklist WHERE tripId = :tripId AND isCompleted = 1")
    int getCompletedCountForTrip(String tripId);

    @Query("SELECT COUNT(*) FROM packing_checklist WHERE tripId = :tripId")
    int getTotalCountForTrip(String tripId);

    @Query("SELECT * FROM packing_checklist WHERE id = :id LIMIT 1")
    PackingItemEntity getById(String id);

    @Query("DELETE FROM packing_checklist WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM packing_checklist WHERE tripId = :tripId")
    void deleteByTripId(String tripId);

    @Query("UPDATE packing_checklist SET syncStatus = :syncStatus WHERE id = :id")
    void updateSyncStatus(String id, String syncStatus);

    @Query("SELECT * FROM packing_checklist WHERE syncStatus != 'SYNCED'")
    List<PackingItemEntity> getPendingSync();
}
