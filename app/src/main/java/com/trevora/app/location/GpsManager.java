package com.trevora.app.location;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.Priority;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Centralized GPS and Location Manager supporting Android 10 through Android 15.
 * Handles GPS enable state checking, Material Design Location Required dialog,
 * battery optimization, runtime permissions, and auto-reconnection after GPS signal loss.
 */
public class GpsManager {

    public interface GpsStatusListener {
        void onGpsEnabled();
        void onGpsDisabled();
    }

    public interface GpsStateReceiverListener {
        void onGpsRestored();
        void onGpsLost();
    }

    /**
     * Checks if GPS provider is enabled on the device.
     */
    public static boolean isGpsEnabled(Context context) {
        if (context == null) return false;
        LocationManager locationManager = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) return false;

        boolean gpsEnabled = false;
        boolean networkEnabled = false;

        try {
            gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception ignored) {}

        try {
            networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception ignored) {}

        return gpsEnabled || networkEnabled;
    }

    /**
     * Verifies if GPS is enabled. If disabled, displays the required Material Design dialog:
     * Title: Location Required
     * Message: Enable Location Services to access maps, record trips and discover tourist places.
     * Buttons: Enable Location / Later
     */
    public static void checkGpsOrPrompt(Activity activity, GpsStatusListener listener) {
        if (activity == null || activity.isFinishing()) return;

        if (isGpsEnabled(activity)) {
            if (listener != null) {
                listener.onGpsEnabled();
            }
        } else {
            showLocationRequiredDialog(activity, listener);
        }
    }

    /**
     * Displays the modern Material Design "Location Required" dialog.
     */
    public static void showLocationRequiredDialog(Activity activity, GpsStatusListener listener) {
        if (activity == null || activity.isFinishing()) return;

        new MaterialAlertDialogBuilder(activity)
                .setTitle("Location Required")
                .setMessage("Enable Location Services to access maps, record trips and discover tourist places.")
                .setCancelable(false)
                .setPositiveButton("Enable Location", (dialog, which) -> {
                    dialog.dismiss();
                    Intent intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                    activity.startActivity(intent);
                    if (listener != null) listener.onGpsDisabled();
                })
                .setNegativeButton("Later", (dialog, which) -> {
                    dialog.dismiss();
                    if (listener != null) listener.onGpsDisabled();
                })
                .show();
    }

    /**
     * Verifies whether FINE or COARSE location permissions are granted.
     */
    public static boolean hasLocationPermission(Context context) {
        if (context == null) return false;
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Requests necessary location and notification permissions for Android 10 through Android 15.
     */
    public static void requestLocationPermissions(Activity activity, int requestCode) {
        if (activity == null) return;

        List<String> permissions = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }

        // Android 13+ (API 33+) Notification Permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS);
            }
        }

        if (!permissions.isEmpty()) {
            ActivityCompat.requestPermissions(activity, permissions.toArray(new String[0]), requestCode);
        }
    }

    /**
     * Creates a battery-optimized LocationRequest.
     * High accuracy mode when actively tracking; Balanced power mode when idle/previewing map.
     */
    public static LocationRequest createBatteryOptimizedRequest(boolean isTrackingActive) {
        if (isTrackingActive) {
            return new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                    .setMinUpdateIntervalMillis(2000L)
                    .setMinUpdateDistanceMeters(5f)
                    .setWaitForAccurateLocation(false)
                    .build();
        } else {
            return new LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10000L)
                    .setMinUpdateIntervalMillis(5000L)
                    .setMinUpdateDistanceMeters(15f)
                    .setWaitForAccurateLocation(false)
                    .build();
        }
    }

    /**
     * Creates and returns a BroadcastReceiver for monitoring GPS signal status changes (loss and restoration).
     */
    public static BroadcastReceiver createGpsStateReceiver(Context context, GpsStateReceiverListener listener) {
        return new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (LocationManager.PROVIDERS_CHANGED_ACTION.equals(intent.getAction())) {
                    if (isGpsEnabled(ctx)) {
                        if (listener != null) listener.onGpsRestored();
                    } else {
                        if (listener != null) listener.onGpsLost();
                    }
                }
            }
        };
    }

    public static IntentFilter getGpsIntentFilter() {
        return new IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION);
    }
}
