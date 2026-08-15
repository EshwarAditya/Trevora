package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.lifecycle.LiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.NearbyAlertDao;
import com.trevora.app.data.local.entity.NearbyAlertEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.model.TouristPlace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Senior Firebase & Room Architecture Repository for Nearby Tourist Alerts:
 * - Manages active nearby alerts in local Room DB (`nearby_alerts` table).
 * - Bi-directionally syncs with Firebase Firestore subcollection `users/{uid}/nearbyAlerts/{alertId}`.
 * - Automatically updates active nearby alert status when user moves into/out of proximity radius.
 * - Provides LiveData for real-time in-app UI updates.
 */
public class NearbyAlertRepository {

    private static final String TAG = "NearbyAlertRepo";
    public static final String SUBCOLLECTION_NAME = "nearbyAlerts";

    private static NearbyAlertRepository instance;
    private final NearbyAlertDao alertDao;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final Context appContext;

    private ListenerRegistration cloudSyncListener;

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private NearbyAlertRepository(Context context) {
        this.appContext = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(appContext);
        this.alertDao = db.nearbyAlertDao();
        this.executor = AppDatabase.getDatabaseExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());

        setupRealtimeCloudSync();
    }

    public static synchronized NearbyAlertRepository getInstance(Context context) {
        if (instance == null) {
            instance = new NearbyAlertRepository(context);
        }
        return instance;
    }

    public LiveData<List<NearbyAlertEntity>> getActiveAlertsForUser(String userId) {
        return alertDao.getActiveAlertsForUser(userId != null ? userId : "anonymous");
    }

    /**
     * Updates active nearby alerts state based on currently detected nearby places within radius.
     * Places within radius are inserted/activated; places previously active but no longer within radius are deactivated.
     */
    public void updateActiveNearbyPlaces(String userId, String tripId, List<TouristPlace> currentNearbyPlaces, Map<String, Double> placeDistances) {
        executor.execute(() -> {
            try {
                String uid = userId != null ? userId : "anonymous";
                long nowMs = System.currentTimeMillis();
                List<String> activePlaceIds = new ArrayList<>();

                if (currentNearbyPlaces != null) {
                    for (TouristPlace place : currentNearbyPlaces) {
                        String placeId = place.getId() != null ? place.getId() : place.getName();
                        activePlaceIds.add(placeId);

                        double distKm = placeDistances != null && placeDistances.containsKey(placeId) ?
                                placeDistances.get(placeId) : 0.0;
                        double estTimeMins = Math.max(1.0, Math.round((distKm / 40.0) * 60.0));

                        NearbyAlertEntity existing = alertDao.getAlertByPlaceId(uid, placeId);
                        if (existing == null) {
                            NearbyAlertEntity alert = new NearbyAlertEntity(
                                    uid,
                                    placeId,
                                    place.getName(),
                                    place.getCategory() != null ? place.getCategory() : "Attraction",
                                    distKm,
                                    estTimeMins,
                                    place.getLatitude(),
                                    place.getLongitude(),
                                    place.getImageUrl() != null ? place.getImageUrl() : place.getThumbnailUrl(),
                                    place.getRating(),
                                    place.getOpeningHours() != null ? place.getOpeningHours() : "09:00 AM - 05:30 PM",
                                    tripId
                            );
                            alertDao.insert(alert);
                            syncAlertToCloud(alert);
                        } else {
                            existing.distanceKm = distKm;
                            existing.estimatedTimeMins = estTimeMins;
                            existing.isActive = true;
                            existing.tripId = tripId;
                            existing.lastUpdatedMs = nowMs;
                            existing.syncStatus = SyncStatus.PENDING_UPDATE;
                            alertDao.update(existing);
                            syncAlertToCloud(existing);
                        }
                    }
                }

                // Deactivate alerts for places no longer within the search radius
                alertDao.deactivateAlertsNotInList(uid, activePlaceIds, nowMs);

            } catch (Exception e) {
                Log.e(TAG, "Error updating active nearby places in repository", e);
            }
        });
    }

    public void dismissAlert(String alertId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            alertDao.dismissAlert(alertId, now);
            NearbyAlertEntity alert = alertDao.getById(alertId);
            if (alert != null) {
                syncAlertToCloud(alert);
            }
        });
    }

    /**
     * Uploads local Room DB NearbyAlertEntity to users/{uid}/nearbyAlerts/{alertId} in Firestore.
     */
    public void syncAlertToCloud(NearbyAlertEntity alert) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || alert == null) return;

        String uid = user.getUid();
        Map<String, Object> map = new HashMap<>();
        map.put("alertId", alert.id);
        map.put("touristPlaceId", alert.placeId != null ? alert.placeId : "");
        map.put("placeName", alert.placeName != null ? alert.placeName : "");
        map.put("category", alert.category != null ? alert.category : "");
        map.put("distanceKm", alert.distanceKm);
        map.put("estimatedTimeMins", alert.estimatedTimeMins);
        map.put("latitude", alert.latitude);
        map.put("longitude", alert.longitude);
        map.put("imageUrl", alert.imageUrl != null ? alert.imageUrl : "");
        map.put("rating", alert.rating);
        map.put("openingHours", alert.openingHours != null ? alert.openingHours : "");
        map.put("tripId", alert.tripId != null ? alert.tripId : "");
        map.put("detectedTimeMs", alert.detectedTimeMs);
        map.put("isActive", alert.isActive);
        map.put("lastUpdatedMs", alert.lastUpdatedMs);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection(SUBCOLLECTION_NAME)
                .document(alert.id)
                .set(map, SetOptions.merge())
                .addOnSuccessListener(aVoid -> executor.execute(() -> {
                    alert.syncStatus = SyncStatus.SYNCED;
                    alertDao.update(alert);
                }))
                .addOnFailureListener(e -> executor.execute(() -> {
                    alert.syncStatus = SyncStatus.FAILED;
                    alertDao.update(alert);
                }));
    }

    public void setupRealtimeCloudSync() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        if (cloudSyncListener != null) {
            cloudSyncListener.remove();
        }

        String uid = user.getUid();
        cloudSyncListener = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection(SUBCOLLECTION_NAME)
                .addSnapshotListener((querySnapshots, e) -> {
                    if (e != null || querySnapshots == null) return;

                    executor.execute(() -> {
                        for (DocumentSnapshot doc : querySnapshots.getDocuments()) {
                            if (!doc.exists()) continue;

                            String alertId = doc.getString("alertId");
                            if (alertId == null || alertId.isEmpty()) alertId = doc.getId();

                            NearbyAlertEntity existing = alertDao.getById(alertId);
                            Long cloudUpdatedMs = doc.getLong("lastUpdatedMs");
                            long cloudMs = cloudUpdatedMs != null ? cloudUpdatedMs : 0L;

                            if (existing != null && existing.lastUpdatedMs >= cloudMs) {
                                continue;
                            }

                            NearbyAlertEntity entity = existing != null ? existing : new NearbyAlertEntity();
                            entity.id = alertId;
                            entity.userId = uid;
                            entity.placeId = doc.getString("touristPlaceId");
                            entity.placeName = doc.getString("placeName");
                            entity.category = doc.getString("category");

                            Double dist = doc.getDouble("distanceKm");
                            entity.distanceKm = dist != null ? dist : 0.0;

                            Double estTime = doc.getDouble("estimatedTimeMins");
                            entity.estimatedTimeMins = estTime != null ? estTime : 0.0;

                            Double lat = doc.getDouble("latitude");
                            entity.latitude = lat != null ? lat : 0.0;

                            Double lon = doc.getDouble("longitude");
                            entity.longitude = lon != null ? lon : 0.0;

                            entity.imageUrl = doc.getString("imageUrl");

                            Double rating = doc.getDouble("rating");
                            entity.rating = rating != null ? rating : 0.0;

                            entity.openingHours = doc.getString("openingHours");
                            entity.tripId = doc.getString("tripId");

                            Long detectedTime = doc.getLong("detectedTimeMs");
                            entity.detectedTimeMs = detectedTime != null ? detectedTime : System.currentTimeMillis();

                            Boolean isActive = doc.getBoolean("isActive");
                            entity.isActive = isActive != null && isActive;

                            entity.lastUpdatedMs = cloudMs > 0 ? cloudMs : System.currentTimeMillis();
                            entity.syncStatus = SyncStatus.SYNCED;

                            alertDao.insert(entity);
                        }
                    });
                });
    }

    public void restoreFromCloud(SimpleCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onError(new Exception("No user logged in"));
            return;
        }

        String uid = user.getUid();
        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection(SUBCOLLECTION_NAME)
                .get()
                .addOnSuccessListener(querySnapshot -> executor.execute(() -> {
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        String alertId = doc.getString("alertId");
                        if (alertId == null || alertId.isEmpty()) alertId = doc.getId();

                        NearbyAlertEntity entity = new NearbyAlertEntity();
                        entity.id = alertId;
                        entity.userId = uid;
                        entity.placeId = doc.getString("touristPlaceId");
                        entity.placeName = doc.getString("placeName");
                        entity.category = doc.getString("category");

                        Double dist = doc.getDouble("distanceKm");
                        entity.distanceKm = dist != null ? dist : 0.0;

                        Double estTime = doc.getDouble("estimatedTimeMins");
                        entity.estimatedTimeMins = estTime != null ? estTime : 0.0;

                        Double lat = doc.getDouble("latitude");
                        entity.latitude = lat != null ? lat : 0.0;

                        Double lon = doc.getDouble("longitude");
                        entity.longitude = lon != null ? lon : 0.0;

                        entity.imageUrl = doc.getString("imageUrl");

                        Double rating = doc.getDouble("rating");
                        entity.rating = rating != null ? rating : 0.0;

                        entity.openingHours = doc.getString("openingHours");
                        entity.tripId = doc.getString("tripId");

                        Long detectedTime = doc.getLong("detectedTimeMs");
                        entity.detectedTimeMs = detectedTime != null ? detectedTime : System.currentTimeMillis();

                        Boolean isActive = doc.getBoolean("isActive");
                        entity.isActive = isActive != null && isActive;

                        Long lastUpdated = doc.getLong("lastUpdatedMs");
                        entity.lastUpdatedMs = lastUpdated != null ? lastUpdated : System.currentTimeMillis();
                        entity.syncStatus = SyncStatus.SYNCED;

                        alertDao.insert(entity);
                    }

                    if (callback != null) {
                        mainHandler.post(callback::onSuccess);
                    }
                }))
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(e));
                    }
                });
    }
}
