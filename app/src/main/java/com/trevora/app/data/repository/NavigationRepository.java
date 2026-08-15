package com.trevora.app.data.repository;

import android.content.Context;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.model.TripStop;
import com.trevora.app.data.sync.NavigationSyncWorker;
import com.trevora.app.navigation.MultiStopTripManager;
import com.trevora.app.navigation.NavigationStateManager;
import com.trevora.app.navigation.RouteProfile;

import org.osmdroid.util.GeoPoint;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main Navigation Repository coordinating active turn-by-turn guidance sessions,
 * telemetry updates, destination arrival records, multi-stop itineraries, and
 * background synchronization with Room Database, Firebase Firestore, and WorkManager.
 */
public class NavigationRepository {

    private static final String TAG = "NavigationRepository";
    private static NavigationRepository instance;

    private final NavigationStateManager stateManager;
    private final RouteRepository routeRepository;
    private final NavigationHistoryRepository historyRepository;
    private final MultiStopTripManager multiStopManager;
    private final FirebaseFirestore firestore;
    private final ExecutorService executor;

    public static synchronized NavigationRepository getInstance(Context context) {
        if (instance == null) {
            instance = new NavigationRepository(context.getApplicationContext());
        }
        return instance;
    }

    private NavigationRepository(Context context) {
        this.stateManager = NavigationStateManager.getInstance();
        this.routeRepository = RouteRepository.getInstance(context);
        this.historyRepository = NavigationHistoryRepository.getInstance(context);
        this.multiStopManager = MultiStopTripManager.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public void startNavigationSession(Context context, String destinationName, GeoPoint destinationPoint, RouteProfile profile) {
        String tripId = UUID.randomUUID().toString();
        RouteProfile activeProfile = profile != null ? profile : new RouteProfile();

        stateManager.saveState(context, destinationName, destinationPoint,
                activeProfile.transportMode, activeProfile.routeType, 0.0, 0, true, tripId);

        executor.execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(context);
                if (db != null) {
                    TripEntity trip = new TripEntity();
                    trip.id = tripId;
                    trip.title = "Roadtrip to " + (destinationName != null ? destinationName : "Destination");
                    trip.destination = destinationName;
                    trip.startDateMs = System.currentTimeMillis();
                    db.tripDao().insert(trip);
                }
                scheduleBackgroundSync(context);
            } catch (Exception e) {
                Log.e(TAG, "Error starting navigation session in Room", e);
            }
        });
    }

    public void updateLiveTelemetry(Context context, double remainingKm, int etaMins, double currentSpeedKmH) {
        if (context == null) return;
        stateManager.saveState(context, stateManager.getDestinationName(), stateManager.getDestinationPoint(),
                stateManager.getTransportMode(), stateManager.getRouteType(), remainingKm, etaMins, true, stateManager.getCurrentTripId());

        String tripId = stateManager.getCurrentTripId();
        if (tripId != null && !tripId.isEmpty() && firestore != null) {
            com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            String uid = user != null ? user.getUid() : "anonymous";
            if ("anonymous".equals(uid)) return;

            executor.execute(() -> {
                try {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("remainingKm", remainingKm);
                    updates.put("etaMins", etaMins);
                    updates.put("currentSpeedKmH", currentSpeedKmH);
                    updates.put("lastTelemetryUpdateMs", System.currentTimeMillis());

                    com.trevora.app.firebase.FirestoreManager.getInstance()
                            .saveUserSubdocument(uid, "active_navigation", tripId, updates);
                } catch (Exception e) {
                    Log.w(TAG, "Telemetry cloud update deferred", e);
                }
            });
        }
    }

    public void finishNavigationSession(Context context, boolean isCompleted) {
        if (context == null) return;
        String tripId = stateManager.getCurrentTripId();
        stateManager.clearState(context);

        executor.execute(() -> {
            try {
                if (tripId != null && !tripId.isEmpty()) {
                    AppDatabase db = AppDatabase.getInstance(context);
                    if (db != null) {
                        TripEntity trip = db.tripDao().getById(tripId);
                        if (trip != null) {
                            trip.endDateMs = System.currentTimeMillis();
                            trip.durationMs = trip.endDateMs - trip.startDateMs;
                            db.tripDao().update(trip);
                        }
                    }
                }
                scheduleBackgroundSync(context);
            } catch (Exception e) {
                Log.e(TAG, "Error finishing navigation session", e);
            }
        });
    }

    public void recordVisitedDestination(Context context, String name, double lat, double lon) {
        if (context == null) return;
        FavoriteEntity fav = new FavoriteEntity(
                "current_user",
                name != null ? name : "Visited Destination",
                lat, lon,
                FavoriteEntity.CATEGORY_TOURIST,
                "Telangana",
                "Saved from Trevora in-app navigation."
        );
        historyRepository.recordVisitedPlace(fav, null);
        scheduleBackgroundSync(context);
    }

    public void scheduleBackgroundSync(Context context) {
        NavigationSyncWorker.scheduleSync(context);
    }

    public NavigationStateManager getStateManager() { return stateManager; }
    public RouteRepository getRouteRepository() { return routeRepository; }
    public NavigationHistoryRepository getHistoryRepository() { return historyRepository; }
    public MultiStopTripManager getMultiStopManager() { return multiStopManager; }
}
