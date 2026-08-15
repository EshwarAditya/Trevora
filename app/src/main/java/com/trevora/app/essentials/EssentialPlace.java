package com.trevora.app.essentials;

/**
 * Model representing a nearby essential place retrieved from OpenStreetMap Overpass API.
 * Categories: Hotels, Restaurants, Hospitals, Medical Shops, Fuel Stations, EV Charging Stations,
 * ATMs, Police Stations, Bus Stops, Railway Stations, Parking, Public Toilets.
 */
public class EssentialPlace {

    public String id;
    public String name;
    public String categoryKey;
    public String categoryDisplayName;
    public double latitude;
    public double longitude;
    public double distanceKm;
    public String address;
    public String phone;
    public String website;
    public String openingHours;

    public EssentialPlace() {}

    public EssentialPlace(String id, String name, String categoryKey, String categoryDisplayName, double latitude, double longitude) {
        this.id = id;
        this.name = name != null && !name.isEmpty() ? name : "Nearby " + categoryDisplayName;
        this.categoryKey = categoryKey;
        this.categoryDisplayName = categoryDisplayName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = "Address available on map";
        this.phone = "";
        this.website = "";
        this.openingHours = "Open";
    }
}
