package com.trevora.app.pharmacies;

/**
 * Model representing a nearby pharmacy or medical shop retrieved from OpenStreetMap Overpass API.
 */
public class PharmacyPlace {

    public String id;
    public String name;
    public double latitude;
    public double longitude;
    public double distanceKm;
    public String address;
    public String phone;
    public String openingHours;
    public boolean is24Hours;

    public PharmacyPlace() {}

    public PharmacyPlace(String id, String name, double latitude, double longitude) {
        this.id = id;
        this.name = name != null && !name.isEmpty() ? name : "Nearby Pharmacy";
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = "Address available on map";
        this.phone = "";
        this.openingHours = "24 Hours / Open";
        this.is24Hours = true;
    }
}
