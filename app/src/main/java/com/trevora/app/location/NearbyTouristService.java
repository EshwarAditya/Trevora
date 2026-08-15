package com.trevora.app.location;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.trevora.app.ui.map.MapActivity;

import java.util.Locale;

/**
 * Dedicated Foreground Service for continuous Tourist Proximity Alerts:
 * - Runs when Trip Recording is active OR Proximity Alerts are enabled.
 * - Automatically suspends when GPS is disabled or Battery Saver restrictions are active.
 * - Integrates with Fused Location Provider and passes fixes to TouristProximityDetector.
 */
public class NearbyTouristService extends Service {

    private static final String TAG = "NearbyTouristService";

    public static final String CHANNEL_ID = "trevora_nearby_tourist_service_channel";
    public static final int NOTIFICATION_ID = 1003;

    public static final String ACTION_START_SERVICE = "com.trevora.app.ACTION_START_TOURIST_SERVICE";
    public static final String ACTION_STOP_SERVICE  = "com.trevora.app.ACTION_STOP_TOURIST_SERVICE";

    private static NearbyTouristService activeInstance;
    private android.speech.tts.TextToSpeech textToSpeech;
    private boolean isTtsReady = false;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LocationRepository locationRepository;

    private SystemStateReceiver systemStateReceiver;

    @Override
    public void onCreate() {
        super.onCreate();
        activeInstance = this;
        locationRepository = LocationRepository.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        initTextToSpeech();
        createNotificationChannel();
        buildLocationCallback();
        registerSystemStateReceiver();
    }

