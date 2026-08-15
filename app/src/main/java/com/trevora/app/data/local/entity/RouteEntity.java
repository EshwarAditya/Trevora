package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.UUID;

/**
 * Room entity representing a recorded GPS route.
 * The coordinates are stored as a JSON-serialised String via a TypeConverter
 * to avoid needing a separate table.
 */
@Entity(tableName = "routes")
public class RouteEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;           // Firebase UID of the recorder
    public String tripId;           // Optional: link a route to a trip (nullable)
    public String name;             // E.g. "Morning Walk - 23 Jul"
    public double distanceKm;
    public long durationMs;
    public String coordinatesJson;  // JSON array of {lat, lon} pairs (TypeConverter)
    public long recordedAtMs;
    public long lastUpdatedMs;
    public String syncStatus;       // SyncStatus constant

    public RouteEntity() {}

    @Ignore
    public RouteEntity(String userId, String tripId, String name,
                       double distanceKm, long durationMs, String coordinatesJson) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.tripId = tripId;
        this.name = name;
        this.distanceKm = distanceKm;
        this.durationMs = durationMs;
        this.coordinatesJson = coordinatesJson;
        this.recordedAtMs = System.currentTimeMillis();
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }
}
