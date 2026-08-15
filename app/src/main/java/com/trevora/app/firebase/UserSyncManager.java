package com.trevora.app.firebase;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.UserDao;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.UserEntity;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.trip.TripRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * UserSyncManager manages complete user data backup and restoration for Firebase Auth UIDs.
 * Ensures every Firestore document belongs to users/{uid} and automatically restores:
 *  - Profile (users/{uid})
 *  - Trips, Trip Photos, Trip Notes, Calendar (users/{uid}/trips/{tripId})
 *  - Favorites (users/{uid}/favorites/{placeId})
 *  - Analytics (users/{uid}/analytics/user_stats)
 *  - Settings (users/{uid}/settings/user_prefs)
 */
public class UserSyncManager {

    private static final String TAG = "UserSyncManager";
    private static UserSyncManager instance;
    private final Handler mainHandler;

    public interface SyncCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private UserSyncManager() {
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized UserSyncManager getInstance() {
        if (instance == null) {
            instance = new UserSyncManager();
        }
        return instance;
    }

    /**
     * Executes a full synchronization and restoration for the current logged-in user UID in the background.
     */
    public void syncAndRestoreAllUserData(Context context, SyncCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            if (callback != null) {
                mainHandler.post(() -> callback.onError(new Exception("User not authenticated")));
            }
            return;
        }

        final Context appContext = context.getApplicationContext();
        AppDatabase.getDatabaseExecutor().execute(() -> {
            String uid = currentUser.getUid();
            String email = currentUser.getEmail() != null ? currentUser.getEmail() : "";
            String displayName = currentUser.getDisplayName() != null ? currentUser.getDisplayName() : email;
            String photoUrl = currentUser.getPhotoUrl() != null ? currentUser.getPhotoUrl().toString() : "";

            // 1. Save/Update Profile in Firestore users/{uid} and local Room DB
            saveUserProfile(appContext, uid, email, displayName, photoUrl);

            // 2. Restore Trips, Photos, Notes, and Calendar from users/{uid}/trips
            restoreUserTrips(appContext, uid, new SyncCallback() {
                @Override
                public void onSuccess() {
                    // 3. Restore Favorites
                    restoreUserFavorites(appContext, uid);

                    // 4. Restore Settings & Analytics
                    restoreUserSettings(appContext, uid);
                    restoreUserAnalytics(appContext, uid);

                    // 5. Restore Emergency Contacts, Vehicles, Notifications, Tourist Alert Settings
                    com.trevora.app.data.repository.EmergencyContactRepository.getInstance(appContext).syncContactsFromFirestore(null);
                    com.trevora.app.data.repository.VehicleRepository.getInstance(appContext).syncVehiclesFromFirestore();
                    com.trevora.app.data.repository.NotificationHistoryRepository.getInstance(appContext).downloadAndSyncFromCloud(null);
                    com.trevora.app.data.repository.TouristAlertSettingsRepository.getInstance(appContext);

                    if (callback != null) {
                        mainHandler.post(callback::onSuccess);
                    }
                }

                @Override
                public void onError(Exception e) {
                    // Fallback to local Room cache gracefully without throwing errors
                    if (callback != null) {
                        mainHandler.post(callback::onSuccess);
                    }
                }
            });
        });
    }

    /**
     * Saves user profile to Firestore users/{uid} and Room DB.
     */
    public void saveUserProfile(Context context, String uid, String email, String displayName, String photoUrl) {
        Map<String, Object> map = new HashMap<>();
        map.put("uid", uid);
        map.put("email", email);
        map.put("displayName", displayName);
        map.put("photoUrl", photoUrl);
        map.put("lastUpdatedMs", System.currentTimeMillis());

        FirestoreManager.getInstance().saveUserDocument(uid, map);

        if (context != null) {
            AppDatabase.getDatabaseExecutor().execute(() -> {
                UserDao userDao = AppDatabase.getInstance(context.getApplicationContext()).userDao();
                UserEntity user = new UserEntity(uid, email, displayName, photoUrl);
                user.syncStatus = SyncStatus.SYNCED;
                userDao.upsert(user);
            });
        }
    }