    private void initTextToSpeech() {
        textToSpeech = new android.speech.tts.TextToSpeech(getApplicationContext(), status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS && textToSpeech != null) {
                int result = textToSpeech.setLanguage(Locale.US);
                if (result != android.speech.tts.TextToSpeech.LANG_MISSING_DATA && result != android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                    isTtsReady = true;
                    Log.d(TAG, "TextToSpeech initialized successfully for NearbyTouristService.");
                }
            }
        });
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_STOP_SERVICE.equals(action)) {
            stopTouristService();
            return START_NOT_STICKY;
        }

        if (shouldStopService()) {
            Log.d(TAG, "Service start requested but stop conditions met. Stopping service.");
            stopTouristService();
            return START_NOT_STICKY;
        }

        startForeground(NOTIFICATION_ID, buildForegroundNotification());
        requestLocationUpdates();
        Log.d(TAG, "NearbyTouristService started successfully.");

        return START_STICKY;
    }

    private boolean shouldStopService() {
        boolean isTracking = locationRepository != null && locationRepository.isTracking();
        boolean isAlertsEnabled = TouristProximityDetector.isProximityAlertsEnabled(this);

        // REQUIREMENT: Run only while Trip Recording is active OR Tourist Alerts are enabled
        if (!isTracking && !isAlertsEnabled) {
            Log.d(TAG, "Stopping: Trip not active and Proximity Alerts disabled.");
            return true;
        }

        // REQUIREMENT: Automatically stop when GPS disabled
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        boolean isGpsEnabled = locationManager != null && locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        if (!isGpsEnabled) {
            Log.d(TAG, "Stopping: GPS Provider is disabled.");
            return true;
        }

        // REQUIREMENT: Automatically stop when Battery Saver restrictions require suspension
        PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean isPowerSaveMode = powerManager != null && powerManager.isPowerSaveMode();
        if (isPowerSaveMode) {
            Log.d(TAG, "Stopping: Battery Saver mode is enabled.");
            return true;
        }

        return false;
    }

    private static final int MODE_HIGHWAY      = 1; // Speed >= 15 km/h (~4.1 m/s)
    private static final int MODE_URBAN_MOVING = 2; // 0.35 m/s <= Speed < 4.1 m/s
    private static final int MODE_STATIONARY   = 3; // Speed < 0.35 m/s for >2 minutes

    private int currentMode = -1;
    private long stationaryStartMs = 0L;
    private boolean isStationary = false;

    private void requestLocationUpdates() {
        updateAdaptiveLocationRequest(MODE_URBAN_MOVING);
    }

    private void updateAdaptiveLocationRequest(int targetMode) {
        if (currentMode == targetMode && fusedLocationClient != null) return;
        currentMode = targetMode;

        stopLocationUpdates();

        long intervalMs;
        long minIntervalMs;
        float minDisplacementMeters;
        int priority;

        if (targetMode == MODE_HIGHWAY) {
            priority = Priority.PRIORITY_HIGH_ACCURACY;
            intervalMs = 10_000L;
            minIntervalMs = 5_000L;
            minDisplacementMeters = 30f;
        } else if (targetMode == MODE_STATIONARY) {
            priority = Priority.PRIORITY_PASSIVE;
            intervalMs = 60_000L;
            minIntervalMs = 30_000L;
            minDisplacementMeters = 100f;
        } else { // MODE_URBAN_MOVING (Default)
            priority = Priority.PRIORITY_BALANCED_POWER_ACCURACY;
            intervalMs = 20_000L;
            minIntervalMs = 10_000L;
            minDisplacementMeters = 15f;
        }

        com.google.android.gms.location.LocationRequest request = new com.google.android.gms.location.LocationRequest.Builder(
                priority, intervalMs)
                .setMinUpdateIntervalMillis(minIntervalMs)
                .setMinUpdateDistanceMeters(minDisplacementMeters)
                .build();

        try {
            fusedLocationClient.requestLocationUpdates(
                    request, locationCallback, Looper.getMainLooper());
            Log.d(TAG, "Switched adaptive location mode to: " + targetMode + " (Interval: " + intervalMs + "ms)");
        } catch (SecurityException e) {
            Log.e(TAG, "Location permission missing for NearbyTouristService", e);
        }
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    private void buildLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null) return;
                if (shouldStopService()) {
                    stopTouristService();
                    return;
                }

                boolean isTracking = locationRepository != null && locationRepository.isTracking();
                for (Location loc : result.getLocations()) {
                    evaluateMovementAndAdaptiveMode(loc);

                    // Skip proximity checks if stationary to save battery
                    if (!isStationary) {
                        TouristProximityDetector.getInstance().onLocationUpdate(
                                getApplicationContext(), loc, isTracking);
                    }
                }
            }
        };
    }

    private void evaluateMovementAndAdaptiveMode(Location location) {
        if (location == null) return;
        float speedMps = location.hasSpeed() ? location.getSpeed() : 0f;
        long now = System.currentTimeMillis();

        if (speedMps < 0.35f) {
            if (stationaryStartMs == 0L) {
                stationaryStartMs = now;
            } else if (!isStationary && (now - stationaryStartMs >= 2 * 60 * 1000L)) {
                isStationary = true;
                updateAdaptiveLocationRequest(MODE_STATIONARY);
                updateNotificationContent("Tourist Assistant: Paused (Stationary) ⏸️");
                Log.d(TAG, "User stationary for >2 mins. Pausing high-frequency GPS to save battery.");
            }
        } else {
            stationaryStartMs = 0L;
            int targetMode = (speedMps >= 4.1f) ? MODE_HIGHWAY : MODE_URBAN_MOVING;

            if (isStationary || currentMode != targetMode) {
                isStationary = false;
                updateAdaptiveLocationRequest(targetMode);
                double radiusKm = TouristProximityDetector.getProximityRadiusKm(this);
                updateNotificationContent(String.format(Locale.US, "Monitoring tourist places within %.1f km", radiusKm));
                Log.d(TAG, "Movement detected (speed: " + speedMps + " m/s). Resuming active GPS mode: " + targetMode);
            }
        }
    }

    private void updateNotificationContent(String text) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, buildForegroundNotificationWithText(text));
        }
    }

    private void stopTouristService() {
        stopLocationUpdates();
        unregisterSystemStateReceiver();
        stopForeground(true);
        stopSelf();
        Log.d(TAG, "NearbyTouristService stopped.");
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        activeInstance = null;
        stopLocationUpdates();
        unregisterSystemStateReceiver();
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
            textToSpeech = null;
            isTtsReady = false;
        }
    }

    /**
     * Speaks a short audio narration for the specified tourist place if voice narration is enabled.
     */
    public static void narrateTouristPlace(Context context, com.trevora.app.data.model.TouristPlace place) {
        if (activeInstance != null) {
            activeInstance.speakNarration(context, place);
        }
    }

    public void speakNarration(Context context, com.trevora.app.data.model.TouristPlace place) {
        if (place == null || textToSpeech == null || !isTtsReady) return;

        com.trevora.app.data.local.AppDatabase.getDatabaseExecutor().execute(() -> {
            com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            String uid = user != null ? user.getUid() : "anonymous";
            com.trevora.app.data.local.entity.TouristAlertSettingsEntity settings =
                    com.trevora.app.data.local.AppDatabase.getInstance(context).touristAlertSettingsDao().getSettingsForUserSync(uid);

            boolean isNarrationOn = settings != null ? settings.narrationEnabled : true;
            boolean isSilent = settings != null && settings.silentMode;

            if (isNarrationOn && !isSilent) {
                String spokenText = formatNarration(place);
                if (spokenText != null && !spokenText.isEmpty()) {
                    new android.os.Handler(Looper.getMainLooper()).post(() -> {
                        if (textToSpeech != null && isTtsReady) {
                            String utteranceId = "TTS_TOURIST_" + (place.getId() != null ? place.getId() : place.getName().hashCode());
                            textToSpeech.speak(spokenText, android.speech.tts.TextToSpeech.QUEUE_ADD, null, utteranceId);
                            Log.d(TAG, "Audio narration spoken for: " + place.getName());
                        }
                    });
                }
            }
        });
    }

    private String formatNarration(com.trevora.app.data.model.TouristPlace place) {
        String name = place.getName();
        String desc = place.getDescription();
        if (desc == null || desc.trim().isEmpty()) {
            return "Approaching " + name + ", a tourist attraction in " + place.getDistrict() + ".";
        }

        // Trim description to 2-3 sentences for a natural spoken length
        String[] sentences = desc.split("(?<=[.!?])\\s+");
        StringBuilder sb = new StringBuilder();
        sb.append("Approaching ").append(name).append(". ");
        int maxSentences = Math.min(sentences.length, 2);
        for (int i = 0; i < maxSentences; i++) {
            sb.append(sentences[i].trim()).append(" ");
        }
        return sb.toString().trim();
    }

    private void registerSystemStateReceiver() {
        if (systemStateReceiver == null) {
            systemStateReceiver = new SystemStateReceiver();
            IntentFilter filter = new IntentFilter();
            filter.addAction(LocationManager.PROVIDERS_CHANGED_ACTION);
            filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            registerReceiver(systemStateReceiver, filter);
        }
    }

    private void unregisterSystemStateReceiver() {
        if (systemStateReceiver != null) {
            try {
                unregisterReceiver(systemStateReceiver);
            } catch (Exception ignored) {}
            systemStateReceiver = null;
        }
    }

    private class SystemStateReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (shouldStopService()) {
                Log.d(TAG, "System state change triggered service shutdown.");
                stopTouristService();
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager == null) return;

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Trevora Tourist Assistant Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Background monitoring for nearby Telangana tourist destinations");
            channel.setSound(null, null);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification buildForegroundNotification() {
        double radiusKm = TouristProximityDetector.getProximityRadiusKm(this);
        String text = String.format(Locale.US, "Monitoring tourist places within %.1f km", radiusKm);
        return buildForegroundNotificationWithText(text);
    }

    private Notification buildForegroundNotificationWithText(String text) {
        Intent notifIntent = new Intent(this, MapActivity.class);
        notifIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pi = PendingIntent.getActivity(
                this, 0, notifIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Trevora Tourist Assistant Active 📍")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_dialog_map)
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .build();
    }
}
