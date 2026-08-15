package com.trevora.app.data.sync;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Constraints;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.trevora.app.data.repository.RouteRepository;

/**
 * Android WorkManager Worker that performs background synchronization of
 * pending navigation routes, trips, and visited places when network connection
 * is established.
 */
public class NavigationSyncWorker extends Worker {

    private static final String TAG = "NavigationSyncWorker";
    public static final String WORK_NAME = "navigation_sync_work";

    public NavigationSyncWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Log.i(TAG, "Executing NavigationSyncWorker background sync...");
        try {
            RouteRepository routeRepo = RouteRepository.getInstance(getApplicationContext());
            if (routeRepo != null) {
                routeRepo.syncPendingRoutes();
            }
            return Result.success();
        } catch (Exception e) {
            Log.e(TAG, "NavigationSyncWorker failed", e);
            return Result.retry();
        }
    }

    public static void scheduleSync(Context context) {
        if (context == null) return;
        try {
            Constraints constraints = new Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build();

            OneTimeWorkRequest syncRequest = new OneTimeWorkRequest.Builder(NavigationSyncWorker.class)
                    .setConstraints(constraints)
                    .build();

            WorkManager.getInstance(context).enqueue(syncRequest);
            Log.i(TAG, "Scheduled NavigationSyncWorker task successfully");
        } catch (Exception e) {
            Log.w(TAG, "Could not schedule WorkManager task", e);
        }
    }
}
