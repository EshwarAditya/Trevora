package com.trevora.app.data.repository;

import android.content.Context;
import android.util.Log;

import com.trevora.app.data.model.TrafficModel;
import com.trevora.app.navigation.traffic.TrafficDataProvider;
import com.trevora.app.navigation.traffic.TrafficManager;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository layer for traffic incident queries, route congestion checks,
 * and UI traffic status summaries.
 */
public class TrafficRepository {

    private static final String TAG = "TrafficRepository";
    private static TrafficRepository instance;

    private final TrafficManager trafficManager;
    private final ExecutorService executor;

    public static synchronized TrafficRepository getInstance(Context context) {
        if (instance == null) {
            instance = new TrafficRepository(context.getApplicationContext());
        }
        return instance;
    }

    private TrafficRepository(Context context) {
        this.trafficManager = TrafficManager.getInstance();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface TrafficRepositoryCallback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public void fetchRouteTraffic(GeoPoint start, GeoPoint end, TrafficRepositoryCallback<List<TrafficModel>> callback) {
        executor.execute(() -> {
            try {
                trafficManager.fetchTrafficForRoute(start, end, new TrafficDataProvider.TrafficCallback() {
                    @Override
                    public void onSuccess(List<TrafficModel> trafficSegments) {
                        if (callback != null) callback.onSuccess(trafficSegments);
                    }

                    @Override
                    public void onError(Exception e) {
                        Log.e(TAG, "Error fetching route traffic", e);
                        if (callback != null) callback.onError(e);
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Execution error fetching route traffic", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public String getFormattedTrafficSummary(List<TrafficModel> segments) {
        if (segments == null || segments.isEmpty()) return "🟢 Smooth Traffic";
        int totalDelaySecs = 0;
        TrafficModel.CongestionLevel maxCongestion = TrafficModel.CongestionLevel.SMOOTH;

        for (TrafficModel tm : segments) {
            totalDelaySecs += tm.getDelaySeconds();
            if (tm.getCongestionLevel().ordinal() > maxCongestion.ordinal()) {
                maxCongestion = tm.getCongestionLevel();
            }
        }

        int delayMins = (int) Math.ceil(totalDelaySecs / 60.0);
        switch (maxCongestion) {
            case SEVERELY_CONGESTED:
            case HEAVY:
                return String.format("🔴 Heavy Traffic (+%d mins)", Math.max(1, delayMins));
            case MODERATE:
                return String.format("🟡 Moderate Delays (+%d mins)", Math.max(1, delayMins));
            case SMOOTH:
            default:
                return "🟢 Smooth Traffic";
        }
    }
}
