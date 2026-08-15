package com.trevora.app.navigation.traffic;

import android.util.Log;

import com.trevora.app.data.model.TrafficModel;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Traffic Manager for Trevora Navigation Engine.
 * Coordinates traffic data providers, traffic-adjusted ETAs, road delay thresholds,
 * and traffic-based rerouting triggers. Designed for seamless future live traffic integrations.
 */
public class TrafficManager {

    private static final String TAG = "TrafficManager";
    private static final int DEFAULT_REROUTE_THRESHOLD_MINS = 8; // Reroute if delay > 8 minutes

    private static TrafficManager instance;
    private TrafficDataProvider activeDataProvider;
    private int rerouteDelayThresholdMins = DEFAULT_REROUTE_THRESHOLD_MINS;

    public static synchronized TrafficManager getInstance() {
        if (instance == null) {
            instance = new TrafficManager();
        }
        return instance;
    }

    private TrafficManager() {
        // Default built-in simulated data provider until live service is attached
        this.activeDataProvider = new DefaultTrafficDataProvider();
    }

    public synchronized void setTrafficDataProvider(TrafficDataProvider provider) {
        if (provider != null) {
            this.activeDataProvider = provider;
            Log.i(TAG, "Attached new TrafficDataProvider: " + provider.getClass().getSimpleName());
        }
    }

    public synchronized TrafficDataProvider getActiveDataProvider() {
        return activeDataProvider;
    }

    public int calculateTrafficAdjustedEta(int baseEtaMins, List<TrafficModel> trafficSegments) {
        if (trafficSegments == null || trafficSegments.isEmpty()) return baseEtaMins;
        int totalDelaySecs = 0;
        for (TrafficModel tm : trafficSegments) {
            totalDelaySecs += tm.getDelaySeconds();
        }
        int delayMins = (int) Math.ceil(totalDelaySecs / 60.0);
        return Math.max(1, baseEtaMins + delayMins);
    }

    public boolean shouldRerouteDueToTraffic(int totalDelayMins) {
        return totalDelayMins >= rerouteDelayThresholdMins;
    }

    public void fetchTrafficForRoute(GeoPoint start, GeoPoint end, TrafficDataProvider.TrafficCallback callback) {
        if (activeDataProvider != null) {
            activeDataProvider.fetchTrafficData(start, end, callback);
        } else if (callback != null) {
            callback.onSuccess(new ArrayList<>());
        }
    }

    /**
     * Default provider when no live third-party traffic service (e.g. TomTom/HERE) is attached.
     */
    private static class DefaultTrafficDataProvider implements TrafficDataProvider {
        @Override
        public void fetchTrafficData(GeoPoint start, GeoPoint end, TrafficCallback callback) {
            if (callback != null) {
                callback.onSuccess(new ArrayList<>());
            }
        }

        @Override
        public TrafficModel getCongestionForSegment(GeoPoint start, GeoPoint end) {
            return null;
        }

        @Override
        public boolean isAvailable() {
            return false;
        }
    }
}
