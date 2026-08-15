package com.trevora.app.hotels;

/**
 * Model representing a nearby hotel retrieved from OpenStreetMap Overpass API.
 */
public class HotelPlace {

    public String id;
    public String name;
    public double latitude;
    public double longitude;
    public double distanceKm;
    public String stars;
    public String address;
    public String phone;
    public String website;
    public String openingHours;

    public HotelPlace() {}

    public HotelPlace(String id, String name, double latitude, double longitude) {
        this.id = id;
        this.name = name != null && !name.isEmpty() ? name : "Nearby Hotel";
        this.latitude = latitude;
        this.longitude = longitude;
        this.stars = "3.5 ⭐";
        this.address = "Address available on map";
        this.phone = "";
        this.website = "";
        this.openingHours = "24 Hours";
    }
}
