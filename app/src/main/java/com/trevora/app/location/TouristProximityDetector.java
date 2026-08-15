package com.trevora.app.location;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.data.repository.TimelineRepository;
import com.trevora.app.ui.tourist.TouristPlaceDetailsActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Geospatial Smart Tourist Proximity Detection Engine:
 * - Monitors user location continuously via Fused Location Provider.
 * - Efficient bounding box pre-filtering before exact distance math to minimize CPU & battery usage.
 * - Configurable search radius (1 km, 2 km, 3 km [default], 5 km, 10 km).
 * - Cooldown-based duplicate notification prevention (30-min per place).
 * - Automatic timeline milestone logging for active travel sessions.
 */
public class TouristProximityDetector {

    private static final String TAG = "ProximityDetector";

    public static final String PROXIMITY_PREFS = "pref_tourist_proximity";
    public static final String KEY_PROXIMITY_ENABLED = "proximity_alerts_enabled";
    public static final String KEY_PROXIMITY_RADIUS_KM = "proximity_radius_km";

    public static final String PROXIMITY_CHANNEL_ID = "trevora_proximity_channel";
    public static final int PROXIMITY_NOTIFICATION_BASE_ID = 2000;

    public static final double DEFAULT_RADIUS_KM = 3.0;
    public static final double[] ALLOWED_RADII_KM = {1.0, 2.0, 3.0, 5.0, 10.0};

    private static final long CHECK_THROTTLE_MS = 10_000L; // Min 10 seconds between checks
    private static final float CHECK_THROTTLE_METERS = 15.0f; // Min 15 meters movement
    private static final long PLACE_COOLDOWN_MS = 30 * 60 * 1000L; // 30 minutes cooldown per place

    private static TouristProximityDetector instance;

    private Location lastCheckedLocation = null;
    private long lastCheckTimeMs = 0L;
    private final Map<String, Long> notifiedPlaceCooldowns = new HashMap<>();

    public static synchronized TouristProximityDetector getInstance() {
        if (instance == null) {
            instance = new TouristProximityDetector();
        }
        return instance;
    }

    private TouristProximityDetector() {}

    // ---- Preferences Management ----------------------------------------------------

    public static boolean isProximityAlertsEnabled(Context context) {
        if (context == null) return true;
        SharedPreferences prefs = context.getSharedPreferences(PROXIMITY_PREFS, Context.MODE_PRIVATE);
        return prefs.getBoolean(KEY_PROXIMITY_ENABLED, true);
    }

