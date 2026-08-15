package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import androidx.room.Index;

import com.trevora.app.data.local.entity.SyncStatus;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Room entity representing a saved travel trip with comprehensive trip details,
 * unlimited photo metadata, notes, descriptions, tags, rating, and timeline events.
 */
@Entity(tableName = "trips", indices = {
        @Index("userId"),
        @Index("dateString"),
        @Index("syncStatus")
})
public class TripEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;           // Firebase UID of the trip owner
    public String title;            // E.g. "Weekend in Hyderabad"
    public String destination;      // Destination name
    public String description;      // Detailed description
    public String dateString;       // Format: "yyyy-MM-dd" for calendar queries
    public double distanceKm;       // Trip distance in km
    public long durationMs;         // Elapsed duration in ms
    public double avgSpeed;         // Average speed in km/h
    public double maxSpeed;         // Maximum speed in km/h
    public String notes;            // User notes string
    public String photosJson;       // JSON array of photo URLs/paths
    public String visitedPlacesJson; // JSON array of visited place names
    public String weather;          // Weather summary (e.g. "28°C Sunny")
    public boolean isFavorite;      // Favorite trip indicator
    public String coordinatesJson;  // GPS route coordinates
    public long startDateMs;        // Trip start date (epoch ms)
    public long endDateMs;          // Trip end date (epoch ms)

    // Extended Trip Details fields
    public float rating;            // Star rating (0.0 to 5.0)
    public String tagsJson;         // JSON array of tags (e.g. ["#Roadtrip", "#Heritage"])
    public String notesJson;        // JSON array of structured note objects [{"id", "text", "timestampMs"}]
    public String photosMetaDataJson; // JSON array of photo objects [{"url", "caption", "timestampMs"}]
    public String timelineJson;     // JSON array of timeline entries [{"time", "title", "description", "type"}]

    public long createdAtMs;
    public long lastUpdatedMs;
    public String syncStatus;       // SyncStatus constant

    public TripEntity() {
        this.id = UUID.randomUUID().toString();
        this.createdAtMs = System.currentTimeMillis();
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.rating = 5.0f;
        this.tagsJson = "[\"#Travel\", \"#Roadtrip\"]";
        this.notesJson = "[]";
        this.photosMetaDataJson = "[]";
        this.timelineJson = "[]";
    }

    @Ignore
    public TripEntity(String userId, String title, String destination,
                      String description, long startDateMs, long endDateMs) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.title = title;
        this.destination = destination;
        this.description = description;
        this.startDateMs = startDateMs;
        this.endDateMs = endDateMs;
        this.dateString = formatDateString(startDateMs);
        this.createdAtMs = System.currentTimeMillis();
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.photosJson = "[]";
        this.visitedPlacesJson = "[]";
        this.coordinatesJson = "[]";
        this.weather = "Sunny, 26°C";
        this.notes = "";
        this.isFavorite = false;
        this.rating = 5.0f;
        this.tagsJson = "[\"#Travel\", \"#Roadtrip\"]";
        this.notesJson = "[]";
        this.photosMetaDataJson = "[]";
        this.timelineJson = "[]";
    }

    public static String formatDateString(long epochMs) {
        if (epochMs <= 0) {
            epochMs = System.currentTimeMillis();
        }
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
