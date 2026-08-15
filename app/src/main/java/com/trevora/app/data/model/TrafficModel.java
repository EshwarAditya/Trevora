package com.trevora.app.data.model;

import java.util.UUID;

/**
 * Model class representing traffic congestion segments and road incident alerts.
 * Designed for pluggable traffic integration (congestion levels, delay estimates,
 * speed multipliers, incident categories).
 */
public class TrafficModel {

    public enum CongestionLevel {
        SMOOTH,
        MODERATE,
        HEAVY,
        SEVERELY_CONGESTED
    }

    public enum IncidentType {
        NONE,
        ACCIDENT,
        ROAD_WORK,
        CLOSURE,
        CONSTRUCTION,
        HAZARD
    }

    private String id;
    private String segmentId;
    private double startLatitude;
    private double startLongitude;
    private double endLatitude;
    private double endLongitude;
    private CongestionLevel congestionLevel;
    private IncidentType incidentType;
    private int delaySeconds;
    private double speedMultiplier; // 1.0 = normal, 0.5 = 50% speed
    private String description;

    public TrafficModel() {
        this.id = UUID.randomUUID().toString();
        this.congestionLevel = CongestionLevel.SMOOTH;
        this.incidentType = IncidentType.NONE;
        this.delaySeconds = 0;
        this.speedMultiplier = 1.0;
        this.description = "Smooth traffic flow";
    }

    public TrafficModel(String segmentId, double startLat, double startLon, double endLat, double endLon,
                        CongestionLevel congestionLevel, IncidentType incidentType, int delaySeconds, double speedMultiplier, String description) {
        this.id = UUID.randomUUID().toString();
        this.segmentId = segmentId;
        this.startLatitude = startLat;
        this.startLongitude = startLon;
        this.endLatitude = endLat;
        this.endLongitude = endLon;
        this.congestionLevel = congestionLevel != null ? congestionLevel : CongestionLevel.SMOOTH;
        this.incidentType = incidentType != null ? incidentType : IncidentType.NONE;
        this.delaySeconds = delaySeconds;
        this.speedMultiplier = speedMultiplier > 0 ? speedMultiplier : 1.0;
        this.description = description != null ? description : "";
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSegmentId() { return segmentId; }
    public void setSegmentId(String segmentId) { this.segmentId = segmentId; }

    public double getStartLatitude() { return startLatitude; }
    public void setStartLatitude(double startLatitude) { this.startLatitude = startLatitude; }

    public double getStartLongitude() { return startLongitude; }
    public void setStartLongitude(double startLongitude) { this.startLongitude = startLongitude; }

    public double getEndLatitude() { return endLatitude; }
    public void setEndLatitude(double endLatitude) { this.endLatitude = endLatitude; }

    public double getEndLongitude() { return endLongitude; }
    public void setEndLongitude(double endLongitude) { this.endLongitude = endLongitude; }

    public CongestionLevel getCongestionLevel() { return congestionLevel; }
    public void setCongestionLevel(CongestionLevel congestionLevel) { this.congestionLevel = congestionLevel; }

    public IncidentType getIncidentType() { return incidentType; }
    public void setIncidentType(IncidentType incidentType) { this.incidentType = incidentType; }

    public int getDelaySeconds() { return delaySeconds; }
    public void setDelaySeconds(int delaySeconds) { this.delaySeconds = delaySeconds; }

    public double getSpeedMultiplier() { return speedMultiplier; }
    public void setSpeedMultiplier(double speedMultiplier) { this.speedMultiplier = speedMultiplier; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