    public static void setProximityAlertsEnabled(Context context, boolean enabled) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PROXIMITY_PREFS, Context.MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_PROXIMITY_ENABLED, enabled).apply();
    }

    public static double getProximityRadiusKm(Context context) {
        if (context == null) return DEFAULT_RADIUS_KM;
        SharedPreferences prefs = context.getSharedPreferences(PROXIMITY_PREFS, Context.MODE_PRIVATE);
        float radius = prefs.getFloat(KEY_PROXIMITY_RADIUS_KM, (float) DEFAULT_RADIUS_KM);
        return (double) radius;
    }

    public static void setProximityRadiusKm(Context context, double radiusKm) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PROXIMITY_PREFS, Context.MODE_PRIVATE);
        prefs.edit().putFloat(KEY_PROXIMITY_RADIUS_KM, (float) radiusKm).apply();
    }

    // ---- Match Model ---------------------------------------------------------------

    public static class ProximityMatch {
        public final TouristPlace place;
        public final double distanceKm;

        public ProximityMatch(TouristPlace place, double distanceKm) {
            this.place = place;
            this.distanceKm = distanceKm;
        }
    }

    // ---- Core Geospatial Search ----------------------------------------------------

    /**
     * Efficiently searches for nearby tourist places within radiusKm of userLocation.
     * Uses bounding box pre-filtering to eliminate non-candidates without trigonometry,
     * calculating exact Haversine distance only for bounding-box candidates.
     */
    private List<TouristPlace> cachedPlacesList = null;

    private List<TouristPlace> getCachedPlaces() {
        if (cachedPlacesList == null || cachedPlacesList.isEmpty()) {
            List<TouristPlace> places = TelanganaTouristRepository.getInstance().getAllPlaces();
            if (places != null && !places.isEmpty()) {
                cachedPlacesList = places;
            }
        }
        return cachedPlacesList != null ? cachedPlacesList : new ArrayList<>();
    }

    public List<ProximityMatch> findNearbyPlaces(Context context, Location userLocation, double radiusKm) {
        List<ProximityMatch> matches = new ArrayList<>();
        if (userLocation == null) return matches;

        double userLat = userLocation.getLatitude();
        double userLon = userLocation.getLongitude();

        // 1 degree latitude is approximately 111.0 km
        double deltaLat = radiusKm / 111.0;

        // 1 degree longitude is approximately 111.0 * cos(latitude) km
        double cosLat = Math.cos(Math.toRadians(userLat));
        double deltaLon = (Math.abs(cosLat) > 0.0001) ? (radiusKm / (111.0 * Math.abs(cosLat))) : (radiusKm / 111.0);

        double minLat = userLat - deltaLat;
        double maxLat = userLat + deltaLat;
        double minLon = userLon - deltaLon;
        double maxLon = userLon + deltaLon;

        List<TouristPlace> allPlaces = getCachedPlaces();
        if (allPlaces == null || allPlaces.isEmpty()) return matches;

        for (TouristPlace place : allPlaces) {
            double pLat = place.getLatitude();
            double pLon = place.getLongitude();

            // STEP 1: Fast Bounding Box Rejection (Zero Trig Math)
            if (pLat < minLat || pLat > maxLat || pLon < minLon || pLon > maxLon) {
                continue;
            }

            // STEP 2: Exact Distance Math only for Candidate Places in Bounding Box
            float[] distResults = new float[1];
            Location.distanceBetween(userLat, userLon, pLat, pLon, distResults);
            double distKm = distResults[0] / 1000.0;

            if (distKm <= radiusKm) {
                matches.add(new ProximityMatch(place, distKm));
            }
        }

        return matches;
    }

    private String currentTripId = null;
    private final java.util.Set<String> tripNotifiedPlaceIds = new java.util.HashSet<>();
    private final java.util.Set<String> tripVisitedPlaceIds = new java.util.HashSet<>();

    /**
     * Resets notification history when a new trip begins.
     */
    public void resetTripNotificationHistory(String newTripId) {
        synchronized (this) {
            this.currentTripId = newTripId;
            this.tripNotifiedPlaceIds.clear();
            this.tripVisitedPlaceIds.clear();
            this.notifiedPlaceCooldowns.clear();
            Log.d(TAG, "Trip notification history reset for new trip ID: " + newTripId);
        }
    }

    // ---- Location Update Handler ----------------------------------------------------

    /**
     * Triggered on new location fix from LocationTrackingService.
     * Evaluates intelligent context-aware rules:
     * 1. User must be moving (speed >= 0.35 m/s).
     * 2. GPS must be enabled.
     * 3. Tourist place within configured radius.
     * 4. User not already notified for that place during the current trip.
     * 5. User has not already visited that place during the current trip.
     */
    public void onLocationUpdate(Context context, Location location, boolean isTripActive) {
        if (context == null || location == null) return;

        try {
            com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
            String uid = user != null ? user.getUid() : "anonymous";

            com.trevora.app.data.local.entity.TouristAlertSettingsEntity settings =
                    com.trevora.app.data.local.AppDatabase.getInstance(context).touristAlertSettingsDao().getSettingsForUserSync(uid);

        boolean isAlertsEnabled = settings != null ? settings.isProximityAlertsEnabled : isProximityAlertsEnabled(context);
        if (!isAlertsEnabled) return;

        boolean onlyActiveTrips = settings != null ? settings.onlyDuringActiveTrips : false;
        if (onlyActiveTrips && !isTripActive) return;

        int maxNotifsPerTrip = settings != null ? settings.maxNotificationsPerTrip : -1;
        if (isTripActive && maxNotifsPerTrip > 0) {
            synchronized (this) {
                if (tripNotifiedPlaceIds.size() >= maxNotifsPerTrip) {
                    Log.d(TAG, "Maximum notification limit per trip reached (" + maxNotifsPerTrip + ")");
                    return;
                }
            }
        }

        // RULE 1: User must be moving (speed threshold >= 0.35 m/s ~ 1.2 km/h)
        boolean isMoving = location.hasSpeed() && location.getSpeed() >= 0.35f;
        if (!isMoving) {
            return; // Skip proximity checks if stationary or idle
        }

        // RULE 2: GPS Provider must be enabled
        android.location.LocationManager locationManager = (android.location.LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        boolean isGpsEnabled = locationManager != null && locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER);
        if (!isGpsEnabled) {
            return; // Skip checks if GPS is disabled
        }

        long now = System.currentTimeMillis();
        float minDistanceThrottle = settings != null ? settings.minDistanceMeters : CHECK_THROTTLE_METERS;

        // Battery optimization: Throttle checks by time and distance
        if (lastCheckedLocation != null && (now - lastCheckTimeMs) < CHECK_THROTTLE_MS) {
            if (location.distanceTo(lastCheckedLocation) < minDistanceThrottle) {
                return;
            }
        }

        lastCheckedLocation = location;
        lastCheckTimeMs = now;

        double radiusKm = settings != null ? settings.radiusKm : getProximityRadiusKm(context);
        List<ProximityMatch> matches = findNearbyPlaces(context, location, radiusKm);

        // Update in-app active nearby tourist alerts repository
        List<TouristPlace> currentNearbyPlaces = new ArrayList<>();
        Map<String, Double> placeDistances = new HashMap<>();
        for (ProximityMatch m : matches) {
            currentNearbyPlaces.add(m.place);
            String pId = m.place.getId() != null ? m.place.getId() : m.place.getName();
            placeDistances.put(pId, m.distanceKm);
        }
        com.trevora.app.data.repository.NearbyAlertRepository.getInstance(context)
                .updateActiveNearbyPlaces(uid, currentTripId, currentNearbyPlaces, placeDistances);

        for (ProximityMatch match : matches) {
            TouristPlace place = match.place;
            String placeId = place.getId() != null ? place.getId() : place.getName();

            synchronized (this) {
                // RULE 4: Check if already notified during current trip
                if (tripNotifiedPlaceIds.contains(placeId)) {
                    continue;
                }

                // RULE 5: Check if already visited during current trip
                if (tripVisitedPlaceIds.contains(placeId)) {
                    continue;
                }

                // Global Cooldown check (30-min window)
                Long lastNotifiedMs = notifiedPlaceCooldowns.get(placeId);
                if (lastNotifiedMs != null && (now - lastNotifiedMs) < PLACE_COOLDOWN_MS) {
                    continue;
                }

                // Mark place as notified for the current trip
                tripNotifiedPlaceIds.add(placeId);
                notifiedPlaceCooldowns.put(placeId, now);
            }

            // Trigger dedicated tourist notification backend
            com.trevora.app.notification.NearbyTouristNotificationManager.getInstance()
                    .postTouristProximityNotification(context, place, match.distanceKm, location.getLatitude(), location.getLongitude(), currentTripId);

            // Trigger TTS audio narration for tourist place
            com.trevora.app.location.NearbyTouristService.narrateTouristPlace(context, place);
        }
        } catch (Exception e) {
            Log.e(TAG, "Error in onLocationUpdate", e);
        }
    }

    // ---- Notification Helper -------------------------------------------------------

    private void sendProximityNotification(Context context, TouristPlace place, double distanceKm) {
        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificationManager == null) return;

        createNotificationChannel(notificationManager);

        Intent intent = new Intent(context, TouristPlaceDetailsActivity.class);
        intent.putExtra("EXTRA_PLACE_ID", place.getId());
        intent.putExtra("EXTRA_PLACE_NAME", place.getName());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        int requestCode = place.getId() != null ? place.getId().hashCode() : (int) System.currentTimeMillis();
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String distStr = String.format(Locale.US, "%.1f km", distanceKm);
        String category = place.getCategory() != null ? place.getCategory() : "Tourist Destination";

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, PROXIMITY_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_map)
                .setContentTitle("📍 Nearby Tourist Destination: " + place.getName())
                .setContentText("You are " + distStr + " away from " + place.getName() + " (" + category + "). Tap to explore!")
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("You are " + distStr + " away from " + place.getName() + " in " + place.getDistrict() + ".\nCategory: " + category + "\nRating: " + place.getRating() + " ⭐\nTap to view details and start turn-by-turn navigation!"))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        int notifId = PROXIMITY_NOTIFICATION_BASE_ID + Math.abs(requestCode % 1000);
        notificationManager.notify(notifId, builder.build());
        Log.d(TAG, "Dispatched proximity notification for: " + place.getName() + " (" + distStr + ")");
    }

    private void createNotificationChannel(NotificationManager manager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    PROXIMITY_CHANNEL_ID,
                    "Tourist Proximity Alerts",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Heads-up alerts when passing near Telangana tourist attractions");
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }
    }
}
