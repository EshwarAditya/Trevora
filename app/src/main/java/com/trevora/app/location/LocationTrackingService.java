package com.trevora.app.location;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.trevora.app.data.repository.TimelineRepository;
import com.trevora.app.trip.TripRepository;
import com.trevora.app.ui.map.MapActivity;

/**
 * Foreground service that requests GPS updates from Fused Location Provider,
 * feeds them into LocationRepository, and automatically detects stationary completion
 * (>5 mins stationary) to prompt user confirmation before ending trip.
 */
public class LocationTrackingService extends Service {

    private static final String TAG = "TrackingService";
    public static final String CHANNEL_ID = "trevora_tracking_channel";
    public static final String PROMPT_CHANNEL_ID = "trevora_stationary_prompt_channel";
    public static final int NOTIFICATION_ID = 1001;
    public static final int PROMPT_NOTIFICATION_ID = 1002;

    public static final String ACTION_START = "ACTION_START_TRACKING";
    public static final String ACTION_STOP  = "ACTION_STOP_TRACKING";

    public static final String ACTION_STATIONARY_PROMPT      = "com.trevora.app.ACTION_STATIONARY_PROMPT";
    public static final String ACTION_FINISH_TRIP_CONFIRMED  = "com.trevora.app.ACTION_FINISH_TRIP_CONFIRMED";
    public static final String ACTION_CONTINUE_RECORDING     = "com.trevora.app.ACTION_CONTINUE_RECORDING";

    private static final long INITIAL_STATIONARY_TIMEOUT_MS = 5 * 60 * 1000L; // 5 minutes initial
    private static final long SNOOZE_STATIONARY_TIMEOUT_MS  = 10 * 60 * 1000L; // 10 minutes snooze

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LocationRepository repository;
    private boolean sessionSaved = false;

    private Location lastStationaryAnchorLocation = null;
    private long stationaryStartMs = 0L;
    private long currentStationaryTimeoutMs = INITIAL_STATIONARY_TIMEOUT_MS;
    private boolean promptShown = false;

    @Override
    public void onCreate() {
        super.onCreate();
        repository = LocationRepository.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        createNotificationChannels();
        buildLocationCallback();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;

        String action = intent.getAction();
        if (ACTION_START.equals(action)) {
            sessionSaved = false;
            resetStationaryTimer();
            repository.startSession();

            String newTripId = "trip_" + System.currentTimeMillis();
            TouristProximityDetector.getInstance().resetTripNotificationHistory(newTripId);

            getSharedPreferences("trevora_trip_state", MODE_PRIVATE)
                    .edit()
                    .putBoolean("is_trip_active", true)
                    .putString("active_trip_id", newTripId)
                    .putLong("trip_start_time_ms", System.currentTimeMillis())
                    .apply();

            startForeground(NOTIFICATION_ID, buildNotification("Tracking active…"));
            requestLocationUpdates();
            Log.d(TAG, "Tracking started with trip ID: " + newTripId);

        } else if (ACTION_STOP.equals(action)) {
            String title = intent.getStringExtra("EXTRA_TRIP_TITLE");
            stopTrackingSession(title);

        } else if (ACTION_FINISH_TRIP_CONFIRMED.equals(action)) {
            cancelPromptNotification();
            String title = intent.getStringExtra("EXTRA_TRIP_TITLE");
            stopTrackingSession(title);

        } else if (ACTION_CONTINUE_RECORDING.equals(action)) {
            cancelPromptNotification();
            snoozeStationaryTimer10Min();
            Log.d(TAG, "User selected NO / Continue Recording. Rescheduled stationary check for 10 minutes.");
        }

        return START_NOT_STICKY;
    }

    private final java.util.concurrent.atomic.AtomicBoolean isSavingSession = new java.util.concurrent.atomic.AtomicBoolean(false);
    private String pendingTripTitle = null;

    private void stopTrackingSession(String tripTitle) {
        if (tripTitle != null && !tripTitle.trim().isEmpty()) {
            pendingTripTitle = tripTitle.trim();
        }
        getSharedPreferences("trevora_trip_state", MODE_PRIVATE)
                .edit()
                .putBoolean("is_trip_active", false)
                .apply();

        stopLocationUpdates();
        repository.stopSession();
        saveCompletedSession();
        stopForeground(true);
        stopSelf();
        Log.d(TAG, "Tracking stopped");
    }

