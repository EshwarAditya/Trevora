package com.trevora.app.restaurants;

/**
 * Model representing a nearby restaurant retrieved from OpenStreetMap Overpass API.
 */
public class RestaurantPlace {

    public String id;
    public String name;
    public String cuisine;
    public double latitude;
    public double longitude;
    public double distanceKm;
    public String rating;
    public String address;
    public String phone;
    public String website;
    public String openingHours;

    public RestaurantPlace() {}

    public RestaurantPlace(String id, String name, double latitude, double longitude) {
        this.id = id;
        this.name = name != null && !name.isEmpty() ? name : "Nearby Restaurant";
        this.latitude = latitude;
        this.longitude = longitude;
        this.cuisine = "Indian & Multi-Cuisine";
        this.rating = "4.2 ⭐";
        this.address = "Address available on map";
        this.phone = "";
        this.website = "";
        this.openingHours = "11:00 AM - 11:00 PM";
    }
}
