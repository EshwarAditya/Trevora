package com.trevora.app.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.LocationManager;
import android.os.PowerManager;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.trevora.app.location.NearbyTouristService;
import com.trevora.app.location.TouristProximityDetector;
import com.trevora.app.worker.NearbyTouristScheduler;

/**
 * Boot & Package Update BroadcastReceiver:
 * Automatically restarts NearbyTouristService after device reboot if the user has enabled Tourist Alerts,
 * provided GPS is enabled and Battery Saver is OFF.
 */
public class BootReceiver extends BroadcastReceiver {

    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;

        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Log.d(TAG, "Device boot / update completed. Checking Tourist Alerts configuration.");

            // Always register WorkManager periodic health check on boot
            NearbyTouristScheduler.schedulePeriodicMonitoring(context);

            boolean isAlertsEnabled = TouristProximityDetector.isProximityAlertsEnabled(context);
            if (!isAlertsEnabled) {
                Log.d(TAG, "Tourist Alerts disabled by user. Skipping service start on boot.");
                return;
            }

            LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            boolean isGpsEnabled = locationManager != null && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
            if (!isGpsEnabled) {
                Log.d(TAG, "GPS disabled on boot. Skipping service start.");
                return;
            }

            PowerManager powerManager = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            boolean isPowerSave = powerManager != null && powerManager.isPowerSaveMode();
            if (isPowerSave) {
                Log.d(TAG, "Battery Saver mode active on boot. Skipping service start.");
                return;
            }

            Intent serviceIntent = new Intent(context, NearbyTouristService.class);
            serviceIntent.setAction(NearbyTouristService.ACTION_START_SERVICE);
            try {
                ContextCompat.startForegroundService(context, serviceIntent);
                Log.d(TAG, "NearbyTouristService auto-started after reboot.");
            } catch (Exception e) {
                Log.e(TAG, "Failed to auto-start NearbyTouristService on boot", e);
            }
        }
    }
}
