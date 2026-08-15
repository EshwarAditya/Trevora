package com.trevora.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.trevora.app.data.local.entity.NotificationHistoryEntity;

import java.util.List;

/**
 * Data Access Object for notification history queries, duplicate checks,
 * user engagement updates, and offline sync fetching.
 */
@Dao
public interface NotificationHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(NotificationHistoryEntity item);

    @Update
    void update(NotificationHistoryEntity item);

    @Query("SELECT * FROM notification_history WHERE id = :id LIMIT 1")
    NotificationHistoryEntity getById(String id);

    @Query("SELECT * FROM notification_history WHERE userId = :userId ORDER BY notificationTime DESC")
    LiveData<List<NotificationHistoryEntity>> getHistoryForUser(String userId);

    @Query("SELECT * FROM notification_history WHERE userId = :userId ORDER BY notificationTime DESC")
    List<NotificationHistoryEntity> getHistoryForUserSync(String userId);

    @Query("SELECT * FROM notification_history WHERE syncStatus = :syncStatus")
    List<NotificationHistoryEntity> getPendingSyncNotifications(String syncStatus);

    @Query("SELECT * FROM notification_history WHERE userId = :userId AND placeId = :placeId AND notificationTime >= :sinceTimeMs LIMIT 1")
    NotificationHistoryEntity getRecentNotificationForPlace(String userId, String placeId, long sinceTimeMs);

    @Query("SELECT COUNT(*) FROM notification_history WHERE tripId = :tripId AND placeId = :placeId")
    int getNotificationCountForPlaceInTrip(String tripId, String placeId);

    @Query("UPDATE notification_history SET isOpened = 1, lastUpdatedMs = :timeMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void markAsOpened(String id, long timeMs);

    @Query("UPDATE notification_history SET isDismissed = 1, lastUpdatedMs = :timeMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void markAsDismissed(String id, long timeMs);

    @Query("UPDATE notification_history SET isVisited = 1, lastUpdatedMs = :timeMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void markAsVisited(String id, long timeMs);

    @Query("UPDATE notification_history SET isViewedInApp = 1, lastUpdatedMs = :timeMs, syncStatus = 'PENDING_UPDATE' WHERE id = :id")
    void markAsViewedInApp(String id, long timeMs);

    @Query("SELECT * FROM notification_history WHERE userId = :userId ORDER BY notificationTime DESC LIMIT :limit OFFSET :offset")
    List<NotificationHistoryEntity> getHistoryPaginated(String userId, int limit, int offset);

    @Query("SELECT * FROM notification_history WHERE userId = :userId AND isOpened = 0 AND isDismissed = 0 ORDER BY notificationTime DESC")
    LiveData<List<NotificationHistoryEntity>> getActiveUnreadNotifications(String userId);

    @Query("DELETE FROM notification_history WHERE notificationTime < :olderThanMs")
    void deleteOldNotifications(long olderThanMs);

    @Query("SELECT COUNT(*) FROM notification_history WHERE userId = :userId")
    int getTotalNotificationsCount(String userId);

    @Query("SELECT COUNT(*) FROM notification_history WHERE userId = :userId AND isOpened = 1")
    int getOpenedNotificationsCount(String userId);

    @Query("SELECT COUNT(*) FROM notification_history WHERE userId = :userId AND isDismissed = 1")
    int getDismissedNotificationsCount(String userId);

    @Query("SELECT COUNT(*) FROM notification_history WHERE userId = :userId AND isVisited = 1")
    int getVisitedPlacesCount(String userId);

    @Query("SELECT COUNT(*) FROM notification_history WHERE userId = :userId AND isOpened = 0 AND isVisited = 0")
    int getIgnoredNotificationsCount(String userId);

    @Query("SELECT placeName FROM notification_history WHERE userId = :userId GROUP BY placeName ORDER BY COUNT(*) DESC LIMIT 1")
    String getMostSuggestedPlace(String userId);

    @Query("SELECT AVG(distanceKm) FROM notification_history WHERE userId = :userId AND isVisited = 1")
    Double getAverageDistanceBeforeVisit(String userId);

    @Query("SELECT * FROM notification_history WHERE syncStatus != 'SYNCED'")
    List<NotificationHistoryEntity> getPendingSync();

    @Query("UPDATE notification_history SET syncStatus = :status WHERE id = :id")
    void updateSyncStatus(String id, String status);
}
