package com.trevora.app.navigation.traffic;

import com.trevora.app.data.model.TrafficModel;

import org.osmdroid.util.GeoPoint;

import java.util.List;

/**
 * Extensible provider interface for fetching live or simulated traffic data,
 * route congestion, and road incident reports.
 */
public interface TrafficDataProvider {

    interface TrafficCallback {
        void onSuccess(List<TrafficModel> trafficSegments);
        void onError(Exception e);
    }

    /**
     * Fetches traffic congestion and incident data along a route bounding box or path.
     */
    void fetchTrafficData(GeoPoint start, GeoPoint end, TrafficCallback callback);

    /**
     * Returns congestion info for a specific road segment between two points.
     */
    TrafficModel getCongestionForSegment(GeoPoint start, GeoPoint end);

    /**
     * Checks if traffic data service is available and active.
     */
    boolean isAvailable();
}
