package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

import androidx.room.Index;

/**
 * Room entity representing a triggered Emergency SOS Alert.
 */
@Entity(tableName = "sos_alerts", indices = {
        @Index("userId"),
        @Index("syncStatus")
})
public class SosAlertEntity {

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;           // Owner Firebase UID
    public long timestampMs;        // Epoch timestamp when triggered
    public String dateString;       // Formatted date string
    public double latitude;
    public double longitude;
    public String address;          // Formatted address
    public String osmUrl;           // OpenStreetMap web link
    public int batteryLevel;        // Device battery % (e.g. 78)
    public String networkType;      // E.g. "WiFi", "5G", "4G", "Cellular"
    public String tripName;         // Active trip name or "No Active Trip"
    public String contactsSent;     // Comma-separated phone numbers
    public String status;           // "SENT", "CANCELLED", "FAILED"

    public long lastUpdatedMs;
    public String syncStatus;       // SyncStatus constant

    public SosAlertEntity() {
        this.id = UUID.randomUUID().toString();
        this.timestampMs = System.currentTimeMillis();
        this.dateString = formatDateString(this.timestampMs);
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
        this.status = "SENT";
    }

    @Ignore
    public SosAlertEntity(String userId, double latitude, double longitude, String address,
                          String osmUrl, int batteryLevel, String networkType, String tripName, String contactsSent) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.timestampMs = System.currentTimeMillis();
        this.dateString = formatDateString(this.timestampMs);
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address != null ? address : "";
        this.osmUrl = osmUrl != null ? osmUrl : "";
        this.batteryLevel = batteryLevel;
        this.networkType = networkType != null ? networkType : "Unknown";
        this.tripName = tripName != null ? tripName : "No Active Trip";
        this.contactsSent = contactsSent != null ? contactsSent : "";
        this.status = "SENT";
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public static String formatDateString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
