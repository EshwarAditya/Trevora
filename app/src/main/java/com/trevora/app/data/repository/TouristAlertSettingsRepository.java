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
import com.trevora.app.data.local.dao.TouristAlertSettingsDao;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TouristAlertSettingsEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Senior Developer Repository managing Tourist Alert Settings local Room DB caching
 * and real-time Cloud Firestore bi-directional synchronization (users/{uid}/settings/touristAlertSettings).
 */
public class TouristAlertSettingsRepository {

    private static final String TAG = "TouristSettingsRepo";

    private static TouristAlertSettingsRepository instance;
    private final TouristAlertSettingsDao settingsDao;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private ListenerRegistration cloudListener;

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private TouristAlertSettingsRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
        this.settingsDao = db.touristAlertSettingsDao();
        this.executor = AppDatabase.getDatabaseExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());

        setupRealtimeCloudSync();
    }

    public static synchronized TouristAlertSettingsRepository getInstance(Context context) {
        if (instance == null) {
            instance = new TouristAlertSettingsRepository(context);
        }
        return instance;
    }

    public void saveSettings(TouristAlertSettingsEntity settings, SimpleCallback callback) {
        executor.execute(() -> {
            try {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user != null) settings.userId = user.getUid();

                settings.syncStatus = SyncStatus.PENDING_UPDATE;
                settings.lastUpdatedMs = System.currentTimeMillis();
                settingsDao.insertOrUpdate(settings);

                syncToFirestore(settings);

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

    public LiveData<TouristAlertSettingsEntity> getSettingsLiveData(String userId) {
        return settingsDao.getSettingsForUser(userId);
    }

    public TouristAlertSettingsEntity getSettingsSync(String userId) {
        return settingsDao.getSettingsForUserSync(userId);
    }

    private void syncToFirestore(TouristAlertSettingsEntity settings) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || settings == null) return;

        String uid = user.getUid();
        Map<String, Object> map = new HashMap<>();
        map.put("userId", uid);
        map.put("isProximityAlertsEnabled", settings.isProximityAlertsEnabled);
        map.put("onlyDuringActiveTrips", settings.onlyDuringActiveTrips);
        map.put("radiusKm", settings.radiusKm);
        map.put("soundEnabled", settings.soundEnabled);
        map.put("vibrationEnabled", settings.vibrationEnabled);
        map.put("silentMode", settings.silentMode);
        map.put("favoriteCategoriesJson", settings.favoriteCategoriesJson != null ? settings.favoriteCategoriesJson : "[\"All\"]");
        map.put("minDistanceMeters", settings.minDistanceMeters);
        map.put("maxNotificationsPerTrip", settings.maxNotificationsPerTrip);
        map.put("lastUpdatedMs", settings.lastUpdatedMs);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("settings")
                .document("touristAlertSettings")
                .set(map, SetOptions.merge())
                .addOnSuccessListener(aVoid -> executor.execute(() -> {
                    settings.syncStatus = SyncStatus.SYNCED;
                    settingsDao.update(settings);
                    Log.d(TAG, "Synced tourist alert settings to Firestore for user: " + uid);
                }))
                .addOnFailureListener(e -> executor.execute(() -> {
                    settings.syncStatus = SyncStatus.FAILED;
                    settingsDao.update(settings);
                    Log.e(TAG, "Failed to sync tourist alert settings", e);
                }));
    }

    private void setupRealtimeCloudSync() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        String uid = user.getUid();
        if (cloudListener != null) cloudListener.remove();

        cloudListener = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("settings")
                .document("touristAlertSettings")
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null || snapshot == null || !snapshot.exists()) return;

                    executor.execute(() -> {
                        TouristAlertSettingsEntity local = settingsDao.getSettingsForUserSync(uid);
                        Long cloudUpdated = snapshot.getLong("lastUpdatedMs");
                        long cloudMs = cloudUpdated != null ? cloudUpdated : 0L;

                        if (local != null && local.lastUpdatedMs >= cloudMs) {
                            return; // Local version is newer or identical
                        }

                        TouristAlertSettingsEntity entity = local != null ? local : new TouristAlertSettingsEntity(uid);
                        Boolean alerts = snapshot.getBoolean("isProximityAlertsEnabled");
                        entity.isProximityAlertsEnabled = alerts != null ? alerts : true;

                        Boolean activeTrips = snapshot.getBoolean("onlyDuringActiveTrips");
                        entity.onlyDuringActiveTrips = activeTrips != null && activeTrips;

                        Double radius = snapshot.getDouble("radiusKm");
                        entity.radiusKm = radius != null ? radius : 3.0;

                        Boolean sound = snapshot.getBoolean("soundEnabled");
                        entity.soundEnabled = sound == null || sound;

                        Boolean vibration = snapshot.getBoolean("vibrationEnabled");
                        entity.vibrationEnabled = vibration == null || vibration;

                        Boolean silent = snapshot.getBoolean("silentMode");
                        entity.silentMode = silent != null && silent;

                        String categories = snapshot.getString("favoriteCategoriesJson");
                        entity.favoriteCategoriesJson = categories != null ? categories : "[\"All\"]";

                        Double minDist = snapshot.getDouble("minDistanceMeters");
                        entity.minDistanceMeters = minDist != null ? minDist.floatValue() : 15.0f;

                        Long maxNotifs = snapshot.getLong("maxNotificationsPerTrip");
                        entity.maxNotificationsPerTrip = maxNotifs != null ? maxNotifs.intValue() : -1;

                        entity.lastUpdatedMs = cloudMs > 0 ? cloudMs : System.currentTimeMillis();
                        entity.syncStatus = SyncStatus.SYNCED;

                        settingsDao.insertOrUpdate(entity);
                        Log.d(TAG, "Downloaded & updated tourist alert settings from Firestore");
                    });
                });
    }
}
