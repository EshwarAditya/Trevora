package com.trevora.app.location;

import android.location.Location;
import java.util.ArrayList;
import java.util.List;

/**
 * Immutable data model for a GPS tracking session.
 * Stores the full list of recorded points and derived stats.
 */
public class TrackingSession {

    private static final int MAX_IN_MEMORY_POINTS = 1000;

    private final List<Location> points;
    private float totalDistanceMeters;
    private long startTimeMs;
    private long lastUpdateTimeMs;
    private float currentSpeedMps;
    private float maxSpeedMps;

    public TrackingSession() {
        points = new ArrayList<>();
        totalDistanceMeters = 0f;
        startTimeMs = 0L;
        lastUpdateTimeMs = 0L;
        currentSpeedMps = 0f;
        maxSpeedMps = 0f;
    }

    /** Add a new GPS point. Returns false if the location is invalid. */
    public boolean addPoint(Location location) {
        if (location == null) return false;

        if (points.isEmpty()) {
            startTimeMs = location.getTime();
        } else {
            Location prev = points.get(points.size() - 1);
            totalDistanceMeters += prev.distanceTo(location);
        }

        currentSpeedMps = location.getSpeed(); // metres per second from GPS
        if (location.hasSpeed() && location.getSpeed() > maxSpeedMps) {
            maxSpeedMps = location.getSpeed();
        }

        lastUpdateTimeMs = location.getTime();
        points.add(location);

        if (points.size() >= MAX_IN_MEMORY_POINTS) {
            decimatePoints();
        }

        return true;
    }

    /** Keep point list memory bounded by dropping alternate intermediate points. */
    private void decimatePoints() {
        if (points.size() < MAX_IN_MEMORY_POINTS) return;
        List<Location> decimated = new ArrayList<>(points.size() / 2 + 2);
        decimated.add(points.get(0));
        for (int i = 1; i < points.size() - 1; i += 2) {
            decimated.add(points.get(i));
        }
        decimated.add(points.get(points.size() - 1));
        points.clear();
        points.addAll(decimated);
    }

    // ---- Derived stats ----------------------------------------

    /** Total distance in kilometres. */
    public double getDistanceKm() {
        return totalDistanceMeters / 1000.0;
    }

    /** Total distance in metres. */
    public float getDistanceMeters() {
        return totalDistanceMeters;
    }

    /** Current speed in km/h. */
    public double getSpeedKmh() {
        return currentSpeedMps * 3.6;
    }

    /** Maximum speed in km/h. */
    public double getMaxSpeedKmh() {
        return maxSpeedMps * 3.6;
    }

    /** Elapsed time since session started, in milliseconds. */
    public long getElapsedMs() {
        if (startTimeMs == 0 || lastUpdateTimeMs == 0) return 0L;
        return lastUpdateTimeMs - startTimeMs;
    }

    /** Formatted duration string HH:MM:SS. */
    public String getFormattedDuration() {
        long totalSeconds = getElapsedMs() / 1000;
        long hours   = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    public List<Location> getPoints() {
        return new ArrayList<>(points);
    }

    public Location getLastPoint() {
        return points.isEmpty() ? null : points.get(points.size() - 1);
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }

    private final java.util.concurrent.atomic.AtomicBoolean isSaved = new java.util.concurrent.atomic.AtomicBoolean(false);

    /** Atomic check-and-set to guarantee a session is saved exactly once. */
    public boolean markAsSaved() {
        return isSaved.compareAndSet(false, true);
    }

    public boolean isSaved() {
        return isSaved.get();
    }

    public void reset() {
        points.clear();
        totalDistanceMeters = 0f;
        startTimeMs = 0L;
        lastUpdateTimeMs = 0L;
        currentSpeedMps = 0f;
        maxSpeedMps = 0f;
        isSaved.set(false);
    }

    public static TrackingSession fromTripEntity(com.trevora.app.data.local.entity.TripEntity trip) {
        TrackingSession s = new TrackingSession();
        if (trip != null && trip.coordinatesJson != null && !trip.coordinatesJson.isEmpty()) {
            try {
                org.json.JSONArray array = new org.json.JSONArray(trip.coordinatesJson);
                for (int i = 0; i < array.length(); i++) {
                    org.json.JSONObject obj = array.getJSONObject(i);
                    Location loc = new Location("db");
                    loc.setLatitude(obj.getDouble("lat"));
                    loc.setLongitude(obj.getDouble("lng"));
                    s.addPoint(loc);
                }
            } catch (Exception ignored) {}
        }
        return s;
    }
}
