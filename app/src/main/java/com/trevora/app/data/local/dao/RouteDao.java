package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.RouteEntity;

import java.util.List;

@Dao
public interface RouteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(RouteEntity route);

    @Update
    void update(RouteEntity route);

    @Delete
    void delete(RouteEntity route);

    @Query("SELECT * FROM routes WHERE userId = :userId ORDER BY recordedAtMs DESC")
    List<RouteEntity> getAllByUser(String userId);

    @Query("SELECT * FROM routes WHERE tripId = :tripId ORDER BY recordedAtMs DESC")
    List<RouteEntity> getAllByTrip(String tripId);

    @Query("SELECT * FROM routes WHERE id = :id LIMIT 1")
    RouteEntity getById(String id);

    @Query("SELECT * FROM routes WHERE syncStatus != 'SYNCED'")
    List<RouteEntity> getPendingSync();

    @Query("UPDATE routes SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);

    @Query("UPDATE routes SET syncStatus = 'PENDING_DELETE' WHERE id = :id")
    void markForDeletion(String id);

    @Query("DELETE FROM routes WHERE id = :id")
    void hardDelete(String id);
}
