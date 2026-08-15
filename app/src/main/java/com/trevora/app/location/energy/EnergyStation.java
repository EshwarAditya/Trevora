package com.trevora.app.location.energy;

/**
 * Model representing a nearby Petrol Pump / Gas Station or EV Charging Station.
 */
public class EnergyStation {

    public static final String TYPE_PETROL_PUMP = "PETROL_PUMP";
    public static final String TYPE_EV_CHARGING = "EV_CHARGING";

    public String id;
    public String name;
    public String stationType;          // PETROL_PUMP or EV_CHARGING
    public double latitude;
    public double longitude;
    public double distanceKm;
    public int travelTimeMins;
    public String availability;         // "Available", "3/4 Ports Free", "Open 24x7", "In Use"
    public String connectorType;        // Petrol/Diesel, CCS2, Type 2, CHAdeMO
    public String address;

    public EnergyStation() {}

    public EnergyStation(String id, String name, String stationType, double latitude, double longitude,
                         double distanceKm, int travelTimeMins, String availability, String connectorType, String address) {
        this.id = id;
        this.name = name;
        this.stationType = stationType;
        this.latitude = latitude;
        this.longitude = longitude;
        this.distanceKm = distanceKm;
        this.travelTimeMins = travelTimeMins;
        this.availability = availability;
        this.connectorType = connectorType;
        this.address = address;
    }

    public boolean isEVStation() {
        return TYPE_EV_CHARGING.equalsIgnoreCase(stationType);
    }
}
