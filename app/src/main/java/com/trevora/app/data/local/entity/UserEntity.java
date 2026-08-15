package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * Room entity representing a cached user profile.
 * The primary key is the Firebase user UID.
 */
@Entity(tableName = "users")
public class UserEntity {

    @PrimaryKey
    @NonNull
    public String uid;

    public String email;
    public String displayName;
    public String photoUrl;
    public long lastUpdatedMs;   // Timestamp of last local write (ms)
    public String syncStatus;    // "SYNCED" | "PENDING_UPDATE"

    public UserEntity() {}

    @Ignore
    public UserEntity(String uid, String email, String displayName, String photoUrl) {
        this.uid = uid;
        this.email = email;
        this.displayName = displayName;
        this.photoUrl = photoUrl;
        this.lastUpdatedMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }
}
