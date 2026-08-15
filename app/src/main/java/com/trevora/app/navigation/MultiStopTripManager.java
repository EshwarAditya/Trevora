package com.trevora.app.navigation;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.gson.Gson;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.model.TripStop;

import org.osmdroid.util.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Manager for Multi-Stop Trip Planning in Trevora:
 * Manages multiple itinerary waypoints, computes multi-segment routes,
 * supports Add, Remove, Skip, and Reorder operations, and synchronizes
 * stop itineraries with Room Database and Firebase Firestore.
 */
public class MultiStopTripManager {

    private static final String TAG = "MultiStopTripManager";
    private static MultiStopTripManager instance;

    private final List<TripStop> stops = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Gson gson = new Gson();

    public static synchronized MultiStopTripManager getInstance() {
        if (instance == null) {
            instance = new MultiStopTripManager();
        }
        return instance;
    }

    private MultiStopTripManager() {}

    public synchronized List<TripStop> getStops() {
        return new ArrayList<>(stops);
    }

    public synchronized void setStops(List<TripStop> newStops) {
        stops.clear();
        if (newStops != null) {
            stops.addAll(newStops);
        }
        renumberStops();
    }

    public synchronized void addStop(TripStop stop) {
        if (stop == null) return;
        stops.add(stop);
        renumberStops();
    }

    public synchronized void removeStop(int index) {
        if (index >= 0 && index < stops.size()) {
            stops.remove(index);
            renumberStops();
        }
    }

    public synchronized void skipStop(int index) {
        if (index >= 0 && index < stops.size()) {
            TripStop stop = stops.get(index);
            stop.setSkipped(true);
            stop.setVisited(false);
        }
    }

    public synchronized void markStopVisited(int index) {
        if (index >= 0 && index < stops.size()) {
            TripStop stop = stops.get(index);
            stop.setVisited(true);
            stop.setSkipped(false);
        }
    }

    public synchronized void reorderStop(int fromIndex, int toIndex) {
        if (fromIndex >= 0 && fromIndex < stops.size() && toIndex >= 0 && toIndex < stops.size()) {
            Collections.swap(stops, fromIndex, toIndex);
            renumberStops();
        }
    }

    private void renumberStops() {
        for (int i = 0; i < stops.size(); i++) {
            stops.get(i).setStopNumber(i + 1);
        }
    }

    public synchronized int getVisitedCount() {
        int count = 0;
        for (TripStop s : stops) {
            if (s.isVisited()) count++;
        }
        return count;
    }

    public synchronized int getRemainingCount() {
        int count = 0;
        for (TripStop s : stops) {
            if (!s.isVisited() && !s.isSkipped()) count++;
        }
        return count;
    }

    public interface MultiStopRouteCallback {
        void onSuccess(EnhancedRouteEngine.RouteResult combinedResult, List<TripStop> updatedStops);
        void onError(Exception e);
    }

    public void calculateMultiStopRoute(Context context, GeoPoint userLocation, RouteProfile profile, MultiStopRouteCallback callback) {
        if (userLocation == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("User location unavailable"));
            return;
        }

        final GeoPoint origin = userLocation;
        final List<TripStop> activeStops = getStops();
        final RouteProfile activeProfile = profile != null ? profile : new RouteProfile();

        executor.execute(() -> {
            try {
                EnhancedRouteEngine.RouteResult combinedResult = new EnhancedRouteEngine.RouteResult();
                List<GeoPoint> combinedPoints = new ArrayList<>();
                List<EnhancedRouteEngine.ManeuverStep> combinedManeuvers = new ArrayList<>();

                GeoPoint currentStart = origin;
                double totalDistanceKm = 0.0;
                int totalEtaMinutes = 0;

                SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.US);
                Calendar cal = Calendar.getInstance();

                for (int i = 0; i < activeStops.size(); i++) {
                    TripStop stop = activeStops.get(i);
                    if (stop.isSkipped()) continue;

                    GeoPoint stopPoint = new GeoPoint(stop.getLatitude(), stop.getLongitude());
                    double distMeters = currentStart.distanceToAsDouble(stopPoint);
                    double segKm = Math.round((distMeters / 1000.0) * 10.0) / 10.0;
                    int segEtaMins = Math.max(1, (int) Math.round((segKm / 45.0) * 60.0));

                    totalDistanceKm += segKm;
                    totalEtaMinutes += segEtaMins;
                    cal.add(Calendar.MINUTE, segEtaMins);

                    stop.setSegmentDistanceKm(segKm);
                    stop.setSegmentEtaMinutes(segEtaMins);
                    stop.setEtaTimeFormatted(timeFormat.format(cal.getTime()));

                    // Add polyline segment
                    combinedPoints.add(currentStart);
                    combinedPoints.add(stopPoint);

                    combinedManeuvers.add(new EnhancedRouteEngine.ManeuverStep(
                            "Stop #" + stop.getStopNumber() + ": Proceed to " + stop.getName(),
                            "straight",
                            stopPoint,
                            totalDistanceKm * 1000.0
                    ));

                    currentStart = stopPoint;
                }

                combinedResult.distanceKm = Math.round(totalDistanceKm * 10.0) / 10.0;
                combinedResult.etaMinutes = totalEtaMinutes;
                combinedResult.etaFormatted = totalEtaMinutes >= 60 ? (totalEtaMinutes / 60) + " hr " + (totalEtaMinutes % 60) + " min" : totalEtaMinutes + " min";
                combinedResult.trafficStatus = "🟢 Multi-Stop Navigation Active";
                combinedResult.polylinePoints = combinedPoints;
                combinedResult.maneuvers = combinedManeuvers;

                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(combinedResult, activeStops));
                }

            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void syncToRoomAndFirebase(Context context, String tripId) {
        if (context == null) return;
        final String targetTripId = (tripId != null && !tripId.isEmpty()) ? tripId : "default_active_trip";
        final List<TripStop> currentStops = getStops();
        final String stopsJson = gson.toJson(currentStops);

        executor.execute(() -> {
            try {
                // Room Sync
                AppDatabase db = AppDatabase.getInstance(context);
                if (db != null) {
                    TripEntity entity = db.tripDao().getById(targetTripId);
                    if (entity == null) {
                        entity = new TripEntity();
                        entity.id = targetTripId;
                        entity.title = "Multi-Stop Roadtrip";
                        entity.destination = currentStops.isEmpty() ? "Multiple Waypoints" : currentStops.get(currentStops.size() - 1).getName();
                        entity.visitedPlacesJson = stopsJson;
                        db.tripDao().insert(entity);
                    } else {
                        entity.visitedPlacesJson = stopsJson;
                        entity.lastUpdatedMs = System.currentTimeMillis();
                        db.tripDao().update(entity);
                    }
                    Log.i(TAG, "Room Database synced successfully with " + currentStops.size() + " stops.");
                }

                // Firebase Firestore Sync
                com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                String uid = currentUser != null ? currentUser.getUid() : "anonymous";
                if (!"anonymous".equals(uid)) {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("visitedPlacesJson", stopsJson);
                    updates.put("lastUpdatedMs", System.currentTimeMillis());

                    com.trevora.app.firebase.FirestoreManager.getInstance()
                            .saveUserSubdocument(uid, "trips", targetTripId, updates)
                            .addOnSuccessListener(aVoid -> Log.i(TAG, "Firebase Firestore synced multi-stop trip successfully"))
                            .addOnFailureListener(e -> Log.w(TAG, "Firebase sync deferred / offline", e));
                }

            } catch (Exception e) {
                Log.e(TAG, "Sync to Room/Firebase encountered error", e);
            }
        });
    }
}
