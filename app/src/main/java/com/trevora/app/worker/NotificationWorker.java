package com.trevora.app.worker;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.NotificationHistoryDao;
import com.trevora.app.data.local.entity.NotificationHistoryEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.repository.NotificationHistoryRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

/**
 * Background WorkManager worker responsible for syncing pending Notification History logs
 * from local Room DB to Cloud Firestore (users/{uid}/notifications/{id}).
 */
public class NotificationWorker extends Worker {

    private static final String TAG = "NotificationWorker";

    public NotificationWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Log.d(TAG, "No active user logged in. Skipping notification sync.");
            return Result.success();
        }

        String uid = currentUser.getUid();
        NotificationHistoryDao dao = AppDatabase.getInstance(getApplicationContext()).notificationHistoryDao();
        List<NotificationHistoryEntity> pendingList = dao.getPendingSyncNotifications(SyncStatus.PENDING_UPDATE);

        if (pendingList == null || pendingList.isEmpty()) {
            Log.d(TAG, "No pending notification records to sync.");
            return Result.success();
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        boolean hasFailures = false;

        for (NotificationHistoryEntity item : pendingList) {
            Map<String, Object> map = new HashMap<>();
            map.put("notificationId", item.id);
            map.put("touristPlaceId", item.placeId != null ? item.placeId : "");
            map.put("placeName", item.placeName != null ? item.placeName : "");
            map.put("notificationTime", item.notificationTime);
            map.put("tripId", item.tripId != null ? item.tripId : "");
            map.put("opened", item.isOpened);
            map.put("dismissed", item.isDismissed);
            map.put("visited", item.isVisited);
            map.put("distance", item.distanceKm);
            map.put("latitude", item.latitude);
            map.put("longitude", item.longitude);
            map.put("lastUpdatedMs", item.lastUpdatedMs);

            try {
                Tasks.await(db.collection("users")
                        .document(uid)
                        .collection(NotificationHistoryRepository.SUBCOLLECTION_NAME)
                        .document(item.id)
                        .set(map, SetOptions.merge()));

                item.syncStatus = SyncStatus.SYNCED;
                dao.update(item);
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Failed to sync notification item: " + item.id, e);
                item.syncStatus = SyncStatus.FAILED;
                dao.update(item);
                hasFailures = true;
            }
        }

        return hasFailures ? Result.retry() : Result.success();
    }
}
