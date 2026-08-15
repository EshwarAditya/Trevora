package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.SosAlertDao;
import com.trevora.app.data.local.entity.SosAlertEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.firebase.FirestoreManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository handling Room DB caching and Firestore cloud sync for Emergency SOS Alerts
 * under users/{uid}/sosHistory/{sosId}.
 */
public class SosRepository {

    private static volatile SosRepository instance;
    private final SosAlertDao sosAlertDao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private SosRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
        this.sosAlertDao = db.sosAlertDao();
    }

    public static SosRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (SosRepository.class) {
                if (instance == null) {
                    instance = new SosRepository(context);
                }
            }
        }
        return instance;
    }

    public void saveSosAlert(SosAlertEntity sosAlert, SimpleCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user != null) sosAlert.userId = user.getUid();

                sosAlertDao.insert(sosAlert);
                syncSosToFirestore(sosAlert);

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

    public void getSosHistory(String userId, Callback<List<SosAlertEntity>> callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<SosAlertEntity> list = sosAlertDao.getAllByUser(userId);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(list));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    private void syncSosToFirestore(SosAlertEntity alert) {
        if (alert == null || alert.userId == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", alert.id);
        map.put("userId", alert.userId);
        map.put("timestampMs", alert.timestampMs);
        map.put("dateString", alert.dateString != null ? alert.dateString : "");
        map.put("latitude", alert.latitude);
        map.put("longitude", alert.longitude);
        map.put("address", alert.address != null ? alert.address : "");
        map.put("osmUrl", alert.osmUrl != null ? alert.osmUrl : "");
        map.put("batteryLevel", alert.batteryLevel);
        map.put("networkType", alert.networkType != null ? alert.networkType : "");
        map.put("tripName", alert.tripName != null ? alert.tripName : "");
        map.put("contactsSent", alert.contactsSent != null ? alert.contactsSent : "");
        map.put("status", alert.status != null ? alert.status : "SENT");
        map.put("lastUpdatedMs", alert.lastUpdatedMs);

        FirestoreManager.getInstance().saveUserSubdocument(alert.userId, "sosHistory", alert.id, map)
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() ->
                        sosAlertDao.updateSyncStatus(alert.id, SyncStatus.SYNCED)));
    }
}
