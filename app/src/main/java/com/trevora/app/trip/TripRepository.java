package com.trevora.app.trip;

import android.content.Context;
import android.location.Location;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.RouteDao;
import com.trevora.app.data.local.dao.TripDao;
import com.trevora.app.data.local.entity.RouteEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.firebase.FirestoreManager;
import com.trevora.app.firebase.UserSyncManager;
import com.trevora.app.location.TrackingSession;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository wrapping Room DB operations and Firestore sync for Trips and Routes.
 * Enforces Firebase Auth UID user scoping (users/{uid}/trips/{tripId}) and auto data restoration.
 */
public class TripRepository {

    private static volatile TripRepository instance;

    private final Context context;
    private final TripDao tripDao;
    private final RouteDao routeDao;
    private final Handler mainHandler;

    private TripEntity lastSavedTrip;

    public interface SaveCallback {
        void onSuccess(TripEntity trip, RouteEntity route);
        void onError(Exception e);
    }

    public interface UpdateCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public interface GetTripsCallback {
        void onSuccess(List<TripEntity> trips);
        void onError(Exception e);
    }

    public interface GetSingleTripCallback {
        void onSuccess(TripEntity trip);
        void onError(Exception e);
    }

    public interface GetTripDatesCallback {
        void onSuccess(List<String> dates);
        void onError(Exception e);
    }

