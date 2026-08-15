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
 * Room Entity representing an item in a trip's Packing Checklist.
 */
@Entity(tableName = "packing_checklist", indices = {
        @Index("tripId"),
        @Index("syncStatus")
})
public class PackingItemEntity {

    // Category Constants
    public static final String CAT_ESSENTIALS   = "Essentials";
    public static final String CAT_CLOTHING     = "Clothing";
    public static final String CAT_ELECTRONICS  = "Electronics";
    public static final String CAT_MEDICAL      = "Medical";
    public static final String CAT_DOCUMENTS    = "Documents";
    public static final String CAT_GEAR         = "Gear";
    public static final String CAT_MISC         = "Miscellaneous";

    // Priority Constants
    public static final String PRIORITY_HIGH   = "HIGH";
    public static final String PRIORITY_MEDIUM = "MEDIUM";
    public static final String PRIORITY_LOW    = "LOW";

    // Template Constants
    public static final String TEMPLATE_ROAD_TRIP  = "Road Trip";
    public static final String TEMPLATE_BIKE_TRIP  = "Bike Trip";
    public static final String TEMPLATE_FAMILY_TRIP= "Family Trip";
    public static final String TEMPLATE_SOLO_TRIP  = "Solo Trip";
    public static final String TEMPLATE_ADVENTURE  = "Adventure Trip";
    public static final String TEMPLATE_CAMPING    = "Camping";
    public static final String TEMPLATE_PILGRIMAGE = "Pilgrimage";
    public static final String TEMPLATE_CUSTOM     = "Custom";

    @PrimaryKey
    @NonNull
    public String id;

    public String tripId;             // Associated trip ID
    public String userId;             // Firebase UID of owner
    public String title;              // Item name/title
    public String category;           // Category constant
    public String priority;           // HIGH, MEDIUM, LOW
    public boolean isCompleted;       // Checked/Completed status
    public long reminderTimeMs;       // Optional reminder epoch ms
    public String reminderString;     // Formatted reminder text
    public String templateType;       // Predefined template name or Custom
    public boolean isAutoSuggested;   // True if auto-suggested based on duration

    public long createdAtMs;
    public String syncStatus;         // SyncStatus constant

    public PackingItemEntity() {
        this.id = UUID.randomUUID().toString();
        this.category = CAT_ESSENTIALS;
        this.priority = PRIORITY_MEDIUM;
        this.isCompleted = false;
        this.templateType = TEMPLATE_CUSTOM;
        this.isAutoSuggested = false;
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    @Ignore
    public PackingItemEntity(String tripId, String userId, String title, String category,
                             String priority, String templateType) {
        this.id = UUID.randomUUID().toString();
        this.tripId = tripId;
        this.userId = userId;
        this.title = title;
        this.category = category != null ? category : CAT_ESSENTIALS;
        this.priority = priority != null ? priority : PRIORITY_MEDIUM;
        this.isCompleted = false;
        this.reminderTimeMs = 0L;
        this.reminderString = "";
        this.templateType = templateType != null ? templateType : TEMPLATE_CUSTOM;
        this.isAutoSuggested = false;
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public static String formatReminderString(long epochMs) {
        if (epochMs <= 0) return "";
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd • hh:mm a", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
