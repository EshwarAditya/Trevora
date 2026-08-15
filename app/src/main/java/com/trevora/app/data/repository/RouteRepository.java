package com.trevora.app.data.repository;

import android.content.Context;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.RouteDao;
import com.trevora.app.data.local.entity.RouteEntity;
import com.trevora.app.data.local.entity.SyncStatus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository managing recorded GPS polylines and route calculation records (RouteEntity).
 * Handles Room database CRUD operations, deduplication, and Firebase Firestore synchronization.
 */
public class RouteRepository {

    private static final String TAG = "RouteRepository";
    private static RouteRepository instance;

    private final RouteDao routeDao;
    private final FirebaseFirestore firestore;
    private final ExecutorService executor;

    public static synchronized RouteRepository getInstance(Context context) {
        if (instance == null) {
            instance = new RouteRepository(context.getApplicationContext());
        }
        return instance;
    }

    private RouteRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context);
        this.routeDao = db.routeDao();
        this.firestore = FirebaseFirestore.getInstance();
        this.executor = Executors.newSingleThreadExecutor();
    }

    public interface RouteCallback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public void saveRoute(RouteEntity route, RouteCallback<Void> callback) {
        if (route == null) return;
        executor.execute(() -> {
            try {
                route.lastUpdatedMs = System.currentTimeMillis();
                route.syncStatus = SyncStatus.PENDING_UPDATE;
                routeDao.insert(route);
                syncRouteToFirestore(route);
                if (callback != null) callback.onSuccess(null);
            } catch (Exception e) {
                Log.e(TAG, "Error saving route", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void getRouteById(String id, RouteCallback<RouteEntity> callback) {
        executor.execute(() -> {
            try {
                RouteEntity route = routeDao.getById(id);
                if (callback != null) callback.onSuccess(route);
            } catch (Exception e) {
                Log.e(TAG, "Error fetching route by ID", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void getAllRoutesForUser(String userId, RouteCallback<List<RouteEntity>> callback) {
        executor.execute(() -> {
            try {
                List<RouteEntity> routes = routeDao.getAllByUser(userId);
                if (callback != null) callback.onSuccess(routes);
            } catch (Exception e) {
                Log.e(TAG, "Error fetching routes for user", e);
                if (callback != null) callback.onError(e);
            }
        });
    }

    public void syncPendingRoutes() {
        executor.execute(() -> {
            try {
                List<RouteEntity> pending = routeDao.getPendingSync();
                if (pending != null) {
                    for (RouteEntity route : pending) {
                        syncRouteToFirestore(route);
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error syncing pending routes", e);
            }
        });
    }

    private void syncRouteToFirestore(RouteEntity route) {
        if (firestore == null || route == null) return;

        com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : (route.userId != null ? route.userId : "anonymous");
        if ("anonymous".equals(uid)) return;

        Map<String, Object> data = new HashMap<>();
        data.put("id", route.id);
        data.put("userId", uid);
        data.put("tripId", route.tripId != null ? route.tripId : "");
        data.put("name", route.name != null ? route.name : "");
        data.put("distanceKm", route.distanceKm);
        data.put("durationMs", route.durationMs);
        data.put("coordinatesJson", route.coordinatesJson != null ? route.coordinatesJson : "[]");
        data.put("recordedAtMs", route.recordedAtMs);
        data.put("lastUpdatedMs", System.currentTimeMillis());

        firestore.collection("users")
                .document(uid)
                .collection("routes")
                .document(route.id)
                .set(data, SetOptions.merge())
                .addOnSuccessListener(aVoid -> executor.execute(() -> routeDao.updateSyncStatus(route.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Firestore route sync deferred", e));
    }
}
