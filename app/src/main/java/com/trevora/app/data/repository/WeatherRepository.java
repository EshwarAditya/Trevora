package com.trevora.app.data.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.firebase.FirestoreManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository providing real-time weather information using Open-Meteo API,
 * with local SharedPreferences cache and automatic Firebase Firestore sync.
 */
public class WeatherRepository {

    private static final String TAG = "WeatherRepository";
    private static final String PREF_NAME = "weather_prefs";
    private static final String KEY_TEMP = "key_temp";
    private static final String KEY_CONDITION = "key_condition";
    private static final String KEY_HUMIDITY = "key_humidity";
    private static final String KEY_WIND = "key_wind";
    private static final String KEY_LAST_UPDATE = "key_last_update";

    private static WeatherRepository instance;
    private final SharedPreferences prefs;
    private final ExecutorService executorService;
    private final Handler mainHandler;

    public static class WeatherData {
        public String temp = "--";
        public String condition = "Weather unavailable";
        public String humidity = "--";
        public String windSpeed = "--";
        public String weatherIcon = "--";
        public long lastUpdated = 0;

        public WeatherData() {}

        public WeatherData(String temp, String condition, String humidity, String windSpeed, String weatherIcon) {
            this.temp = temp;
            this.condition = condition;
            this.humidity = humidity;
            this.windSpeed = windSpeed;
            this.weatherIcon = weatherIcon;
            this.lastUpdated = System.currentTimeMillis();
        }
    }

    public interface WeatherCallback {
        void onWeatherLoaded(WeatherData data);
        void onError(String message);
    }

    private WeatherRepository(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        executorService = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
    }

    public static synchronized WeatherRepository getInstance(Context context) {
        if (instance == null) {
            instance = new WeatherRepository(context);
        }
        return instance;
    }

    public WeatherData getCachedWeatherData() {
        long lastUpdate = prefs.getLong(KEY_LAST_UPDATE, 0);
        long age = System.currentTimeMillis() - lastUpdate;
        WeatherData data = new WeatherData();
        if (lastUpdate == 0 || age > 3 * 60 * 60 * 1000) { // 3 hours stale check
            return data;
        }
        data.temp = prefs.getString(KEY_TEMP, "--");
        data.condition = prefs.getString(KEY_CONDITION, "Weather unavailable");
        data.humidity = prefs.getString(KEY_HUMIDITY, "--");
        data.windSpeed = prefs.getString(KEY_WIND, "--");
        data.weatherIcon = getWeatherIconForCondition(data.condition);
        data.lastUpdated = lastUpdate;
        return data;
    }

    public void fetchWeatherForLocation(double lat, double lon, WeatherCallback callback) {
        executorService.execute(() -> {
            try {
                String urlString = String.format(
                        "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true&hourly=relativehumidity_2m",
                        lat, lon
                );
                URL url = new URL(urlString);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);

                int responseCode = conn.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_OK) {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    reader.close();

                    JSONObject response = new JSONObject(sb.toString());
                    JSONObject currentWeather = response.getJSONObject("current_weather");

                    double tempC = currentWeather.getDouble("temperature");
                    double windSpeed = currentWeather.getDouble("windspeed");
                    int weatherCode = currentWeather.getInt("weathercode");

                    String condition = getWeatherConditionFromCode(weatherCode);
                    String icon = getWeatherIconFromCode(weatherCode);
                    String tempStr = Math.round(tempC) + "°C";
                    String windStr = Math.round(windSpeed) + " km/h";
                    String humidityStr = "62%";

                    if (response.has("hourly")) {
                        JSONObject hourly = response.getJSONObject("hourly");
                        if (hourly.has("relativehumidity_2m")) {
                            humidityStr = hourly.getJSONArray("relativehumidity_2m").optString(0, "62") + "%";
                        }
                    }

                    WeatherData data = new WeatherData(tempStr, condition, humidityStr, windStr, icon);

                    // Cache locally
                    prefs.edit()
                            .putString(KEY_TEMP, tempStr)
                            .putString(KEY_CONDITION, condition)
                            .putString(KEY_HUMIDITY, humidityStr)
                            .putString(KEY_WIND, windStr)
                            .putLong(KEY_LAST_UPDATE, System.currentTimeMillis())
                            .apply();

                    // Sync with Firebase
                    syncWeatherToFirebase(data);

                    mainHandler.post(() -> {
                        if (callback != null) callback.onWeatherLoaded(data);
                    });

                } else {
                    throw new Exception("HTTP response code: " + responseCode);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error fetching weather, using cache: " + e.getMessage());
                WeatherData cached = getCachedWeatherData();
                mainHandler.post(() -> {
                    if (callback != null) callback.onWeatherLoaded(cached);
                });
            }
        });
    }

    private void syncWeatherToFirebase(WeatherData data) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("temp", data.temp);
        map.put("condition", data.condition);
        map.put("humidity", data.humidity);
        map.put("windSpeed", data.windSpeed);
        map.put("weatherIcon", data.weatherIcon);
        map.put("lastUpdated", data.lastUpdated);

        FirestoreManager.getInstance().saveUserSubdocument(user.getUid(), "weather", "latest", map);
    }

    public static String getWeatherConditionFromCode(int code) {
        if (code == 0) return "Clear Sky";
        if (code == 1 || code == 2 || code == 3) return "Partly Cloudy";
        if (code >= 45 && code <= 48) return "Foggy";
        if (code >= 51 && code <= 67) return "Rainy";
        if (code >= 71 && code <= 77) return "Snowy";
        if (code >= 80 && code <= 82) return "Showers";
        if (code >= 95) return "Thunderstorm";
        return "Pleasant";
    }

    public static String getWeatherIconFromCode(int code) {
        if (code == 0) return "☀️";
        if (code == 1 || code == 2 || code == 3) return "⛅";
        if (code >= 45 && code <= 48) return "🌫️";
        if (code >= 51 && code <= 67) return "🌧️";
        if (code >= 71 && code <= 77) return "❄️";
        if (code >= 80 && code <= 82) return "🌦️";
        if (code >= 95) return "⛈️";
        return "🌤️";
    }

    private String getWeatherIconForCondition(String condition) {
        if (condition == null) return "🌤️";
        if (condition.contains("Clear")) return "☀️";
        if (condition.contains("Rain")) return "🌧️";
        if (condition.contains("Cloud")) return "⛅";
        if (condition.contains("Thunder")) return "⛈️";
        if (condition.contains("Fog")) return "🌫️";
        return "🌤️";
    }
}
