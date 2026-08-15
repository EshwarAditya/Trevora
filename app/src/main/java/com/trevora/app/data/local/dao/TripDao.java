package com.trevora.app.data.local.dao;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.TripEntity;

import java.util.List;

@Dao
public interface TripDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(TripEntity trip);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<TripEntity> trips);

    @Update
    void update(TripEntity trip);

    @Delete
    void delete(TripEntity trip);

    @Query("SELECT * FROM trips WHERE userId = :userId ORDER BY startDateMs DESC")
    List<TripEntity> getAllByUser(String userId);

    @Query("SELECT * FROM trips WHERE userId = :userId AND dateString = :dateString ORDER BY startDateMs DESC")
    List<TripEntity> getTripsByDate(String userId, String dateString);

    @Query("SELECT DISTINCT dateString FROM trips WHERE userId = :userId AND dateString IS NOT NULL")
    List<String> getTripDatesForUser(String userId);

    @Query("SELECT * FROM trips WHERE id = :id LIMIT 1")
    TripEntity getById(String id);

    @Query("UPDATE trips SET isFavorite = :isFavorite, lastUpdatedMs = :updatedMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void updateFavorite(String id, boolean isFavorite, long updatedMs);

    @Query("UPDATE trips SET notes = :notes, lastUpdatedMs = :updatedMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void updateNotes(String id, String notes, long updatedMs);

    @Query("SELECT * FROM trips WHERE syncStatus != 'SYNCED'")
    List<TripEntity> getPendingSync();

    @Query("UPDATE trips SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);

    @Query("UPDATE trips SET syncStatus = 'PENDING_DELETE' WHERE id = :id")
    void markForDeletion(String id);

    @Query("UPDATE trips SET title = :title, description = :description, lastUpdatedMs = :updatedMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void updateTripDetails(String id, String title, String description, long updatedMs);

    @Query("UPDATE trips SET photosJson = :photosJson, lastUpdatedMs = :updatedMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void updateTripPhotos(String id, String photosJson, long updatedMs);

    @Query("UPDATE trips SET rating = :rating, lastUpdatedMs = :updatedMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void updateTripRating(String id, float rating, long updatedMs);

    @Query("DELETE FROM trips WHERE id = :id")
    void hardDelete(String id);
}
