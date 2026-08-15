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
 * Room entity representing a user's saved Favorite Place.
 * Categories: Tourist Places, Hotels, Restaurants, Hospitals, Medical Shops,
 * Fuel Stations, EV Charging Stations, Custom Locations.
 */
@Entity(tableName = "favorite_places")
public class FavoriteEntity {

    public static final String CATEGORY_TOURIST    = "Tourist Places";
    public static final String CATEGORY_HOTEL      = "Hotels";
    public static final String CATEGORY_RESTAURANT = "Restaurants";
    public static final String CATEGORY_HOSPITAL   = "Hospitals";
    public static final String CATEGORY_MEDICAL    = "Medical Shops";
    public static final String CATEGORY_FUEL       = "Fuel Stations";
    public static final String CATEGORY_EV         = "EV Charging Stations";
    public static final String CATEGORY_CUSTOM     = "Custom Locations";

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;           // Owner Firebase UID
    public String name;             // E.g. "Golconda Fort"
    public double latitude;
    public double longitude;
    public String category;         // One of CATEGORY_* constants
    public String photoUrl;         // Photo URL or image path
    public String address;          // Formatted address
    public long dateAddedMs;        // Epoch timestamp
    public String dateAddedString;  // Format: "yyyy-MM-dd"
    public String notes;            // Custom user notes

    public long lastUpdatedMs;
    public String syncStatus;       // SyncStatus constant

    public FavoriteEntity() {
        this.id = UUID.randomUUID().toString();
        this.dateAddedMs = System.currentTimeMillis();
        this.dateAddedString = formatDateString(this.dateAddedMs);
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.category = CATEGORY_CUSTOM;
    }

    @Ignore
    public FavoriteEntity(String userId, String name, double latitude, double longitude,
                          String category, String address, String notes) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.category = category != null ? category : CATEGORY_CUSTOM;
        this.address = address != null ? address : "";
        this.notes = notes != null ? notes : "";
        this.photoUrl = "";
        this.dateAddedMs = System.currentTimeMillis();
        this.dateAddedString = formatDateString(this.dateAddedMs);
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public static String formatDateString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
