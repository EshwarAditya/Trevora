package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.NearbyAlertEntity;

import java.util.List;

/**
 * Room Data Access Object for Nearby Tourist Alerts.
 */
@Dao
public interface NearbyAlertDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(NearbyAlertEntity item);

    @Update
    void update(NearbyAlertEntity item);

    @Query("SELECT * FROM nearby_alerts WHERE id = :id LIMIT 1")
    NearbyAlertEntity getById(String id);

    @Query("SELECT * FROM nearby_alerts WHERE userId = :userId AND isActive = 1 ORDER BY distanceKm ASC")
    LiveData<List<NearbyAlertEntity>> getActiveAlertsForUser(String userId);

    @Query("SELECT * FROM nearby_alerts WHERE userId = :userId AND isActive = 1 ORDER BY distanceKm ASC")
    List<NearbyAlertEntity> getActiveAlertsForUserSync(String userId);

    @Query("SELECT * FROM nearby_alerts WHERE userId = :userId AND placeId = :placeId LIMIT 1")
    NearbyAlertEntity getAlertByPlaceId(String userId, String placeId);

    @Query("SELECT * FROM nearby_alerts WHERE syncStatus = :syncStatus")
    List<NearbyAlertEntity> getPendingSyncAlerts(String syncStatus);

    @Query("UPDATE nearby_alerts SET isActive = 0, lastUpdatedMs = :nowMs, syncStatus = 'PENDING_UPDATE' WHERE userId = :userId AND placeId NOT IN (:activePlaceIds)")
    void deactivateAlertsNotInList(String userId, List<String> activePlaceIds, long nowMs);

    @Query("UPDATE nearby_alerts SET isActive = 0, lastUpdatedMs = :nowMs, syncStatus = 'PENDING_UPDATE' WHERE userId = :userId")
    void deactivateAllAlertsForUser(String userId, long nowMs);

    @Query("UPDATE nearby_alerts SET isActive = 0, lastUpdatedMs = :nowMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void dismissAlert(String id, long nowMs);

    @Query("DELETE FROM nearby_alerts WHERE userId = :userId AND isActive = 0")
    void deleteInactiveAlerts(String userId);

    @Query("SELECT * FROM nearby_alerts WHERE syncStatus != 'SYNCED'")
    List<NearbyAlertEntity> getPendingSync();

    @Query("UPDATE nearby_alerts SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);
}
