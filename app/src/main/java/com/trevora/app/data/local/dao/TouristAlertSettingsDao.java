package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.TouristAlertSettingsEntity;

/**
 * DAO for Tourist Alert Settings Room Database table.
 */
@Dao
public interface TouristAlertSettingsDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertOrUpdate(TouristAlertSettingsEntity settings);

    @Update
    void update(TouristAlertSettingsEntity settings);

    @Query("SELECT * FROM tourist_alert_settings WHERE userId = :userId LIMIT 1")
    LiveData<TouristAlertSettingsEntity> getSettingsForUser(String userId);

    @Query("SELECT * FROM tourist_alert_settings WHERE userId = :userId LIMIT 1")
    TouristAlertSettingsEntity getSettingsForUserSync(String userId);

    @Query("SELECT * FROM tourist_alert_settings WHERE syncStatus != 'SYNCED'")
    java.util.List<TouristAlertSettingsEntity> getPendingSync();

    @Query("UPDATE tourist_alert_settings SET syncStatus = :status WHERE userId = :userId")
    void updateSyncStatus(String userId, String status);
}
