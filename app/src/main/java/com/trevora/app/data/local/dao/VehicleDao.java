package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.VehicleEntity;

import java.util.List;

/**
 * Room Data Access Object operating on `user_vehicles` table.
 */
@Dao
public interface VehicleDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(VehicleEntity vehicle);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<VehicleEntity> vehicles);

    @Update
    void update(VehicleEntity vehicle);

    @Query("UPDATE user_vehicles SET isPreferred = 0 WHERE userId = :userId")
    void clearPreferredVehicle(String userId);

    @Query("UPDATE user_vehicles SET isPreferred = 1 WHERE id = :id")
    void setPreferredVehicle(String id);

    @Query("SELECT * FROM user_vehicles WHERE userId = :userId AND isPreferred = 1 LIMIT 1")
    VehicleEntity getPreferredVehicle(String userId);

    @Query("SELECT * FROM user_vehicles WHERE userId = :userId AND isPreferred = 1 LIMIT 1")
    LiveData<VehicleEntity> getPreferredVehicleLiveData(String userId);

    @Query("SELECT * FROM user_vehicles WHERE userId = :userId ORDER BY isPreferred DESC, createdAtMs DESC")
    List<VehicleEntity> getAllVehicles(String userId);

    @Query("SELECT * FROM user_vehicles WHERE userId = :userId ORDER BY isPreferred DESC, createdAtMs DESC")
    LiveData<List<VehicleEntity>> getAllVehiclesLiveData(String userId);

    @Query("SELECT * FROM user_vehicles WHERE id = :id LIMIT 1")
    VehicleEntity getById(String id);

    @Query("DELETE FROM user_vehicles WHERE id = :id")
    void deleteById(String id);

    @Query("UPDATE user_vehicles SET syncStatus = :syncStatus WHERE id = :id")
    void updateSyncStatus(String id, String syncStatus);

    @Query("SELECT * FROM user_vehicles WHERE syncStatus != 'SYNCED'")
    List<VehicleEntity> getPendingSync();
}