    public void resetStationaryTimer() {
        stationaryStartMs = 0L;
        currentStationaryTimeoutMs = INITIAL_STATIONARY_TIMEOUT_MS;
        promptShown = false;
        lastStationaryAnchorLocation = null;
        getSharedPreferences("trevora_trip_state", MODE_PRIVATE)
                .edit()
                .putLong("stationary_start_ms", 0L)
                .putLong("stationary_timeout_ms", INITIAL_STATIONARY_TIMEOUT_MS)
                .putBoolean("stationary_prompt_shown", false)
                .apply();
    }

    public void snoozeStationaryTimer10Min() {
        stationaryStartMs = System.currentTimeMillis();
        currentStationaryTimeoutMs = SNOOZE_STATIONARY_TIMEOUT_MS;
        promptShown = false;
        getSharedPreferences("trevora_trip_state", MODE_PRIVATE)
                .edit()
                .putLong("stationary_start_ms", stationaryStartMs)
                .putLong("stationary_timeout_ms", SNOOZE_STATIONARY_TIMEOUT_MS)
                .putBoolean("stationary_prompt_shown", false)
                .apply();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private boolean isLocationUpdatesRequested = false;

    private void requestLocationUpdates() {
        if (isLocationUpdatesRequested) return;
        LocationRequest request = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 5_000L)
                .setMinUpdateIntervalMillis(3_000L)
                .setMinUpdateDistanceMeters(10f)
                .setWaitForAccurateLocation(false)
                .build();

        try {
            fusedLocationClient.requestLocationUpdates(
                    request, locationCallback, Looper.getMainLooper());
            isLocationUpdatesRequested = true;
        } catch (SecurityException e) {
            Log.e(TAG, "Location permission not granted", e);
        }
    }

    private void stopLocationUpdates() {
        if (fusedLocationClient != null && locationCallback != null && isLocationUpdatesRequested) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
            isLocationUpdatesRequested = false;
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopLocationUpdates();
        repository.stopSession();
        saveCompletedSession();
    }

    public static final String ACTION_TRIP_SAVED_SUCCESS = "com.trevora.app.ACTION_TRIP_SAVED_SUCCESS";
    public static final String ACTION_TRIP_SAVE_FAILED  = "com.trevora.app.ACTION_TRIP_SAVE_FAILED";

    private void saveCompletedSession() {
        TrackingSession lastSession = repository.getLastCompletedSession();
        if (lastSession == null || lastSession.isEmpty()) return;
        if (isSavingSession.getAndSet(true)) {
            Log.d(TAG, "Save operation already in progress. Ignoring duplicate save request.");
            return;
        }

        final String finalTitle = (pendingTripTitle != null && !pendingTripTitle.trim().isEmpty())
                ? pendingTripTitle.trim()
                : "Trip " + System.currentTimeMillis();

        TripRepository.getInstance(getApplicationContext()).saveTrackingSession(
                lastSession, finalTitle, "Telangana Route", new TripRepository.SaveCallback() {
                    @Override
                    public void onSuccess(com.trevora.app.data.local.entity.TripEntity trip, com.trevora.app.data.local.entity.RouteEntity route) {
                        Intent b = new Intent(ACTION_TRIP_SAVED_SUCCESS);
                        b.putExtra("EXTRA_TRIP_TITLE", finalTitle);
                        b.putExtra("EXTRA_TRIP_ID", trip != null ? trip.id : "");
                        sendBroadcast(b);
                    }

                    @Override
                    public void onError(Exception e) {
                        isSavingSession.set(false);
                        Intent b = new Intent(ACTION_TRIP_SAVE_FAILED);
                        b.putExtra("EXTRA_ERROR", e != null ? e.getMessage() : "Unknown error");
                        b.putExtra("EXTRA_TRIP_TITLE", finalTitle);
                        sendBroadcast(b);
                    }
                });
        Log.d(TAG, "Completed tracking session submitted to authoritative save pipeline");
    }

