package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import java.util.UUID;

/**
 * Room Entity representing active nearby tourist alerts detected during a trip/session.
 * Enables live in-app "Nearby Tourist Alerts" display with real-time radius filtering.
 */
@Entity(
        tableName = "nearby_alerts",
        indices = {
                @Index("userId"),
                @Index("placeId"),
                @Index("tripId"),
                @Index("isActive")
        }
)
public class NearbyAlertEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;
    public String placeId;
    public String placeName;
    public String category;
    public double distanceKm;
    public double estimatedTimeMins;
    public double latitude;
    public double longitude;
    public String imageUrl;
    public double rating;
    public String openingHours;
    public String tripId;
    public long detectedTimeMs;
    public boolean isActive;
    public String syncStatus;
    public long lastUpdatedMs;

    public NearbyAlertEntity() {
        this.id = UUID.randomUUID().toString();
        this.detectedTimeMs = System.currentTimeMillis();
        this.lastUpdatedMs = System.currentTimeMillis();
        this.isActive = true;
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    @Ignore
    public NearbyAlertEntity(String userId, String placeId, String placeName, String category,
                              double distanceKm, double estimatedTimeMins, double latitude, double longitude,
                              String imageUrl, double rating, String openingHours, String tripId) {
        this();
        this.userId = userId != null ? userId : "anonymous";
        this.placeId = placeId;
        this.placeName = placeName;
        this.category = category;
        this.distanceKm = distanceKm;
        this.estimatedTimeMins = estimatedTimeMins;
        this.latitude = latitude;
        this.longitude = longitude;
        this.imageUrl = imageUrl;
        this.rating = rating;
        this.openingHours = openingHours;
        this.tripId = tripId;
    }
}
