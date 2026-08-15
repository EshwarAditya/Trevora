package com.trevora.app.navigation;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.trevora.app.data.sync.NavigationSyncWorker;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Manager for Offline Navigation, Route Caching, and Automatic Cloud Sync on Reconnection.
 * Caches calculated route results locally, provides offline fallback polylines,
 * and triggers background sync with Firebase Firestore once network connectivity is restored.
 */
public class OfflineRouteCacheManager {

    private static final String TAG = "OfflineRouteCacheMgr";
    private static final String PREF_NAME = "trevora_offline_route_cache";
    private static final String KEY_CACHED_ROUTE_PREFIX = "cached_route_";
    private static OfflineRouteCacheManager instance;

    private final Gson gson = new Gson();
    private ConnectivityManager.NetworkCallback networkCallback;

    public static synchronized OfflineRouteCacheManager getInstance() {
        if (instance == null) {
            instance = new OfflineRouteCacheManager();
        }
        return instance;
    }

    private OfflineRouteCacheManager() {}

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return false;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network activeNetwork = cm.getActiveNetwork();
            if (activeNetwork == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(activeNetwork);
            return caps != null && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        } catch (Exception e) {
            return false;
        }
    }

    public synchronized void cacheActiveRoute(Context context, String routeKey, EnhancedRouteEngine.RouteResult result) {
        if (context == null || result == null) return;
        try {
            String key = (routeKey != null && !routeKey.isEmpty()) ? routeKey : "active_default_route";
            String json = gson.toJson(result);
            SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            pref.edit().putString(KEY_CACHED_ROUTE_PREFIX + key, json).apply();
            Log.i(TAG, "Successfully cached route offline for key: " + key);
        } catch (Exception e) {
            Log.e(TAG, "Error caching route offline", e);
        }
    }

    public synchronized EnhancedRouteEngine.RouteResult getCachedRoute(Context context, String routeKey) {
        if (context == null) return null;
        try {
            String key = (routeKey != null && !routeKey.isEmpty()) ? routeKey : "active_default_route";
            SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            String json = pref.getString(KEY_CACHED_ROUTE_PREFIX + key, null);
            if (json != null && !json.isEmpty()) {
                return gson.fromJson(json, EnhancedRouteEngine.RouteResult.class);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading cached route", e);
        }
        return null;
    }

    /**
     * Generates a safe, non-null offline fallback route when OSRM and cached routes are unavailable.
     * Clearly marked as an offline direct fallback line.
     */
    public EnhancedRouteEngine.RouteResult generateOfflineFallbackRoute(GeoPoint start, GeoPoint end, String destName) {
        if (start == null || end == null) return null;

        EnhancedRouteEngine.RouteResult result = new EnhancedRouteEngine.RouteResult();
        double distanceMeters = start.distanceToAsDouble(end);
        double distanceKm = distanceMeters / 1000.0;
        result.distanceKm = Math.round(distanceKm * 10.0) / 10.0;

        double speedKmh = 45.0; // Average speed
        int etaMinutes = Math.max(1, (int) Math.round((distanceKm / speedKmh) * 60.0));
        result.etaMinutes = etaMinutes;

        if (etaMinutes >= 60) {
            int hrs = etaMinutes / 60;
            int mins = etaMinutes % 60;
            result.etaFormatted = String.format(Locale.US, "%d hr %d min", hrs, mins);
        } else {
            result.etaFormatted = String.format(Locale.US, "%d min", etaMinutes);
        }

        result.trafficStatus = "📶 Offline Direct Line (Emergency Fallback)";

        // Generate 10 smooth interpolated points between start and destination
        List<GeoPoint> points = new ArrayList<>();
        int steps = 10;
        for (int i = 0; i <= steps; i++) {
            double fraction = (double) i / steps;
            double lat = start.getLatitude() + (end.getLatitude() - start.getLatitude()) * fraction;
            double lon = start.getLongitude() + (end.getLongitude() - start.getLongitude()) * fraction;
            points.add(new GeoPoint(lat, lon));
        }
        result.polylinePoints = points;

        // Guidance Maneuvers
        String destinationLabel = (destName != null && !destName.trim().isEmpty()) ? destName : "Destination";
        result.maneuvers.add(new EnhancedRouteEngine.ManeuverStep(
                "Head direct towards " + destinationLabel + " (Offline Fallback)",
                "straight",
                start,
                0.0
        ));
        result.maneuvers.add(new EnhancedRouteEngine.ManeuverStep(
                "Arrive at " + destinationLabel,
                "arrive",
                end,
                distanceMeters
        ));

        return result;
    }

    public void registerNetworkReconnectionListener(Context context) {
        if (context == null || networkCallback != null) return;
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;

            NetworkRequest request = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();

            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    Log.i(TAG, "Network connection restored! Triggering automatic cloud sync.");
                    new Handler(Looper.getMainLooper()).postDelayed(() -> {
                        NavigationSyncWorker.scheduleSync(context.getApplicationContext());
                    }, 3000);
                }
            };

            cm.registerNetworkCallback(request, networkCallback);
            Log.i(TAG, "Network reconnection listener registered.");
        } catch (Exception e) {
            Log.e(TAG, "Error registering network reconnection listener", e);
        }
    }
}