    public interface SyncCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private TripRepository(Context context) {
        this.context = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(this.context);
        this.tripDao = db.tripDao();
        this.routeDao = db.routeDao();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static TripRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (TripRepository.class) {
                if (instance == null) {
                    instance = new TripRepository(context);
                }
            }
        }
        return instance;
    }

    public TripEntity getLastSavedTrip() {
        return lastSavedTrip;
    }

    /**
     * Saves a completed TrackingSession as a TripEntity + RouteEntity in Room DB and Firestore users/{uid}/trips.
     */
    public void saveTrackingSession(TrackingSession session, String title, String destination, SaveCallback callback) {
        if (session != null && !session.markAsSaved()) {
            android.util.Log.w("TripSavePipeline", "[1/6] TrackingSession already saved. Skipping duplicate save request.");
            if (callback != null) {
                mainHandler.post(() -> callback.onSuccess(lastSavedTrip, null));
            }
            return;
        }

        android.util.Log.d("TripSavePipeline", "[1/6] saveTrackingSession initiated for title: " + title);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        List<Location> points = (session != null && !session.isEmpty()) ? session.getPoints() : new ArrayList<>();
        if (points.isEmpty()) {
            android.util.Log.e("TripSavePipeline", "[1/6] Cannot save trip: TrackingSession contains 0 valid GPS points.");
            if (callback != null) {
                mainHandler.post(() -> callback.onError(new IllegalStateException("No GPS data recorded for this trip.")));
            }
            return;
        }

        long startDateMs = points.get(0).getTime();
        long endDateMs = points.get(points.size() - 1).getTime();

        String finalTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : "Trip " + System.currentTimeMillis();
        String finalDest = (destination != null && !destination.trim().isEmpty()) ? destination.trim() : "Custom Route";

        TripEntity trip = new TripEntity(userId, finalTitle, finalDest, "", startDateMs, endDateMs);
        trip.distanceKm = (session != null) ? session.getDistanceKm() : 0.0;
        trip.durationMs = (session != null) ? session.getElapsedMs() : (endDateMs - startDateMs);

        double hours = trip.durationMs / 3600000.0;
        trip.avgSpeed = hours > 0 ? (trip.distanceKm / hours) : 0.0;

        double maxSpeedMps = 0.0;
        for (Location loc : points) {
            if (loc.hasSpeed() && loc.getSpeed() > maxSpeedMps) {
                maxSpeedMps = loc.getSpeed();
            }
        }
        trip.maxSpeed = maxSpeedMps > 0 ? (maxSpeedMps * 3.6) : 0.0;

        String coordsJson = convertPointsToJson(points);
        trip.coordinatesJson = coordsJson;
        trip.visitedPlacesJson = extractVisitedPlacesJson(finalDest);
        trip.photosJson = "[]";
        trip.notes = "Completed travel recording.";
        trip.weather = "Not recorded";
        trip.isFavorite = false;
        trip.syncStatus = SyncStatus.PENDING_UPDATE;

        RouteEntity route = new RouteEntity(userId, trip.id, finalTitle + " Route", trip.distanceKm, trip.durationMs, coordsJson);
        route.syncStatus = SyncStatus.PENDING_UPDATE;

        lastSavedTrip = trip;
        android.util.Log.d("TripSavePipeline", "[2/6] TripEntity prepared with ID: " + trip.id + ", Date: " + trip.dateString + ", UID: " + userId);

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                tripDao.insert(trip);
                routeDao.insert(route);
                android.util.Log.d("TripSavePipeline", "[3/6] Room DB insertion SUCCEEDED for trip ID: " + trip.id);

                if (session != null) {
                    session.markAsSaved();
                }

                // Automatically generate Timeline events for trip recording
                com.trevora.app.data.repository.TimelineRepository timelineRepo = com.trevora.app.data.repository.TimelineRepository.getInstance(context);
                Location startLoc = points.get(0);
                Location endLoc = points.get(points.size() - 1);
                
                timelineRepo.recordTripStart(trip.id, startLoc.getLatitude(), startLoc.getLongitude(),
                        startLoc.hasSpeed() ? startLoc.getSpeed() * 3.6 : 0.0, null);

                if (!"Custom Route".equals(finalDest)) {
                    timelineRepo.recordArrivalAtPlace(trip.id, finalDest, "Reached destination: " + finalDest,
                            endLoc.getLatitude(), endLoc.getLongitude(), endLoc.hasSpeed() ? endLoc.getSpeed() * 3.6 : 0.0, null);
                }

                timelineRepo.recordTripEnd(trip.id, endLoc.getLatitude(), endLoc.getLongitude(),
                        endLoc.hasSpeed() ? endLoc.getSpeed() * 3.6 : 0.0,
                        String.format(java.util.Locale.US, "Completed travel recording of %.2f km.", trip.distanceKm), null);

                // Save to Firestore under users/{uid}/trips/{tripId}
                saveTripToFirestore(trip);

                // Automatically recalculate and sync analytics after every completed trip
                com.trevora.app.data.repository.AnalyticsRepository.getInstance(context).calculateAndSyncAnalytics(null);

                android.util.Log.d("TripSavePipeline", "[5/6] Room save and auxiliary records complete. Triggering UI callback for: " + trip.id);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(trip, route));
                }
            } catch (Exception e) {
                android.util.Log.e("TripSavePipeline", "[ERROR] Room DB insertion failed: " + e.getMessage(), e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Retrieves all dates (format: "yyyy-MM-dd") that contain trips for the current user.
     */
    public void getTripDates(GetTripDatesCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        if ("anonymous".equals(userId) || com.trevora.app.auth.GuestSessionManager.isGuestMode(context)) {
            if (callback != null) {
                callback.onSuccess(new ArrayList<>());
            }
            return;
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                migrateAnonymousTripsIfNeeded(userId);
                List<String> dates = tripDao.getTripDatesForUser(userId);
                if (dates == null) {
                    dates = new ArrayList<>();
                }
                final List<String> resultDates = dates;
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(resultDates));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Retrieves all trips recorded on a specific date ("yyyy-MM-dd").
     */
    public void getTripsByDate(String dateString, GetTripsCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        if ("anonymous".equals(userId) || com.trevora.app.auth.GuestSessionManager.isGuestMode(context)) {
            if (callback != null) {
                callback.onSuccess(new ArrayList<>());
            }
            return;
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                migrateAnonymousTripsIfNeeded(userId);
                List<TripEntity> trips = tripDao.getTripsByDate(userId, dateString);
                if (trips == null) {
                    trips = new ArrayList<>();
                }
                final List<TripEntity> resultTrips = trips;
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(resultTrips));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Retrieves all trips for the current user.
     */
    public void getAllTrips(GetTripsCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        if ("anonymous".equals(userId) || com.trevora.app.auth.GuestSessionManager.isGuestMode(context)) {
            if (callback != null) {
                callback.onSuccess(new ArrayList<>());
            }
            return;
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                migrateAnonymousTripsIfNeeded(userId);
                List<TripEntity> trips = tripDao.getAllByUser(userId);
                if (trips == null) {
                    trips = new ArrayList<>();
                }
                final List<TripEntity> resultTrips = trips;
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(resultTrips));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void getTripById(String tripId, GetSingleTripCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                TripEntity trip = tripDao.getById(tripId);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(trip));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Toggles favorite status for a trip.
     */
    public void toggleFavorite(String tripId, boolean isFavorite, UpdateCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                long updatedMs = System.currentTimeMillis();
                tripDao.updateFavorite(tripId, isFavorite, updatedMs);
                TripEntity trip = tripDao.getById(tripId);
                if (trip != null) {
                    saveTripToFirestore(trip);
                }
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Updates notes for a trip.
     */
    public void updateTripNotes(String tripId, String notes, UpdateCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                long updatedMs = System.currentTimeMillis();
                tripDao.updateNotes(tripId, notes, updatedMs);
                TripEntity trip = tripDao.getById(tripId);
                if (trip != null) {
                    saveTripToFirestore(trip);
                }
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Updates trip title.
     */
    public void updateTripTitle(String tripId, String newTitle, UpdateCallback callback) {
        if (tripId == null || newTitle == null || newTitle.trim().isEmpty()) {
            if (callback != null) {
                mainHandler.post(() -> callback.onError(new IllegalArgumentException("Invalid tripId or title")));
            }
            return;
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                TripEntity trip = tripDao.getById(tripId);
                if (trip != null) {
                    trip.title = newTitle.trim();
                    trip.lastUpdatedMs = System.currentTimeMillis();
                    trip.syncStatus = SyncStatus.PENDING_UPDATE;
                    tripDao.update(trip);

                    if (lastSavedTrip != null && tripId.equals(lastSavedTrip.id)) {
                        lastSavedTrip.title = newTitle.trim();
                    }

                    saveTripToFirestore(trip);

                    if (callback != null) {
                        mainHandler.post(callback::onSuccess);
                    }
                } else {
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(new Exception("Trip not found with id: " + tripId)));
                    }
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Updates trip title and description.
     */
    public void updateTripDetails(String tripId, String title, String description, UpdateCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                long updatedMs = System.currentTimeMillis();
                tripDao.updateTripDetails(tripId, title, description, updatedMs);
                TripEntity trip = tripDao.getById(tripId);
                if (trip != null) {
                    saveTripToFirestore(trip);
                }
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Appends a photo URL to the trip's photos JSON array.
     */
    public void addTripPhoto(String tripId, String photoUrl, UpdateCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                TripEntity trip = tripDao.getById(tripId);
                if (trip != null) {
                    JSONArray arr;
                    if (trip.photosJson != null && !trip.photosJson.isEmpty()) {
                        try {
                            arr = new JSONArray(trip.photosJson);
                        } catch (Exception e) {
                            arr = new JSONArray();
                        }
                    } else {
                        arr = new JSONArray();
                    }
                    arr.put(photoUrl);
                    trip.photosJson = arr.toString();
                    long updatedMs = System.currentTimeMillis();
                    tripDao.updateTripPhotos(tripId, trip.photosJson, updatedMs);
                    saveTripToFirestore(trip);
                }
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Deletes a trip from local Room DB and Firebase Firestore.
     */
    public void deleteTrip(String tripId, UpdateCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                tripDao.hardDelete(tripId);
                if (!"anonymous".equals(uid)) {
                    FirestoreManager.getInstance().deleteUserSubdocument(uid, "trips", tripId);
                }
                FirestoreManager.getInstance().deleteDocument("trips", tripId);

                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Syncs all trips from Firestore users/{uid}/trips into Room database cache.
     */
    public void syncTripsFromFirestore(SyncCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            if (callback != null) callback.onError(new Exception("User not authenticated"));
            return;
        }

        String uid = currentUser.getUid();
        UserSyncManager.getInstance().restoreUserTrips(context, uid, new UserSyncManager.SyncCallback() {
            @Override
            public void onSuccess() {
                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            }

            @Override
            public void onError(Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    /**
     * Helper to save a single TripEntity to users/{uid}/trips and top-level trips.
     */
    public void saveTripToFirestore(TripEntity trip) {
        if (trip == null) return;
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : (trip.userId != null ? trip.userId : "anonymous");

        if ("anonymous".equals(uid)) return;

        trip.userId = uid;

        android.util.Log.d("TripSavePipeline", "[4/6] Initiated Firestore upload for users/" + uid + "/trips/" + trip.id);
        UserSyncManager.getInstance().saveTripToUserSubcollection(uid, trip)
                .addOnSuccessListener(aVoid -> {
                    android.util.Log.d("TripSavePipeline", "[4/6] Firestore upload SUCCEEDED for trip ID: " + trip.id);
                    AppDatabase.getDatabaseExecutor().execute(() -> tripDao.updateSyncStatus(trip.id, SyncStatus.SYNCED));
                })
                .addOnFailureListener(e -> {
                    android.util.Log.w("TripSavePipeline", "[4/6] Firestore upload failed (queued for WorkManager offline retry): " + e.getMessage());
                });
    }

    private void migrateAnonymousTripsIfNeeded(String currentUid) {
        if ("anonymous".equals(currentUid) || currentUid == null || currentUid.isEmpty()) return;
        try {
            List<TripEntity> anonTrips = tripDao.getAllByUser("anonymous");
            if (anonTrips != null && !anonTrips.isEmpty()) {
                for (TripEntity trip : anonTrips) {
                    trip.userId = currentUid;
                    trip.syncStatus = SyncStatus.PENDING_UPDATE;
                    tripDao.insert(trip);
                    saveTripToFirestore(trip);
                }
            }
        } catch (Exception ignored) {}
    }

    private String convertPointsToJson(List<Location> points) {
        JSONArray jsonArray = new JSONArray();
        for (Location loc : points) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("lat", loc.getLatitude());
                obj.put("lon", loc.getLongitude());
                obj.put("time", loc.getTime());
                jsonArray.put(obj);
            } catch (JSONException ignored) {}
        }
        return jsonArray.toString();
    }

    private String extractVisitedPlacesJson(String destination) {
        JSONArray arr = new JSONArray();
        if (destination != null && !destination.trim().isEmpty() && !"Custom Route".equals(destination.trim())) {
            arr.put(destination.trim());
        }
        return arr.toString();
    }
}
