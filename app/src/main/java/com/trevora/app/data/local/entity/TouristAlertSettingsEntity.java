package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Room Entity representing user-configurable Tourist Alert Settings:
 * Notification Radius, Sound, Vibration, Silent Mode, Active Trips constraint,
 * Category Filters, Minimum Distance, Max Notifications Per Trip, and Sync State.
 */
@Entity(tableName = "tourist_alert_settings")
public class TouristAlertSettingsEntity {

    @PrimaryKey
    @NonNull
    public String userId;

    public boolean isProximityAlertsEnabled;
    public boolean onlyDuringActiveTrips;
    public double radiusKm;
    public boolean soundEnabled;
    public boolean vibrationEnabled;
    public boolean silentMode;
    public boolean narrationEnabled;
    public String favoriteCategoriesJson;
    public float minDistanceMeters;
    public int maxNotificationsPerTrip; // -1 for Unlimited

    public String syncStatus;
    public long lastUpdatedMs;

    public TouristAlertSettingsEntity() {
        this.userId = "anonymous";
        this.isProximityAlertsEnabled = true;
        this.onlyDuringActiveTrips = false;
        this.radiusKm = 3.0;
        this.soundEnabled = true;
        this.vibrationEnabled = true;
        this.silentMode = false;
        this.narrationEnabled = true;
        this.favoriteCategoriesJson = "[\"All\"]";
        this.minDistanceMeters = 15.0f;
        this.maxNotificationsPerTrip = -1; // Unlimited
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.lastUpdatedMs = System.currentTimeMillis();
    }

    @androidx.room.Ignore
    public TouristAlertSettingsEntity(@NonNull String userId) {
        this();
        this.userId = userId;
    }
}
