package com.trevora.app.data.repository;

import android.content.Context;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.FavoriteDao;
import com.trevora.app.data.local.dao.TimelineDao;
import com.trevora.app.data.local.dao.TripDao;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TripEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository for completed Navigation History, Travel Statistics, Visited Places,
 * and Trip Timeline entries. Handles Room database persistence, duplicate prevention,
 * and Firebase Firestore synchronization.
 */
public class NavigationHistoryRepository {

    private static final String TAG = "NavHistoryRepository";
    private static NavigationHistoryRepository instance;

    private final TripDao tripDao;
    private final FavoriteDao favoriteDao;
    private final TimelineDao timelineDao;
    private final FirebaseFirestore firestore;
    private final ExecutorService executor;

    public static synchronized NavigationHistoryRepository getInstance(Context context) {
        if (instance == null) {
            instance = new NavigationHistoryRepository(context.getApplicationContext());
        }
        return instance;
    }

    private NavigationHistoryRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context);
        this.tripDao = db.tripDao();
        this.favoriteDao = db.favoriteDao();
        this.timelineDao = db.timelineDao();
        this.firestore = FirebaseFirestore.getInstance();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface HistoryCallback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public static class TravelStatistics {
        public int totalTrips;
        public double totalDistanceKm;
        public long totalDurationMs;
        public double maxSpeedKmH;
        public int visitedPlacesCount;
    }

    public void recordCompletedTrip(TripEntity trip, HistoryCallback<Void> callback) {
        if (trip == null) return;
        executor.execute(() -> {
            try {
                trip.lastUpdatedMs = System.currentTimeMillis();
                trip.syncStatus = SyncStatus.PENDING_UPDATE;
                tripDao.insert(trip);
                syncTripToFirestore(trip);
                if (callback != null) callback.onSuccess(null);
            } catch (Exception e) {
                Log.e(TAG, "Error recording completed trip", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void recordVisitedPlace(FavoriteEntity favorite, HistoryCallback<Void> callback) {
        if (favorite == null) return;
        executor.execute(() -> {
            try {
                favorite.lastUpdatedMs = System.currentTimeMillis();
                favorite.syncStatus = SyncStatus.PENDING_UPDATE;
                favoriteDao.insert(favorite);
                syncFavoriteToFirestore(favorite);
                if (callback != null) callback.onSuccess(null);
            } catch (Exception e) {
                Log.e(TAG, "Error recording visited place", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void addTimelineEntry(TimelineEntity timeline, HistoryCallback<Void> callback) {
        if (timeline == null) return;
        executor.execute(() -> {
            try {
                timelineDao.insert(timeline);
                syncTimelineToFirestore(timeline);
                if (callback != null) callback.onSuccess(null);
            } catch (Exception e) {
                Log.e(TAG, "Error adding timeline entry", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void calculateTravelStatistics(String userId, HistoryCallback<TravelStatistics> callback) {
        executor.execute(() -> {
            try {
                List<TripEntity> trips = tripDao.getAllByUser(userId != null ? userId : "current_user");
                List<FavoriteEntity> favorites = favoriteDao.getAllByUser(userId != null ? userId : "current_user");

                TravelStatistics stats = new TravelStatistics();
                if (trips != null) {
                    stats.totalTrips = trips.size();
                    for (TripEntity t : trips) {
                        stats.totalDistanceKm += t.distanceKm;
                        stats.totalDurationMs += t.durationMs;
                        if (t.maxSpeed > stats.maxSpeedKmH) stats.maxSpeedKmH = t.maxSpeed;
                    }
                }
                if (favorites != null) {
                    stats.visitedPlacesCount = favorites.size();
                }

                if (callback != null) callback.onSuccess(stats);
            } catch (Exception e) {
                Log.e(TAG, "Error computing travel statistics", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    private void syncTripToFirestore(TripEntity trip) {
        if (firestore == null || trip == null) return;
        com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        String uid = (trip.userId != null && !"anonymous".equals(trip.userId)) ? trip.userId : (currentUser != null ? currentUser.getUid() : "anonymous");
        if ("anonymous".equals(uid)) return;

        Map<String, Object> data = new HashMap<>();
        data.put("id", trip.id);
        data.put("userId", uid);
        data.put("title", trip.title != null ? trip.title : "");
        data.put("destination", trip.destination != null ? trip.destination : "");
        data.put("distanceKm", trip.distanceKm);
        data.put("durationMs", trip.durationMs);
        data.put("avgSpeed", trip.avgSpeed);
        data.put("maxSpeed", trip.maxSpeed);
        data.put("visitedPlacesJson", trip.visitedPlacesJson != null ? trip.visitedPlacesJson : "[]");
        data.put("lastUpdatedMs", System.currentTimeMillis());

        com.trevora.app.firebase.FirestoreManager.getInstance()
                .saveUserSubdocument(uid, "trips", trip.id, data)
                .addOnSuccessListener(aVoid -> executor.execute(() -> tripDao.updateSyncStatus(trip.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Firestore trip sync deferred", e));
    }

    private void syncFavoriteToFirestore(FavoriteEntity favorite) {
        if (firestore == null || favorite == null) return;
        com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        String uid = (favorite.userId != null && !"anonymous".equals(favorite.userId)) ? favorite.userId : (currentUser != null ? currentUser.getUid() : "anonymous");
        if ("anonymous".equals(uid)) return;

        Map<String, Object> data = new HashMap<>();
        data.put("id", favorite.id);
        data.put("userId", uid);
        data.put("name", favorite.name != null ? favorite.name : "");
        data.put("latitude", favorite.latitude);
        data.put("longitude", favorite.longitude);
        data.put("category", favorite.category != null ? favorite.category : FavoriteEntity.CATEGORY_TOURIST);
        data.put("address", favorite.address != null ? favorite.address : "");
        data.put("lastUpdatedMs", System.currentTimeMillis());

        com.trevora.app.firebase.FirestoreManager.getInstance()
                .saveUserSubdocument(uid, "favorites", favorite.id, data)
                .addOnSuccessListener(aVoid -> executor.execute(() -> favoriteDao.updateSyncStatus(favorite.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Firestore favorite sync deferred", e));
    }

    private void syncTimelineToFirestore(TimelineEntity timeline) {
        if (firestore == null || timeline == null) return;
        com.google.firebase.auth.FirebaseUser currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        String uid = (timeline.userId != null && !"anonymous".equals(timeline.userId)) ? timeline.userId : (currentUser != null ? currentUser.getUid() : "anonymous");
        if ("anonymous".equals(uid)) return;

        Map<String, Object> data = new HashMap<>();
        data.put("id", timeline.id);
        data.put("tripId", timeline.tripId != null ? timeline.tripId : "");
        data.put("userId", uid);
        data.put("title", timeline.title != null ? timeline.title : "");
        data.put("description", timeline.description != null ? timeline.description : "");
        data.put("timestampMs", timeline.timestampMs);

        com.trevora.app.firebase.FirestoreManager.getInstance()
                .saveUserSubdocument(uid, "timeline", timeline.id, data);
    }
}
