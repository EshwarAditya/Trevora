package com.trevora.app.navigation;

import android.content.Context;
import android.content.SharedPreferences;

import org.osmdroid.util.GeoPoint;

/**
 * Singleton state manager for active turn-by-turn navigation sessions.
 * Preserves navigation state (destination point, destination name, transport mode,
 * route type, remaining distance, ETA, guidance status) across activity lifecycles
 * and app restarts.
 */
public class NavigationStateManager {

    private static final String PREF_NAME = "trevora_nav_state";
    private static final String KEY_IS_NAVIGATING = "is_navigating";
    private static final String KEY_DEST_NAME = "dest_name";
    private static final String KEY_DEST_LAT = "dest_lat";
    private static final String KEY_DEST_LON = "dest_lon";
    private static final String KEY_MODE = "transport_mode";
    private static final String KEY_ROUTE_TYPE = "route_type";
    private static final String KEY_REMAINING_KM = "remaining_km";
    private static final String KEY_ETA_MINS = "eta_mins";
    private static final String KEY_CURRENT_TRIP_ID = "current_trip_id";

    private static NavigationStateManager instance;

    private boolean isNavigating = false;
    private String destinationName = "Destination";
    private GeoPoint destinationPoint = new GeoPoint(17.3850, 78.4867);
    private String transportMode = RouteProfile.MODE_DRIVING;
    private String routeType = RouteProfile.TYPE_FASTEST;
    private double remainingKm = 0.0;
    private int etaMins = 0;
    private String currentTripId = "";

    public static synchronized NavigationStateManager getInstance() {
        if (instance == null) {
            instance = new NavigationStateManager();
        }
        return instance;
    }

    private NavigationStateManager() {}

    public synchronized void saveState(Context context, String destName, GeoPoint destPoint, String mode, String type, double remKm, int eta, boolean navigating, String tripId) {
        if (context == null) return;
        this.destinationName = destName != null ? destName : "Destination";
        if (destPoint != null) this.destinationPoint = destPoint;
        this.transportMode = mode != null ? mode : RouteProfile.MODE_DRIVING;
        this.routeType = type != null ? type : RouteProfile.TYPE_FASTEST;
        this.remainingKm = remKm;
        this.etaMins = eta;
        this.isNavigating = navigating;
        this.currentTripId = tripId != null ? tripId : "";

        SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        pref.edit()
                .putBoolean(KEY_IS_NAVIGATING, isNavigating)
                .putString(KEY_DEST_NAME, destinationName)
                .putFloat(KEY_DEST_LAT, (float) destinationPoint.getLatitude())
                .putFloat(KEY_DEST_LON, (float) destinationPoint.getLongitude())
                .putString(KEY_MODE, transportMode)
                .putString(KEY_ROUTE_TYPE, routeType)
                .putFloat(KEY_REMAINING_KM, (float) remainingKm)
                .putInt(KEY_ETA_MINS, etaMins)
                .putString(KEY_CURRENT_TRIP_ID, currentTripId)
                .apply();
    }

    public synchronized void restoreState(Context context) {
        if (context == null) return;
        SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.isNavigating = pref.getBoolean(KEY_IS_NAVIGATING, false);
        this.destinationName = pref.getString(KEY_DEST_NAME, "Destination");
        float lat = pref.getFloat(KEY_DEST_LAT, 17.3850f);
        float lon = pref.getFloat(KEY_DEST_LON, 78.4867f);
        this.destinationPoint = new GeoPoint(lat, lon);
        this.transportMode = pref.getString(KEY_MODE, RouteProfile.MODE_DRIVING);
        this.routeType = pref.getString(KEY_ROUTE_TYPE, RouteProfile.TYPE_FASTEST);
        this.remainingKm = pref.getFloat(KEY_REMAINING_KM, 0.0f);
        this.etaMins = pref.getInt(KEY_ETA_MINS, 0);
        this.currentTripId = pref.getString(KEY_CURRENT_TRIP_ID, "");
    }

    public synchronized void clearState(Context context) {
        this.isNavigating = false;
        this.currentTripId = "";
        if (context == null) return;
        SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        pref.edit().clear().apply();
    }

    public boolean isNavigating() { return isNavigating; }
    public String getDestinationName() { return destinationName; }
    public GeoPoint getDestinationPoint() { return destinationPoint; }
    public String getTransportMode() { return transportMode; }
    public String getRouteType() { return routeType; }
    public double getRemainingKm() { return remainingKm; }
    public int getEtaMins() { return etaMins; }
    public String getCurrentTripId() { return currentTripId; }
}
