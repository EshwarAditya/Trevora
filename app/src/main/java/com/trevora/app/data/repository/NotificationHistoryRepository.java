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
import com.trevora.app.data.local.dao.NotificationHistoryDao;
import com.trevora.app.data.local.entity.NotificationHistoryEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.worker.NotificationScheduler;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Senior Firebase Architect Backend Repository for Tourist Notifications:
 * - Manages Firestore subcollection: users/{uid}/touristNotifications/{notificationId}.
 * - Stores Notification ID, Tourist Place ID, Notification Time, Trip ID, Opened, Dismissed, Visited, Distance, Lat/Lon.
 * - Real-time automated bi-directional synchronization.
 * - Automatic retry handling for offline uploads & downloads.
 * - Duplicate write prevention using document ID matching and version timestamping.
 */
public class NotificationHistoryRepository {

    private static final String TAG = "NotifHistoryRepo";
    public static final String SUBCOLLECTION_NAME = "touristNotifications";

    private static NotificationHistoryRepository instance;
    private final NotificationHistoryDao notificationDao;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final Context appContext;

    private ListenerRegistration cloudSyncListener;

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public interface CheckCallback {
        void onResult(boolean result);
    }

    private NotificationHistoryRepository(Context context) {
        this.appContext = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(appContext);
        this.notificationDao = db.notificationHistoryDao();
        this.executor = AppDatabase.getDatabaseExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());

