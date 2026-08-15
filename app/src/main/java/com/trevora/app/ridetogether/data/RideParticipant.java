package com.trevora.app.ridetogether.data;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents a rider participant in Firestore subcollection rides/{rideId}/participants/{uid}.
 */
public class RideParticipant {
    private String uid;
    private String displayName;
    private String photoUrl;
    private long joinedAt;
    private boolean isActive;
    private double lastLatitude;
    private double lastLongitude;
    private long lastUpdatedAt;
    private String activityStatus; // "RIDING", "STATIONARY", "SOS"
    private boolean isHost;

    public RideParticipant() {
        // Firestore default constructor
    }

    public RideParticipant(String uid, String displayName, String photoUrl, boolean isHost) {
        this.uid = uid;
        this.displayName = displayName;
        this.photoUrl = photoUrl;
        this.joinedAt = System.currentTimeMillis();
        this.isActive = true;
        this.lastLatitude = 0.0;
        this.lastLongitude = 0.0;
        this.lastUpdatedAt = System.currentTimeMillis();
        this.activityStatus = "RIDING";
        this.isHost = isHost;
    }

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public long getJoinedAt() { return joinedAt; }
    public void setJoinedAt(long joinedAt) { this.joinedAt = joinedAt; }

    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }

    public double getLastLatitude() { return lastLatitude; }
    public void setLastLatitude(double lastLatitude) { this.lastLatitude = lastLatitude; }

    public double getLastLongitude() { return lastLongitude; }
    public void setLastLongitude(double lastLongitude) { this.lastLongitude = lastLongitude; }

    public long getLastUpdatedAt() { return lastUpdatedAt; }
    public void setLastUpdatedAt(long lastUpdatedAt) { this.lastUpdatedAt = lastUpdatedAt; }

    public String getActivityStatus() { return activityStatus; }
    public void setActivityStatus(String activityStatus) { this.activityStatus = activityStatus; }

    public boolean isHost() { return isHost; }
    public void setHost(boolean host) { isHost = host; }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", uid);
        map.put("displayName", displayName);
        map.put("photoUrl", photoUrl);
        map.put("joinedAt", joinedAt);
        map.put("isActive", isActive);
        map.put("lastLatitude", lastLatitude);
        map.put("lastLongitude", lastLongitude);
        map.put("lastUpdatedAt", lastUpdatedAt);
        map.put("activityStatus", activityStatus);
        map.put("isHost", isHost);
        return map;
    }
}
