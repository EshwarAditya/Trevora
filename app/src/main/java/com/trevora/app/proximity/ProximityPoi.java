package com.trevora.app.proximity;

/**
 * Model representing a point of interest (Tourist Place, Restaurant, Hotel, Hospital,
 * Medical Shop, Fuel Station, EV Charging Station) for en-route 500-meter proximity monitoring.
 */
public class ProximityPoi {

    public String id;
    public String name;
    public String category; // "Tourist Place", "Restaurant", "Hotel", "Hospital", "Medical Shop", "Fuel Station", "EV Station"
    public double latitude;
    public double longitude;
    public String address;
    public String iconEmoji;
    public long lastDismissedMs;

    public ProximityPoi() {}

    public ProximityPoi(String id, String name, String category, double latitude, double longitude, String address, String iconEmoji) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address != null ? address : "";
        this.iconEmoji = iconEmoji != null ? iconEmoji : "📍";
        this.lastDismissedMs = 0;
    }
}