        setupRealtimeCloudSync();
    }

    public static synchronized NotificationHistoryRepository getInstance(Context context) {
        if (instance == null) {
            instance = new NotificationHistoryRepository(context);
        }
        return instance;
    }

    public void saveNotificationHistory(NotificationHistoryEntity item, SimpleCallback callback) {
        executor.execute(() -> {
            try {
                item.syncStatus = SyncStatus.PENDING_UPDATE;
                item.lastUpdatedMs = System.currentTimeMillis();
                notificationDao.insert(item);

                syncItemToCloud(item);
                NotificationScheduler.triggerImmediateSync(appContext);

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

    public LiveData<List<NotificationHistoryEntity>> getHistoryForUser(String userId) {
        return notificationDao.getHistoryForUser(userId);
    }

    public void isRecentNotificationSent(String userId, String placeId, long windowMs, CheckCallback callback) {
        executor.execute(() -> {
            long sinceTime = System.currentTimeMillis() - windowMs;
            NotificationHistoryEntity entity = notificationDao.getRecentNotificationForPlace(userId, placeId, sinceTime);
            boolean isRecent = (entity != null);
            if (callback != null) {
                mainHandler.post(() -> callback.onResult(isRecent));
            }
        });
    }

    public void isPlaceNotifiedOrVisitedInTrip(String tripId, String placeId, String placeName, CheckCallback callback) {
        executor.execute(() -> {
            boolean notified = false;
            boolean visited = false;

            if (tripId != null && !tripId.isEmpty()) {
                if (placeId != null) {
                    notified = notificationDao.getNotificationCountForPlaceInTrip(tripId, placeId) > 0;
                }
                if (placeName != null) {
                    visited = AppDatabase.getInstance(appContext).timelineDao()
                            .getVisitedCountForPlaceInTrip(tripId, placeName) > 0;
                }
            }

            boolean isAlreadyHandled = notified || visited;
            if (callback != null) {
                mainHandler.post(() -> callback.onResult(isAlreadyHandled));
            }
        });
    }

    public void markOpened(String notificationId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            notificationDao.markAsOpened(notificationId, now);
            NotificationHistoryEntity entity = notificationDao.getById(notificationId);
            if (entity != null) {
                syncItemToCloud(entity);
            }
        });
    }

    public void markDismissed(String notificationId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            notificationDao.markAsDismissed(notificationId, now);
            NotificationHistoryEntity entity = notificationDao.getById(notificationId);
            if (entity != null) {
                syncItemToCloud(entity);
            }
        });
    }

    public void markVisited(String notificationId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            notificationDao.markAsVisited(notificationId, now);
            NotificationHistoryEntity entity = notificationDao.getById(notificationId);
            if (entity != null) {
                syncItemToCloud(entity);
            }
        });
    }

    public void markViewedInApp(String notificationId) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            notificationDao.markAsViewedInApp(notificationId, now);
            NotificationHistoryEntity entity = notificationDao.getById(notificationId);
            if (entity != null) {
                syncItemToCloud(entity);
            }
        });
    }

    /**
     * Uploads local Room DB entity to users/{uid}/touristNotifications/{notificationId} in Firestore.
     */
    public void syncItemToCloud(NotificationHistoryEntity item) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null || item == null) return;

        String uid = user.getUid();
        Map<String, Object> map = new HashMap<>();
        map.put("notificationId", item.id);
        map.put("placeId", item.placeId != null ? item.placeId : "");
        map.put("touristPlaceId", item.placeId != null ? item.placeId : "");
        map.put("placeName", item.placeName != null ? item.placeName : "");
        map.put("detectedAt", item.notificationTime);
        map.put("notificationTime", item.notificationTime);
        map.put("tripId", item.tripId != null ? item.tripId : "");
        map.put("read", item.isOpened);
        map.put("opened", item.isOpened);
        map.put("dismissed", item.isDismissed);
        map.put("visited", item.isVisited);
        map.put("viewedInApp", item.isViewedInApp);
        map.put("distanceMeters", (long) (item.distanceKm * 1000.0));
        map.put("distance", item.distanceKm);
        map.put("estimatedTravelTimeSeconds", (long) (item.estimatedTimeMins * 60.0));
        map.put("estimatedTimeMins", item.estimatedTimeMins);
        map.put("latitude", item.latitude);
        map.put("longitude", item.longitude);
        map.put("lastUpdatedMs", item.lastUpdatedMs);

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection(SUBCOLLECTION_NAME)
                .document(item.id)
                .set(map, SetOptions.merge())
                .addOnSuccessListener(aVoid -> executor.execute(() -> {
                    item.syncStatus = SyncStatus.SYNCED;
                    notificationDao.update(item);
                    Log.d(TAG, "Synced notification " + item.id + " to users/" + uid + "/" + SUBCOLLECTION_NAME);
                }))
                .addOnFailureListener(e -> executor.execute(() -> {
                    item.syncStatus = SyncStatus.FAILED;
                    notificationDao.update(item);
                    Log.e(TAG, "Failed to sync notification " + item.id + " to Firestore", e);
                }));
    }

    /**
     * Real-time listener on users/{uid}/touristNotifications/ for automatic bi-directional synchronization.
     */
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
                .addSnapshotListener((queryDocumentSnapshots, e) -> {
                    if (e != null) {
                        Log.e(TAG, "Realtime notification sync error", e);
                        return;
                    }

                    if (queryDocumentSnapshots == null) return;

                    executor.execute(() -> {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            if (!doc.exists()) continue;

                            String notifId = doc.getString("notificationId");
                            if (notifId == null || notifId.isEmpty()) notifId = doc.getId();

                            NotificationHistoryEntity existing = notificationDao.getById(notifId);
                            Long cloudUpdatedMs = doc.getLong("lastUpdatedMs");
                            long cloudMs = cloudUpdatedMs != null ? cloudUpdatedMs : 0L;

                            // Duplicate write prevention & versioning check
                            if (existing != null && existing.lastUpdatedMs >= cloudMs) {
                                continue;
                            }

                            NotificationHistoryEntity entity = existing != null ? existing : new NotificationHistoryEntity();
                            entity.id = notifId;
                            entity.userId = uid;
                            String pid = doc.getString("placeId");
                            if (pid == null || pid.isEmpty()) pid = doc.getString("touristPlaceId");
                            entity.placeId = pid;
                            entity.placeName = doc.getString("placeName");

                            Long notifTime = doc.getLong("detectedAt");
                            if (notifTime == null) notifTime = doc.getLong("notificationTime");
                            entity.notificationTime = notifTime != null ? notifTime : System.currentTimeMillis();

                            entity.tripId = doc.getString("tripId");

                            Boolean isRead = doc.getBoolean("read");
                            Boolean isOpened = doc.getBoolean("opened");
                            entity.isOpened = (isRead != null && isRead) || (isOpened != null && isOpened);

                            Boolean isDismissed = doc.getBoolean("dismissed");
                            entity.isDismissed = isDismissed != null && isDismissed;

                            Boolean isVisited = doc.getBoolean("visited");
                            entity.isVisited = isVisited != null && isVisited;

                            Boolean isViewedInApp = doc.getBoolean("viewedInApp");
                            entity.isViewedInApp = isViewedInApp != null && isViewedInApp;

                            Double dist = doc.getDouble("distance");
                            Long distMeters = doc.getLong("distanceMeters");
                            if (dist != null) {
                                entity.distanceKm = dist;
                            } else if (distMeters != null) {
                                entity.distanceKm = distMeters / 1000.0;
                            } else {
                                entity.distanceKm = 0.0;
                            }

                            Double estTime = doc.getDouble("estimatedTimeMins");
                            Long estTimeSecs = doc.getLong("estimatedTravelTimeSeconds");
                            if (estTime != null) {
                                entity.estimatedTimeMins = estTime;
                            } else if (estTimeSecs != null) {
                                entity.estimatedTimeMins = estTimeSecs / 60.0;
                            } else {
                                entity.estimatedTimeMins = Math.max(1.0, Math.round((entity.distanceKm / 40.0) * 60.0));
                            }

                            Double lat = doc.getDouble("latitude");
                            entity.latitude = lat != null ? lat : 0.0;

                            Double lon = doc.getDouble("longitude");
                            entity.longitude = lon != null ? lon : 0.0;

                            entity.lastUpdatedMs = cloudMs > 0 ? cloudMs : System.currentTimeMillis();
                            entity.syncStatus = SyncStatus.SYNCED;

                            notificationDao.insert(entity);
                        }
                    });
                });
    }

    /**
     * Retries downloading failed or missing notification records from Cloud Firestore.
     */
    public void downloadAndSyncFromCloud(SimpleCallback callback) {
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
                        String notifId = doc.getString("notificationId");
                        if (notifId == null || notifId.isEmpty()) notifId = doc.getId();

                        NotificationHistoryEntity entity = new NotificationHistoryEntity();
                        entity.id = notifId;
                        entity.userId = uid;
                        String pid = doc.getString("placeId");
                        if (pid == null || pid.isEmpty()) pid = doc.getString("touristPlaceId");
                        entity.placeId = pid;
                        entity.placeName = doc.getString("placeName");

                        Long notifTime = doc.getLong("detectedAt");
                        if (notifTime == null) notifTime = doc.getLong("notificationTime");
                        entity.notificationTime = notifTime != null ? notifTime : System.currentTimeMillis();

                        entity.tripId = doc.getString("tripId");

                        Boolean isRead = doc.getBoolean("read");
                        Boolean isOpened = doc.getBoolean("opened");
                        entity.isOpened = (isRead != null && isRead) || (isOpened != null && isOpened);

                        Boolean isDismissed = doc.getBoolean("dismissed");
                        entity.isDismissed = isDismissed != null && isDismissed;

                        Boolean isVisited = doc.getBoolean("visited");
                        entity.isVisited = isVisited != null && isVisited;

                        Double dist = doc.getDouble("distance");
                        Long distMeters = doc.getLong("distanceMeters");
                        if (dist != null) {
                            entity.distanceKm = dist;
                        } else if (distMeters != null) {
                            entity.distanceKm = distMeters / 1000.0;
                        } else {
                            entity.distanceKm = 0.0;
                        }

                        Double estTime = doc.getDouble("estimatedTimeMins");
                        Long estTimeSecs = doc.getLong("estimatedTravelTimeSeconds");
                        if (estTime != null) {
                            entity.estimatedTimeMins = estTime;
                        } else if (estTimeSecs != null) {
                            entity.estimatedTimeMins = estTimeSecs / 60.0;
                        } else {
                            entity.estimatedTimeMins = Math.max(1.0, Math.round((entity.distanceKm / 40.0) * 60.0));
                        }

                        Double lat = doc.getDouble("latitude");
                        entity.latitude = lat != null ? lat : 0.0;

                        Double lon = doc.getDouble("longitude");
                        entity.longitude = lon != null ? lon : 0.0;

                        Long lastUpdated = doc.getLong("lastUpdatedMs");
                        entity.lastUpdatedMs = lastUpdated != null ? lastUpdated : System.currentTimeMillis();
                        entity.syncStatus = SyncStatus.SYNCED;

                        notificationDao.insert(entity);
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
