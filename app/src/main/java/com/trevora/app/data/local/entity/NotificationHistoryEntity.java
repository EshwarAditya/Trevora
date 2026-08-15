package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

/**
 * Room Entity representing tourist notification history logs,
 * capturing place ID, notification timestamp, distance, coordinates, trip ID,
 * and user engagement states (opened, dismissed, visited).
 */
@Entity(
        tableName = "notification_history",
        indices = {
                @Index("userId"),
                @Index("placeId"),
                @Index("tripId"),
                @Index("syncStatus")
        }
)
public class NotificationHistoryEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;
    public String placeId;
    public String placeName;
    public long notificationTime;
    public double distanceKm;
    public double estimatedTimeMins;
    public double latitude;
    public double longitude;
    public String tripId;
    public boolean isOpened;
    public boolean isDismissed;
    public boolean isVisited;
    public boolean isViewedInApp;
    public String syncStatus;
    public long lastUpdatedMs;

    public NotificationHistoryEntity() {
        this.id = UUID.randomUUID().toString();
        this.notificationTime = System.currentTimeMillis();
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.isOpened = false;
        this.isDismissed = false;
        this.isVisited = false;
        this.isViewedInApp = false;
    }

    @Ignore
    public NotificationHistoryEntity(String userId, String placeId, String placeName, double distanceKm,
                                      double latitude, double longitude, String tripId) {
        this();
        this.userId = userId != null ? userId : "anonymous";
        this.placeId = placeId;
        this.placeName = placeName;
        this.distanceKm = distanceKm;
        this.estimatedTimeMins = Math.max(1.0, Math.round((distanceKm / 40.0) * 60.0));
        this.latitude = latitude;
        this.longitude = longitude;
        this.tripId = tripId;
    }
}
