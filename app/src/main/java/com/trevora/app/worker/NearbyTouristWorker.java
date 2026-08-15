package com.trevora.app.worker;

import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.os.PowerManager;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.trevora.app.location.LocationRepository;
import com.trevora.app.location.NearbyTouristService;
import com.trevora.app.location.TouristProximityDetector;

/**
 * Periodic WorkManager Worker checking service health and starting NearbyTouristService
 * if Proximity Alerts or Trip Recording are active and conditions are met.
 */
public class NearbyTouristWorker extends Worker {

    private static final String TAG = "NearbyTouristWorker";

    public NearbyTouristWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();

        boolean isTracking = LocationRepository.getInstance().isTracking();
        boolean isAlertsEnabled = TouristProximityDetector.isProximityAlertsEnabled(context);

        if (!isTracking && !isAlertsEnabled) {
            return Result.success();
        }

        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        boolean isGpsEnabled = locationManager != null && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        if (!isGpsEnabled) {
            return Result.success();
        }

        PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        boolean isPowerSave = powerManager != null && powerManager.isPowerSaveMode();
        if (isPowerSave) {
            return Result.success();
        }

        // Restart service if required
        try {
            Intent serviceIntent = new Intent(context, NearbyTouristService.class);
            serviceIntent.setAction(NearbyTouristService.ACTION_START_SERVICE);
            ContextCompat.startForegroundService(context, serviceIntent);
            Log.d(TAG, "NearbyTouristWorker ensured NearbyTouristService is running.");
        } catch (Exception e) {
            Log.e(TAG, "Failed to start NearbyTouristService from Worker", e);
        }

        return Result.success();
    }
}
