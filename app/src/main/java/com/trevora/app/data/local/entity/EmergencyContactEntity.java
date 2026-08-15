package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.UUID;

/**
 * Room entity representing a saved Emergency Contact.
 * Categories: Family, Friends, Doctor, Police, Ambulance, Roadside Assistance.
 */
@Entity(tableName = "emergency_contacts")
public class EmergencyContactEntity {

    public static final String CATEGORY_FAMILY    = "Family";
    public static final String CATEGORY_FRIENDS   = "Friends";
    public static final String CATEGORY_DOCTOR    = "Doctor";
    public static final String CATEGORY_POLICE    = "Police";
    public static final String CATEGORY_AMBULANCE = "Ambulance";
    public static final String CATEGORY_ROADSIDE  = "Roadside Assistance";

    public static final int PRIORITY_HIGH   = 1;
    public static final int PRIORITY_MEDIUM = 2;
    public static final int PRIORITY_LOW    = 3;

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;           // Owner Firebase UID
    public String name;             // E.g. "Dr. Rajesh Sharma"
    public String relationship;     // One of CATEGORY_* constants
    public String phoneNumber;      // E.g. "+91 9876543210"
    public String photoUrl;         // Photo URL or image path
    public int priority;            // 1 = High, 2 = Medium, 3 = Low

    public long lastUpdatedMs;
    public String syncStatus;       // SyncStatus constant

    public EmergencyContactEntity() {
        this.id = UUID.randomUUID().toString();
        this.priority = PRIORITY_HIGH;
        this.relationship = CATEGORY_FAMILY;
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    @Ignore
    public EmergencyContactEntity(String userId, String name, String relationship, String phoneNumber, int priority) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.name = name;
        this.relationship = relationship != null ? relationship : CATEGORY_FAMILY;
        this.phoneNumber = phoneNumber;
        this.photoUrl = "";
        this.priority = priority;
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }
}
