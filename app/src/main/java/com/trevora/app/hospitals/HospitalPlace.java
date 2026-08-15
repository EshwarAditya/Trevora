package com.trevora.app.hospitals;

/**
 * Model representing a nearby hospital or clinic retrieved from OpenStreetMap Overpass API.
 */
public class HospitalPlace {

    public String id;
    public String name;
    public double latitude;
    public double longitude;
    public double distanceKm;
    public String emergency;
    public boolean isEmergency247;
    public String address;
    public String phone;
    public String openingHours;

    public HospitalPlace() {}

    public HospitalPlace(String id, String name, double latitude, double longitude) {
        this.id = id;
        this.name = name != null && !name.isEmpty() ? name : "Nearby Hospital";
        this.latitude = latitude;
        this.longitude = longitude;
        this.emergency = "🚨 24/7 Emergency & Trauma Unit";
        this.isEmergency247 = true;
        this.address = "Address available on map";
        this.phone = "";
        this.openingHours = "24 Hours Open";
    }
}
