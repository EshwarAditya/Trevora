package com.trevora.app.search;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * OpenStreetMap Nominatim API Geocoding client for free-text location search,
 * category discovery (Hotels, Fuel, EV Stations, Hospitals, Tourist places),
 * and reverse geocoding.
 */
public class NominatimGeocoder {

    private static final String NOMINATIM_BASE_URL = "https://nominatim.openstreetmap.org/search";
    private static final String USER_AGENT = "TrevoraTravelApp/1.0 (Android OpenStreetMap Search)";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface GeocodeCallback {
        void onSuccess(List<NominatimSearchResult> results);
        void onError(Exception e);
    }

    public static void searchLocation(String rawQuery, double userLat, double userLon, GeocodeCallback callback) {
        if (rawQuery == null || rawQuery.trim().isEmpty()) {
            if (callback != null) callback.onSuccess(new ArrayList<>());
            return;
        }

        executor.execute(() -> {
            try {
                String query = mapCategoryQueryIfNeeded(rawQuery.trim());
                StringBuilder urlBuilder = new StringBuilder(NOMINATIM_BASE_URL);
                urlBuilder.append("?q=").append(URLEncoder.encode(query, "UTF-8"));
                urlBuilder.append("&format=json&addressdetails=1&limit=10");

                if (userLat != 0.0 && userLon != 0.0) {
                    urlBuilder.append(String.format(Locale.US, "&viewbox=%f,%f,%f,%f",
                            userLon - 0.5, userLat + 0.5, userLon + 0.5, userLat - 0.5));
                }

                URL url = new URL(urlBuilder.toString());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", USER_AGENT);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    List<NominatimSearchResult> results = parseNominatimResponse(response.toString());
                    if (callback != null) {
                        mainHandler.post(() -> callback.onSuccess(results));
                    }
                } else {
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(new Exception("HTTP Error: " + responseCode)));
                    }
                }
                conn.disconnect();

            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    private static String mapCategoryQueryIfNeeded(String query) {
        String lower = query.toLowerCase();
        if (lower.contains("hotel")) return "hotel";
        if (lower.contains("restaurant") || lower.contains("food")) return "restaurant";
        if (lower.contains("hospital") || lower.contains("clinic")) return "hospital";
        if (lower.contains("medical") || lower.contains("pharmacy")) return "pharmacy";
        if (lower.contains("fuel") || lower.contains("petrol") || lower.contains("gas station")) return "fuel";
        if (lower.contains("ev") || lower.contains("charging")) return "charging_station";
        if (lower.contains("atm") || lower.contains("bank")) return "atm";
        if (lower.contains("bus")) return "bus_station";
        if (lower.contains("railway") || lower.contains("train")) return "train_station";
        if (lower.contains("airport")) return "aeroway";
        if (lower.contains("police")) return "police";
        if (lower.contains("tourist") || lower.contains("attraction") || lower.contains("fort")) return "tourism";
        return query;
    }

    private static List<NominatimSearchResult> parseNominatimResponse(String jsonStr) {
        List<NominatimSearchResult> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(jsonStr);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String displayName = obj.optString("display_name", "");
                double lat = obj.optDouble("lat", 0.0);
                double lon = obj.optDouble("lon", 0.0);
                String category = obj.optString("class", "place");
                String type = obj.optString("type", "location");

                NominatimSearchResult item = new NominatimSearchResult(displayName, lat, lon, category, type);
                list.add(item);
            }
        } catch (Exception ignored) {}
        return list;
    }
}
