package com.trevora.app.search;

/**
 * Model representing a geocoded location result returned by OpenStreetMap (Nominatim API).
 */
public class NominatimSearchResult {

    public String displayName;
    public String title;
    public String address;
    public double lat;
    public double lon;
    public String category;
    public String type;

    public NominatimSearchResult() {}

    public NominatimSearchResult(String displayName, double lat, double lon, String category, String type) {
        this.displayName = displayName;
        this.lat = lat;
        this.lon = lon;
        this.category = category;
        this.type = type;

        extractTitleAndAddress(displayName);
    }

    public void extractTitleAndAddress(String rawDisplayName) {
        if (rawDisplayName == null || rawDisplayName.isEmpty()) {
            this.title = "Selected Location";
            this.address = "";
            return;
        }

        String[] parts = rawDisplayName.split(",", 2);
        this.title = parts[0].trim();
        this.address = parts.length > 1 ? parts[1].trim() : parts[0].trim();
    }

    @Override
    public String toString() {
        return title != null ? title : displayName;
    }
}