    private void buildLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null) return;
                for (Location loc : result.getLocations()) {
                    repository.onNewLocation(loc);
                    updateNotification(loc);
                    checkStationaryStatus(loc);

                    // Smart Tourist Proximity Detection Engine
                    TouristProximityDetector.getInstance().onLocationUpdate(
                            getApplicationContext(), loc, repository.isTracking());
                }
            }
        };
    }

    private void checkStationaryStatus(Location location) {
        if (location == null) return;
        float speedMps = location.hasSpeed() ? location.getSpeed() : 0f;

        if (lastStationaryAnchorLocation == null) {
            lastStationaryAnchorLocation = location;
        }

        float distanceFromAnchor = location.distanceTo(lastStationaryAnchorLocation);
        boolean isMoving = speedMps >= 0.35f || distanceFromAnchor > 15.0f; // Noise filter threshold: 15 meters or 0.35 m/s

        if (!isMoving) {
            if (stationaryStartMs == 0L) {
                stationaryStartMs = System.currentTimeMillis();
            } else if (!promptShown && (System.currentTimeMillis() - stationaryStartMs >= currentStationaryTimeoutMs)) {
                promptShown = true;
                showStationaryPrompt();
            }
        } else {
            resetStationaryTimer();
            lastStationaryAnchorLocation = location;
        }
    }

    private void showStationaryPrompt() {
        // Post Heads-up Notification with Action Buttons (YES / NO)
        Intent finishIntent = new Intent(this, LocationTrackingService.class);
        finishIntent.setAction(ACTION_FINISH_TRIP_CONFIRMED);
        PendingIntent finishPi = PendingIntent.getService(this, 1, finishIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent continueIntent = new Intent(this, LocationTrackingService.class);
        continueIntent.setAction(ACTION_CONTINUE_RECORDING);
        PendingIntent continuePi = PendingIntent.getService(this, 2, continueIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent mapIntent = new Intent(this, MapActivity.class);
        mapIntent.setAction(ACTION_STATIONARY_PROMPT);
        mapIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent mapPi = PendingIntent.getActivity(this, 0, mapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        long mins = currentStationaryTimeoutMs / (60 * 1000L);
        Notification promptNotif = new NotificationCompat.Builder(this, PROMPT_CHANNEL_ID)
                .setContentTitle("Are you still travelling?")
                .setContentText("You haven't moved for " + mins + " minutes. Would you like to end this trip?")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("You haven't moved for " + mins + " minutes. Would you like to end this trip?"))
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentIntent(mapPi)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .addAction(android.R.drawable.ic_menu_save, "YES", finishPi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "NO", continuePi)
                .setAutoCancel(true)
                .build();

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(PROMPT_NOTIFICATION_ID, promptNotif);
        }

        // Broadcast to MapActivity for interactive dialog prompt
        Intent broadcast = new Intent(ACTION_STATIONARY_PROMPT);
        sendBroadcast(broadcast);
    }

    private void cancelPromptNotification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.cancel(PROMPT_NOTIFICATION_ID);
        }
    }

    private void createNotificationChannels() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                "Trevora GPS Tracking",
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Shows while GPS tracking is active");
        channel.setSound(null, null);
        manager.createNotificationChannel(channel);

        NotificationChannel promptChannel = new NotificationChannel(
                PROMPT_CHANNEL_ID,
                "Trevora Trip Completion Alerts",
                NotificationManager.IMPORTANCE_HIGH);
        promptChannel.setDescription("Alerts when stationary for trip completion confirmation");
        manager.createNotificationChannel(promptChannel);

        NotificationChannel proximityChannel = new NotificationChannel(
                TouristProximityDetector.PROXIMITY_CHANNEL_ID,
                "Tourist Proximity Alerts",
                NotificationManager.IMPORTANCE_HIGH);
        proximityChannel.setDescription("Heads-up alerts when passing near Telangana tourist attractions");
        proximityChannel.enableVibration(true);
        manager.createNotificationChannel(proximityChannel);
    }

    private Notification buildNotification(String text) {
        Intent notifIntent = new Intent(this, MapActivity.class);
        notifIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, notifIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Trevora – GPS Tracking")
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .build();
    }

    private void updateNotification(Location location) {
        TrackingSession session = repository.getSession();
        String text = String.format(
                "%.2f km  |  %.1f km/h  |  %s",
                session.getDistanceKm(),
                session.getSpeedKmh(),
                session.getFormattedDuration());

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, buildNotification(text));
        }
    }
}
