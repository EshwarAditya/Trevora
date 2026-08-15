package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.TimelineEntity;

import java.util.List;

/**
 * Data Access Object for TimelineEntity operating on Room database table `trip_timeline`.
 */
@Dao
public interface TimelineDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(TimelineEntity timelineEntity);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<TimelineEntity> timelineEntities);

    @Update
    void update(TimelineEntity timelineEntity);

    @Query("SELECT * FROM trip_timeline WHERE tripId = :tripId ORDER BY timestampMs ASC")
    List<TimelineEntity> getTimelineForTrip(String tripId);

    @Query("SELECT * FROM trip_timeline WHERE tripId = :tripId ORDER BY timestampMs ASC")
    LiveData<List<TimelineEntity>> getTimelineLiveData(String tripId);

    @Query("SELECT * FROM trip_timeline WHERE id = :id LIMIT 1")
    TimelineEntity getById(String id);

    @Query("SELECT COUNT(*) FROM trip_timeline WHERE tripId = :tripId AND (title LIKE '%' || :placeName || '%' OR description LIKE '%' || :placeName || '%')")
    int getVisitedCountForPlaceInTrip(String tripId, String placeName);

    @Query("DELETE FROM trip_timeline WHERE tripId = :tripId")
    void deleteByTripId(String tripId);

    @Query("DELETE FROM trip_timeline WHERE id = :id")
    void deleteById(String id);

    @Query("UPDATE trip_timeline SET syncStatus = :syncStatus WHERE id = :id")
    void updateSyncStatus(String id, String syncStatus);

    @Query("SELECT * FROM trip_timeline WHERE syncStatus != 'SYNCED'")
    List<TimelineEntity> getPendingSync();
}