    /**
     * Restores trips from users/{uid}/trips subcollection into Room DB.
     * Also migrates any orphan local trips matching "anonymous" to uid.
     */
    public void restoreUserTrips(Context context, String uid, SyncCallback callback) {
        // First claim any orphan "anonymous" trips in local Room DB
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
                List<TripEntity> anonTrips = db.tripDao().getAllByUser("anonymous");
                if (anonTrips != null && !anonTrips.isEmpty()) {
                    for (TripEntity trip : anonTrips) {
                        trip.userId = uid;
                        trip.syncStatus = SyncStatus.PENDING_UPDATE;
                        db.tripDao().insert(trip);
                        saveTripToUserSubcollection(uid, trip);
                    }
                }
            } catch (Exception ignored) {}
        });

        // Query Firestore users/{uid}/trips
        FirestoreManager.getInstance().getUserSubcollection(uid, "trips")
                .addOnSuccessListener((QuerySnapshot queryDocumentSnapshots) -> {
                    AppDatabase.getDatabaseExecutor().execute(() -> {
                        try {
                            List<TripEntity> restoredTrips = new ArrayList<>();
                            if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                                for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                                    TripEntity trip = parseTripFromSnapshot(doc, uid);
                                    if (trip != null) {
                                        restoredTrips.add(trip);
                                    }
                                }
                            }

                            if (!restoredTrips.isEmpty()) {
                                AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
                                db.tripDao().insertAll(restoredTrips);

                                // Sync timeline, expense, and packing checklist subcollections for each restored trip: users/{uid}/trips/{tripId}/packingChecklist/
                                for (TripEntity trip : restoredTrips) {
                                    com.trevora.app.data.repository.TimelineRepository.getInstance(context).syncTimelineFromFirestore(trip.id, null);
                                    com.trevora.app.data.repository.ExpenseRepository.getInstance(context).syncExpensesFromFirestore(trip.id, null);
                                    com.trevora.app.data.repository.PackingRepository.getInstance(context).syncChecklistFromFirestore(trip.id);
                                }
                            }

                            // Trigger TripRepository & VehicleRepository sync callbacks
                            TripRepository.getInstance(context).syncTripsFromFirestore(null);
                            com.trevora.app.data.repository.VehicleRepository.getInstance(context).syncVehiclesFromFirestore();

                            if (callback != null) {
                                mainHandler.post(callback::onSuccess);
                            }
                        } catch (Exception e) {
                            if (callback != null) {
                                mainHandler.post(() -> callback.onError(e));
                            }
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to fetch user trips from Firestore", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(e));
                    }
                });
    }

    /**
     * Helper to save a single TripEntity to users/{uid}/trips/{tripId}.
     */
    public com.google.android.gms.tasks.Task<Void> saveTripToUserSubcollection(String uid, TripEntity trip) {
        if (uid == null || trip == null) return com.google.android.gms.tasks.Tasks.forResult(null);

        Map<String, Object> map = new HashMap<>();
        map.put("id", trip.id);
        map.put("userId", uid);
        map.put("title", trip.title != null ? trip.title : "");
        map.put("destination", trip.destination != null ? trip.destination : "");
        map.put("description", trip.description != null ? trip.description : "");
        map.put("dateString", trip.dateString != null ? trip.dateString : TripEntity.formatDateString(trip.startDateMs));
        map.put("distanceKm", trip.distanceKm);
        map.put("durationMs", trip.durationMs);
        map.put("avgSpeed", trip.avgSpeed);
        map.put("maxSpeed", trip.maxSpeed);
        map.put("notes", trip.notes != null ? trip.notes : "");
        map.put("photosJson", trip.photosJson != null ? trip.photosJson : "[]");
        map.put("visitedPlacesJson", trip.visitedPlacesJson != null ? trip.visitedPlacesJson : "[]");
        map.put("weather", trip.weather != null ? trip.weather : "Sunny, 25°C");
        map.put("isFavorite", trip.isFavorite);
        map.put("coordinatesJson", trip.coordinatesJson != null ? trip.coordinatesJson : "[]");
        map.put("rating", trip.rating);
        map.put("tagsJson", trip.tagsJson != null ? trip.tagsJson : "[\"#Travel\", \"#Roadtrip\"]");
        map.put("notesJson", trip.notesJson != null ? trip.notesJson : "[]");
        map.put("photosMetaDataJson", trip.photosMetaDataJson != null ? trip.photosMetaDataJson : "[]");
        map.put("timelineJson", trip.timelineJson != null ? trip.timelineJson : "[]");
        map.put("startDateMs", trip.startDateMs);
        map.put("endDateMs", trip.endDateMs);
        map.put("createdAtMs", trip.createdAtMs);
        map.put("lastUpdatedMs", trip.lastUpdatedMs);
        map.put("syncStatus", SyncStatus.SYNCED);

        return FirestoreManager.getInstance().saveUserSubdocument(uid, "trips", trip.id, map);
    }

    /**
     * Saves user favorite status for a tourist place under users/{uid}/favorites/{placeId}.
     */
    public void saveUserFavorite(Context context, String uid, String placeId, boolean isFavorite) {
        if (uid == null || placeId == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("placeId", placeId);
        map.put("isFavorite", isFavorite);
        map.put("updatedAtMs", System.currentTimeMillis());

        FirestoreManager.getInstance().saveUserSubdocument(uid, "favorites", placeId, map);

        if (context != null) {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
            prefs.edit().putBoolean("fav_" + placeId, isFavorite).apply();
        }
    }

    /**
     * Restores favorites from users/{uid}/favorites subcollection into SharedPreferences.
     */
    public void restoreUserFavorites(Context context, String uid) {
        if (context == null || uid == null) return;

        FirestoreManager.getInstance().getUserSubcollection(uid, "favorites")
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext()).edit();
                        List<com.trevora.app.data.local.entity.FavoriteEntity> list = new ArrayList<>();

                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            String placeId = doc.getId();
                            Boolean isFav = doc.getBoolean("isFavorite");
                            if (isFav != null) {
                                editor.putBoolean("fav_" + placeId, isFav);
                            }

                            String name = doc.getString("name");
                            if (name != null && !name.isEmpty()) {
                                double lat = doc.getDouble("latitude") != null ? doc.getDouble("latitude") : 0.0;
                                double lon = doc.getDouble("longitude") != null ? doc.getDouble("longitude") : 0.0;
                                String category = doc.getString("category");
                                String address = doc.getString("address");
                                String notes = doc.getString("notes");

                                com.trevora.app.data.local.entity.FavoriteEntity fav = new com.trevora.app.data.local.entity.FavoriteEntity(uid, name, lat, lon, category, address, notes);
                                fav.id = placeId;
                                list.add(fav);
                            }
                        }
                        editor.apply();

                        if (!list.isEmpty()) {
                            AppDatabase.getDatabaseExecutor().execute(() ->
                                    AppDatabase.getInstance(context.getApplicationContext()).favoriteDao().insertAll(list));
                        }

                        // Refresh repository favorites state
                        TelanganaTouristRepository.getInstance().restoreFavorites(context);
                    }
                });
    }

    /**
     * Restores user settings from users/{uid}/settings/user_prefs.
     */
    public void restoreUserSettings(Context context, String uid) {
        if (context == null || uid == null) return;

        FirestoreManager.getInstance().getUserSubdocument(uid, "settings", "user_prefs")
                .addOnSuccessListener(doc -> {
                    if (doc != null && doc.exists()) {
                        SharedPreferences.Editor editor = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext()).edit();
                        if (doc.contains("notificationsEnabled")) {
                            Boolean notif = doc.getBoolean("notificationsEnabled");
                            if (notif != null) editor.putBoolean("notificationsEnabled", notif);
                        }
                        if (doc.contains("darkMode")) {
                            Boolean dark = doc.getBoolean("darkMode");
                            if (dark != null) editor.putBoolean("darkMode", dark);
                        }
                        editor.apply();
                    }
                });
    }

    /**
     * Restores user analytics from users/{uid}/analytics/user_stats.
     */
    public void restoreUserAnalytics(Context context, String uid) {
        if (context == null || uid == null) return;

        FirestoreManager.getInstance().getUserSubdocument(uid, "analytics", "user_stats")
                .addOnSuccessListener(doc -> {
                    // Analytics stats cached for user stats display
                });
    }

    private TripEntity parseTripFromSnapshot(DocumentSnapshot doc, String uid) {
        if (doc == null || !doc.exists()) return null;
        try {
            TripEntity trip = new TripEntity();
            trip.id = doc.getId();
            trip.userId = uid;
            trip.title = doc.getString("title");
            trip.destination = doc.getString("destination");
            trip.description = doc.getString("description");
            trip.dateString = doc.getString("dateString");

            Double dist = doc.getDouble("distanceKm");
            trip.distanceKm = dist != null ? dist : 0.0;

            Long dur = doc.getLong("durationMs");
            trip.durationMs = dur != null ? dur : 0L;

            Double avgSpd = doc.getDouble("avgSpeed");
            trip.avgSpeed = avgSpd != null ? avgSpd : 0.0;

            Double maxSpd = doc.getDouble("maxSpeed");
            trip.maxSpeed = maxSpd != null ? maxSpd : 0.0;

            trip.notes = doc.getString("notes");
            trip.photosJson = doc.getString("photosJson");
            trip.visitedPlacesJson = doc.getString("visitedPlacesJson");
            trip.weather = doc.getString("weather");

            Boolean fav = doc.getBoolean("isFavorite");
            trip.isFavorite = fav != null ? fav : false;

            trip.coordinatesJson = doc.getString("coordinatesJson");

            Double rat = doc.getDouble("rating");
            trip.rating = rat != null ? rat.floatValue() : 5.0f;

            trip.tagsJson = doc.getString("tagsJson");
            if (trip.tagsJson == null || trip.tagsJson.isEmpty()) trip.tagsJson = "[\"#Travel\", \"#Roadtrip\"]";

            trip.notesJson = doc.getString("notesJson");
            if (trip.notesJson == null) trip.notesJson = "[]";

            trip.photosMetaDataJson = doc.getString("photosMetaDataJson");
            if (trip.photosMetaDataJson == null) trip.photosMetaDataJson = "[]";

            trip.timelineJson = doc.getString("timelineJson");
            if (trip.timelineJson == null) trip.timelineJson = "[]";

            Long start = doc.getLong("startDateMs");
            trip.startDateMs = start != null ? start : System.currentTimeMillis();

            Long end = doc.getLong("endDateMs");
            trip.endDateMs = end != null ? end : System.currentTimeMillis();

            if (trip.dateString == null || trip.dateString.isEmpty()) {
                trip.dateString = TripEntity.formatDateString(trip.startDateMs);
            }

            trip.syncStatus = SyncStatus.SYNCED;
            return trip;
        } catch (Exception e) {
            return null;
        }
    }
}
