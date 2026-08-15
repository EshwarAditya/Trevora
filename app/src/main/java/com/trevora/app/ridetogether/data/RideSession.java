package com.trevora.app.ridetogether.data;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents a group ride session in Firestore collection rides/{rideId}.
 */
public class RideSession {
    private String rideId;
    private String creatorId;
    private String destination;
    private double destinationLat;
    private double destinationLng;
    private String status; // "WAITING", "ACTIVE", "COMPLETED"
    private long createdAt;
    private long startedAt;
    private long completedAt;

    public RideSession() {
        // Firestore default constructor
    }

    public RideSession(String rideId, String creatorId, String destination, double destinationLat, double destinationLng) {
        this.rideId = rideId;
        this.creatorId = creatorId;
        this.destination = destination;
        this.destinationLat = destinationLat;
        this.destinationLng = destinationLng;
        this.status = "WAITING";
        this.createdAt = System.currentTimeMillis();
        this.startedAt = 0L;
        this.completedAt = 0L;
    }

    public String getRideId() { return rideId; }
    public void setRideId(String rideId) { this.rideId = rideId; }

    public String getCreatorId() { return creatorId; }
    public void setCreatorId(String creatorId) { this.creatorId = creatorId; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public double getDestinationLat() { return destinationLat; }
    public void setDestinationLat(double destinationLat) { this.destinationLat = destinationLat; }

    public double getDestinationLng() { return destinationLng; }
    public void setDestinationLng(double destinationLng) { this.destinationLng = destinationLng; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getStartedAt() { return startedAt; }
    public void setStartedAt(long startedAt) { this.startedAt = startedAt; }

    public long getCompletedAt() { return completedAt; }
    public void setCompletedAt(long completedAt) { this.completedAt = completedAt; }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new HashMap<>();
        map.put("rideId", rideId);
        map.put("creatorId", creatorId);
        map.put("destination", destination);
        map.put("destinationLat", destinationLat);
        map.put("destinationLng", destinationLng);
        map.put("status", status);
        map.put("createdAt", createdAt);
        map.put("startedAt", startedAt);
        map.put("completedAt", completedAt);
        return map;
    }
}
