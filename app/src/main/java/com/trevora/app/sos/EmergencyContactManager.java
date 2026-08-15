package com.trevora.app.sos;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.preference.PreferenceManager;
import android.telephony.SmsManager;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;
import android.util.Log;

/**
 * Manager responsible for emergency contacts storage, device battery & network metrics collection,
 * SOS payload compilation, and SMS dispatching.
 */
public class EmergencyContactManager {

    private static final String TAG = "EmergencyContactManager";
    private static final String PREF_EMERGENCY_CONTACTS = "pref_emergency_contacts";

    public static void saveEmergencyContacts(Context context, List<String> phoneNumbers) {
        if (context == null) return;
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        String joined = phoneNumbers != null ? TextUtils.join(",", phoneNumbers) : "";
        prefs.edit().putString(PREF_EMERGENCY_CONTACTS, joined).apply();
    }

    public static List<String> getEmergencyContacts(Context context) {
        if (context == null) return new ArrayList<>();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        String joined = prefs.getString(PREF_EMERGENCY_CONTACTS, "112,108");
        if (joined.isEmpty()) return new ArrayList<>();
        return new ArrayList<>(Arrays.asList(joined.split(",")));
    }

    public static int getBatteryPercentage(Context context) {
        if (context == null) return 100;
        try {
            IntentFilter iFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent batteryStatus = context.registerReceiver(null, iFilter);
            if (batteryStatus != null) {
                int level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    return Math.round((level / (float) scale) * 100.0f);
                }
            }
        } catch (Exception ignored) {}
        return -1; // Battery reading unavailable
    }

    public static String getNetworkStatus(Context context) {
        if (context == null) return "Offline";
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkCapabilities capabilities = cm.getNetworkCapabilities(cm.getActiveNetwork());
                if (capabilities != null) {
                    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        return "WiFi Active";
                    } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        return "Mobile Cellular (4G/5G)";
                    }
                }
            }
        } catch (Exception ignored) {}
        return "Unavailable";
    }

    public static String buildSosMessagePayload(double lat, double lon, String address, String tripName, int batteryLevel, String networkType) {
        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f",
                lat, lon, lat, lon);

        String batteryStr = batteryLevel >= 0 ? (batteryLevel + "%") : "Unavailable";
        String netStr = networkType != null && !networkType.isEmpty() ? networkType : "Unavailable";

        return String.format(Locale.US,
                "🚨 EMERGENCY SOS ALERT!\nI need immediate assistance!\n📍 Location: %s\n🌐 Coordinates: %.6f, %.6f\n🗺️ OpenStreetMap: %s\n🔋 Battery: %s\n📶 Network: %s\n🚗 Active Trip: %s",
                address != null && !address.isEmpty() ? address : "Coordinates " + lat + ", " + lon,
                lat, lon, osmUrl, batteryStr, netStr,
                tripName != null && !tripName.isEmpty() ? tripName : "No Active Trip");
    }

    public static boolean sendSmsBroadcast(Context context, List<String> recipients, String messagePayload) {
        if (context == null || recipients == null || recipients.isEmpty()) return false;

        // Verify SEND_SMS permission is granted
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "SEND_SMS runtime permission is NOT granted. Cannot send emergency SMS alert.");
            return false;
        }

        try {
            SmsManager smsManager = SmsManager.getDefault();
            boolean success = false;
            for (String number : recipients) {
                if (number != null && !number.trim().isEmpty()) {
                    ArrayList<String> parts = smsManager.divideMessage(messagePayload);
                    smsManager.sendMultipartTextMessage(number.trim(), null, parts, null, null);
                    success = true;
                }
            }
            return success;
        } catch (Exception e) {
            Log.e(TAG, "Failed to send emergency SMS text message", e);
            return false;
        }
    }
}
