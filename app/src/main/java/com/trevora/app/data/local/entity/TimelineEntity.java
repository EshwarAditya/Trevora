package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Room entity representing an individual Smart Trip Timeline event.
 * Automatically logs events such as TRIP_STARTED, TRIP_PAUSED, TRIP_RESUMED, TRIP_ENDED,
 * ARRIVAL_PLACE, PHOTO_CAPTURED, NOTE_ADDED, and EXPENSE_ADDED.
 */
@Entity(tableName = "trip_timeline")
public class TimelineEntity {

    // Timeline Event Types
    public static final String TYPE_TRIP_STARTED   = "TRIP_STARTED";
    public static final String TYPE_TRIP_PAUSED    = "TRIP_PAUSED";
    public static final String TYPE_TRIP_RESUMED   = "TRIP_RESUMED";
    public static final String TYPE_TRIP_ENDED     = "TRIP_ENDED";
    public static final String TYPE_ARRIVAL_PLACE  = "ARRIVAL_PLACE";
    public static final String TYPE_PHOTO_CAPTURED = "PHOTO_CAPTURED";
    public static final String TYPE_NOTE_ADDED     = "NOTE_ADDED";
    public static final String TYPE_EXPENSE_ADDED  = "EXPENSE_ADDED";

    @PrimaryKey
    @NonNull
    public String id;

    public String tripId;          // Associated trip ID
    public String userId;          // Firebase UID of owner
    public String eventType;       // Event type constant (e.g. TRIP_STARTED)
    public String title;           // e.g. "Trip Started", "Arrival at Charminar"
    public String description;     // Detailed narrative or notes
    public long timestampMs;       // Epoch timestamp in ms
    public String timeString;      // Formatted time string, e.g. "10:30 AM"
    public double latitude;        // GPS Latitude
    public double longitude;       // GPS Longitude
    public String address;         // Geocoded human-readable location address
    public double speed;           // Speed in km/h at event time
    public String weather;         // Weather summary, e.g. "28°C Sunny"
    public String extraDataJson;   // JSON string containing extra metadata (photoUrl, expenseAmount, etc.)

    public long createdAtMs;
    public String syncStatus;      // SyncStatus constant (SYNCED, PENDING_UPDATE)

    public TimelineEntity() {
        this.id = UUID.randomUUID().toString();
        this.timestampMs = System.currentTimeMillis();
        this.timeString = formatTimeString(this.timestampMs);
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.weather = "26°C Clear";
        this.extraDataJson = "{}";
    }

    @Ignore
    public TimelineEntity(String tripId, String userId, String eventType, String title,
                          String description, double latitude, double longitude, String address, double speed) {
        this.id = UUID.randomUUID().toString();
        this.tripId = tripId;
        this.userId = userId;
        this.eventType = eventType;
        this.title = title;
        this.description = description;
        this.timestampMs = System.currentTimeMillis();
        this.timeString = formatTimeString(this.timestampMs);
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address != null ? address : String.format(Locale.US, "%.4f, %.4f", latitude, longitude);
        this.speed = speed;
        this.weather = "26°C Clear";
        this.extraDataJson = "{}";
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public static String formatTimeString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);
        return sdf.format(new Date(epochMs));
    }

    public static String formatDateString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
