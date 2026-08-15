package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.SosAlertEntity;

import java.util.List;

@Dao
public interface SosAlertDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(SosAlertEntity sosAlert);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<SosAlertEntity> sosAlerts);

    @Update
    void update(SosAlertEntity sosAlert);

    @Delete
    void delete(SosAlertEntity sosAlert);

    @Query("SELECT * FROM sos_alerts WHERE userId = :userId ORDER BY timestampMs DESC")
    List<SosAlertEntity> getAllByUser(String userId);

    @Query("SELECT * FROM sos_alerts WHERE id = :id LIMIT 1")
    SosAlertEntity getById(String id);

    @Query("SELECT * FROM sos_alerts WHERE syncStatus != 'SYNCED'")
    List<SosAlertEntity> getPendingSync();

    @Query("UPDATE sos_alerts SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);
}
