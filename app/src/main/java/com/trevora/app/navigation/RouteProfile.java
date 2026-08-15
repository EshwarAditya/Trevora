package com.trevora.app.navigation;

/**
 * Model representing navigation routing profiles and user preferences:
 * Transport Modes (Driving, Walking, Cycling), Route Types (Fastest, Shortest, Scenic, EV Friendly),
 * and Avoidance rules (Avoid Highways, Avoid Tolls).
 */
public class RouteProfile {

    public static final String MODE_DRIVING = "Driving";
    public static final String MODE_WALKING = "Walking";
    public static final String MODE_CYCLING = "Cycling";

    public static final String TYPE_FASTEST     = "Fastest Route";
    public static final String TYPE_SHORTEST    = "Shortest Route";
    public static final String TYPE_SCENIC      = "Scenic Route";
    public static final String TYPE_EV_FRIENDLY = "EV Friendly Route";

    public String transportMode = MODE_DRIVING;
    public String routeType = TYPE_FASTEST;
    public boolean avoidHighways = false;
    public boolean avoidTolls = false;

    public RouteProfile() {}

    public RouteProfile(String transportMode, String routeType, boolean avoidHighways, boolean avoidTolls) {
        this.transportMode = transportMode != null ? transportMode : MODE_DRIVING;
        this.routeType = routeType != null ? routeType : TYPE_FASTEST;
        this.avoidHighways = avoidHighways;
        this.avoidTolls = avoidTolls;
    }
}
