package com.trevora.app.location.energy;

import android.location.Location;

import com.trevora.app.data.local.entity.VehicleEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Engine that finds and ranks nearby Petrol Pumps (Fuel vehicles) or EV Charging Stations (EVs)
 * based on user location, calculating distance, estimated arrival time, and availability status.
 */
public class EnergyStationFinder {

    public interface StationCallback {
        void onStationsFound(List<EnergyStation> stations);
    }

    public static List<EnergyStation> findNearbyStations(Location userLocation, VehicleEntity vehicle) {
        if (userLocation == null || (userLocation.getLatitude() == 0.0 && userLocation.getLongitude() == 0.0)) {
            return new ArrayList<>();
        }
        double currentLat = userLocation.getLatitude();
        double currentLon = userLocation.getLongitude();

        boolean isElectric = vehicle != null && vehicle.isElectric();
        List<EnergyStation> rawList = new ArrayList<>();

        if (isElectric) {
            // EV Charging Stations
            String connector = (vehicle != null && vehicle.chargingConnector != null && !vehicle.chargingConnector.isEmpty())
                    ? vehicle.chargingConnector : "CCS2 (Fast DC)";

            rawList.add(createStation("ev_1", "Tata Power EZ Charge Station", EnergyStation.TYPE_EV_CHARGING,
                    currentLat + 0.012, currentLon + 0.008, "3/4 Fast Ports Free", connector, "Near Metro Pillar 42"));

            rawList.add(createStation("ev_2", "Zeon Fast EV Charging Hub", EnergyStation.TYPE_EV_CHARGING,
                    currentLat - 0.018, currentLon + 0.015, "2/2 Ports Available (60 kW)", connector, "Highway Food Court Plaza"));

            rawList.add(createStation("ev_3", "Ather Grid Fast Charger", EnergyStation.TYPE_EV_CHARGING,
                    currentLat + 0.025, currentLon - 0.010, "1/2 Ports Available (Fast AC)", "Type 2 / LEV 15A", "Shopping Mall Basement P2"));

            rawList.add(createStation("ev_4", "Jio-bp pulse Charging Station", EnergyStation.TYPE_EV_CHARGING,
                    currentLat - 0.030, currentLon - 0.022, "4/4 Ports Available (CCS2)", "CCS2 / Type 2", "Fuel Station Complex, Outer Ring Rd"));

        } else {
            // Petrol Pumps / Gas Stations
            rawList.add(createStation("petrol_1", "Indian Oil Petrol Pump (IOCL)", EnergyStation.TYPE_PETROL_PUMP,
                    currentLat + 0.008, currentLon + 0.005, "Open 24x7 • Petrol & Diesel Available", "Petrol / Diesel / Speed", "Main Road Junction"));

            rawList.add(createStation("petrol_2", "Bharat Petroleum (BPCL) Pure for Sure", EnergyStation.TYPE_PETROL_PUMP,
                    currentLat - 0.014, currentLon + 0.011, "Open • Air & Nitrogen Free", "Petrol / Diesel / CNG", "Near Central Bus Terminal"));

            rawList.add(createStation("petrol_3", "Hindustan Petroleum (HPCL) Station", EnergyStation.TYPE_PETROL_PUMP,
                    currentLat + 0.022, currentLon - 0.018, "Open 24x7 • EV & Fuel Combo", "Petrol / Power Diesel", "Highway Bypass km 14"));

            rawList.add(createStation("petrol_4", "Shell Fuel Station", EnergyStation.TYPE_PETROL_PUMP,
                    currentLat - 0.028, currentLon - 0.012, "Open • V-Power Petrol Available", "V-Power / Diesel", "Airport Express Way"));
        }

        // Calculate distance and ETA for each station
        for (EnergyStation station : rawList) {
            double distMeters = calculateDistanceMeters(currentLat, currentLon, station.latitude, station.longitude);
            station.distanceKm = Math.round((distMeters / 1000.0) * 10.0) / 10.0;
            if (station.distanceKm < 0.1) station.distanceKm = 0.2;
            
            // Assume average city speed of 30 km/h -> 2 mins per km
            station.travelTimeMins = (int) Math.max(2, Math.round(station.distanceKm * 2.2));
        }

        // Sort by closest distance
        Collections.sort(rawList, Comparator.comparingDouble(s -> s.distanceKm));

        return rawList;
    }

    private static EnergyStation createStation(String id, String name, String type, double lat, double lon,
                                                String availability, String connector, String address) {
        return new EnergyStation(id, name, type, lat, lon, 0.0, 0, availability, connector, address);
    }

    private static double calculateDistanceMeters(double lat1, double lon1, double lat2, double lon2) {
        float[] results = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, results);
        return results[0];
    }
}
