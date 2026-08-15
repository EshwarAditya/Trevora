package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.EmergencyContactEntity;

import java.util.List;

@Dao
public interface EmergencyContactDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(EmergencyContactEntity contact);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<EmergencyContactEntity> contacts);

    @Update
    void update(EmergencyContactEntity contact);

    @Delete
    void delete(EmergencyContactEntity contact);

    @Query("SELECT * FROM emergency_contacts WHERE userId = :userId ORDER BY priority ASC, name ASC")
    List<EmergencyContactEntity> getAllByUser(String userId);

    @Query("SELECT * FROM emergency_contacts WHERE userId = :userId AND relationship = :category ORDER BY priority ASC, name ASC")
    List<EmergencyContactEntity> getByCategory(String userId, String category);

    @Query("SELECT * FROM emergency_contacts WHERE id = :id LIMIT 1")
    EmergencyContactEntity getById(String id);

    @Query("SELECT * FROM emergency_contacts WHERE syncStatus != 'SYNCED'")
    List<EmergencyContactEntity> getPendingSync();

    @Query("UPDATE emergency_contacts SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);

    @Query("DELETE FROM emergency_contacts WHERE id = :id")
    void hardDelete(String id);
}
