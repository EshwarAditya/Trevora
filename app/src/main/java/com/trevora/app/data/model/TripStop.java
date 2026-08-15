package com.trevora.app.data.model;

import java.util.UUID;

/**
 * Data model for a Multi-Stop trip waypoint in Trevora.
 * Stores stop number, location name, coordinates, segment distance/ETA,
 * visited status, and skipped status.
 */
public class TripStop {

    private String id;
    private String name;
    private double latitude;
    private double longitude;
    private int stopNumber;
    private double segmentDistanceKm;
    private int segmentEtaMinutes;
    private String etaTimeFormatted;
    private boolean isVisited;
    private boolean isSkipped;

    public TripStop() {
        this.id = UUID.randomUUID().toString();
        this.isVisited = false;
        this.isSkipped = false;
        this.etaTimeFormatted = "00:00";
    }

    public TripStop(String name, double latitude, double longitude, int stopNumber) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.stopNumber = stopNumber;
        this.isVisited = false;
        this.isSkipped = false;
        this.etaTimeFormatted = "00:00";
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public int getStopNumber() {
        return stopNumber;
    }

    public void setStopNumber(int stopNumber) {
        this.stopNumber = stopNumber;
    }

    public double getSegmentDistanceKm() {
        return segmentDistanceKm;
    }

    public void setSegmentDistanceKm(double segmentDistanceKm) {
        this.segmentDistanceKm = segmentDistanceKm;
    }

    public int getSegmentEtaMinutes() {
        return segmentEtaMinutes;
    }

    public void setSegmentEtaMinutes(int segmentEtaMinutes) {
        this.segmentEtaMinutes = segmentEtaMinutes;
    }

    public String getEtaTimeFormatted() {
        return etaTimeFormatted;
    }

    public void setEtaTimeFormatted(String etaTimeFormatted) {
        this.etaTimeFormatted = etaTimeFormatted;
    }

    public boolean isVisited() {
        return isVisited;
    }

    public void setVisited(boolean visited) {
        isVisited = visited;
    }

    public boolean isSkipped() {
        return isSkipped;
    }

    public void setSkipped(boolean skipped) {
        isSkipped = skipped;
    }
}
