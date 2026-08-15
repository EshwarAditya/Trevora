package com.trevora.app.worker;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.util.concurrent.TimeUnit;

/**
 * WorkManager Scheduler for periodic health checks of NearbyTouristService.
 */
public class NearbyTouristScheduler {

    private static final String WORK_NAME = "nearby_tourist_monitoring_work";

    public static void schedulePeriodicMonitoring(Context context) {
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                NearbyTouristWorker.class, 15, TimeUnit.MINUTES)
                .build();

        WorkManager.getInstance(context.getApplicationContext())
                .enqueueUniquePeriodicWork(
                        WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request
                );
    }
}
