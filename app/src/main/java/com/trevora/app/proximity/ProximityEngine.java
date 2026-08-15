package com.trevora.app.proximity;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Engine monitoring user GPS position against nearby POIs (Tourist Places, Restaurants, Hotels,
 * Hospitals, Medical Shops, Fuel, EV Charging) and firing alerts when within 500 meters.
 */
public class ProximityEngine {

    public interface OnProximityAlertListener {
        void onProximityAlert(ProximityPoi poi, double distanceMeters);
    }

    private static final double PROXIMITY_THRESHOLD_METERS = 500.0;
    private static final long DISMISS_SUPPRESSION_MS = 10 * 60 * 1000; // 10 minutes

    private final List<ProximityPoi> poiDatabase = new ArrayList<>();
    private OnProximityAlertListener listener;
    private boolean isMonitoring = false;

    public ProximityEngine() {
        populateDefaultPois();
    }

    public void setListener(OnProximityAlertListener listener) {
        this.listener = listener;
    }

    public void startMonitoring() {
        this.isMonitoring = true;
    }

    public void stopMonitoring() {
        this.isMonitoring = false;
    }

    public void onLocationUpdated(double currentLat, double currentLon) {
        if (!isMonitoring || currentLat == 0.0 || currentLon == 0.0) return;

        GeoPoint userPoint = new GeoPoint(currentLat, currentLon);
        long now = System.currentTimeMillis();

        for (ProximityPoi poi : poiDatabase) {
            if (now - poi.lastDismissedMs < DISMISS_SUPPRESSION_MS) continue;

            GeoPoint poiPoint = new GeoPoint(poi.latitude, poi.longitude);
            double distanceMeters = userPoint.distanceToAsDouble(poiPoint);

            if (distanceMeters <= PROXIMITY_THRESHOLD_METERS) {
                if (listener != null) {
                    listener.onProximityAlert(poi, distanceMeters);
                }
                break; // Trigger one alert per update cycle
            }
        }
    }

    public void ignorePoi(ProximityPoi poi) {
        if (poi != null) {
            poi.lastDismissedMs = System.currentTimeMillis();
        }
    }

    private void populateDefaultPois() {
        // Tourist Places
        poiDatabase.add(new ProximityPoi("poi_tourist_1", "Golconda Fort & Ramparts", "Tourist Place", 17.3833, 78.4011, "Ibrahim Bagh, Hyderabad", "🏛️"));
        poiDatabase.add(new ProximityPoi("poi_tourist_2", "Charminar Monument", "Tourist Place", 17.3616, 78.4747, "Old City, Hyderabad", "🕌"));
        poiDatabase.add(new ProximityPoi("poi_tourist_3", "Hussain Sagar Lake & Buddha Statue", "Tourist Place", 17.4239, 78.4738, "Necklace Road, Hyderabad", "⛵"));

        // Restaurants
        poiDatabase.add(new ProximityPoi("poi_rest_1", "Paradise Biryani Hub", "Restaurant", 17.4412, 78.3499, "Gachibowli Main Rd, Hyderabad", "🍽️"));
        poiDatabase.add(new ProximityPoi("poi_rest_2", "Bawarchi Grand Dining", "Restaurant", 17.4062, 78.4982, "RTC X Roads, Hyderabad", "🍲"));

        // Hotels
        poiDatabase.add(new ProximityPoi("poi_hotel_1", "Novotel Airport Resort", "Hotel", 17.3912, 78.4891, "Banjara Hills, Hyderabad", "🏨"));

        // Hospitals & Pharmacies
        poiDatabase.add(new ProximityPoi("poi_hosp_1", "Apollo Multi-Specialty Hospital", "Hospital", 17.4156, 78.4124, "Jubilee Hills, Hyderabad", "🏥"));
        poiDatabase.add(new ProximityPoi("poi_med_1", "Apollo Pharmacy 24/7", "Medical Shop", 17.4160, 78.4130, "Jubilee Hills, Hyderabad", "💊"));

        // Fuel & EV Stations
        poiDatabase.add(new ProximityPoi("poi_fuel_1", "HP Petrol Station", "Fuel Station", 17.4390, 78.3510, "Gachibowli, Hyderabad", "⛽"));
        poiDatabase.add(new ProximityPoi("poi_ev_1", "Tata Power EZ Charge Station", "EV Station", 17.4395, 78.3520, "Gachibowli, Hyderabad", "⚡"));
    }
}
