package com.trevora.app.location;

import android.location.Location;

import androidx.annotation.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Singleton repository that acts as the single source of truth for the
 * current tracking session.  The Service writes here; Activities/Fragments
 * read via the listener interface.
 */
public class LocationRepository {

    // ---- Singleton -----------------------------------------------
    private static LocationRepository instance;

    public static synchronized LocationRepository getInstance() {
        if (instance == null) {
            instance = new LocationRepository();
        }
        return instance;
    }

    private LocationRepository() {
        session = new TrackingSession();
    }

    // ---- State ---------------------------------------------------
    private final TrackingSession session;
    private TrackingSession lastCompletedSession;
    private boolean isTracking = false;
    private final List<TrackingListener> listeners = new CopyOnWriteArrayList<>();

    // ---- Public API ----------------------------------------------

    /** Called by the service for every new location fix. */
    public void onNewLocation(Location location) {
        if (!isTracking) return;
        boolean added = session.addPoint(location);
        if (added) notifyListeners(location);
    }

    public void startSession() {
        session.reset();
        isTracking = true;
    }

    public void stopSession() {
        isTracking = false;
        
        // Deep copy points into a new TrackingSession to save as last completed
        lastCompletedSession = new TrackingSession();
        for (Location loc : session.getPoints()) {
            lastCompletedSession.addPoint(loc);
        }
    }

    public boolean isTracking() {
        return isTracking;
    }

    public TrackingSession getSession() {
        return session;
    }
    
    public TrackingSession getLastCompletedSession() {
        return lastCompletedSession;
    }

    // ---- Listener management -------------------------------------

    public interface TrackingListener {
        void onLocationUpdate(Location location, TrackingSession session);
    }

    public void addListener(TrackingListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(TrackingListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    private void notifyListeners(Location location) {
        for (TrackingListener l : listeners) {
            l.onLocationUpdate(location, session);
        }
    }
}
