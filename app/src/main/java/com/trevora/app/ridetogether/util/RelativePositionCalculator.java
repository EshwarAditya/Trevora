package com.trevora.app.ridetogether.util;

import android.location.Location;

import java.util.List;
import java.util.Locale;

/**
 * Utility for calculating relative positions ("350 m ahead", "1.1 km behind")
 * between riders along an active route with geographic fallback.
 */
public class RelativePositionCalculator {

    public static class RelativePositionResult {
        public final double distanceMeters;
        public final boolean isAhead;
        public final String formattedText;

        public RelativePositionResult(double distanceMeters, boolean isAhead, String formattedText) {
            this.distanceMeters = distanceMeters;
            this.isAhead = isAhead;
            this.formattedText = formattedText;
        }
    }

    /**
     * Calculates relative position between user location and target rider location.
     * Prefers route distance when route points are available.
     */
    public static RelativePositionResult calculateRelativePosition(
            Location userLoc,
            Location targetLoc,
            List<Location> routePoints) {

        if (userLoc == null || targetLoc == null) {
            return new RelativePositionResult(0, true, "Location unavailable");
        }

        // Direct geographic distance
        float[] geoResults = new float[2];
        Location.distanceBetween(
                userLoc.getLatitude(), userLoc.getLongitude(),
                targetLoc.getLatitude(), targetLoc.getLongitude(),
                geoResults
        );
        double directDistanceMeters = geoResults[0];
        float bearingToTarget = geoResults[1];

        if (directDistanceMeters < 30.0) {
            return new RelativePositionResult(directDistanceMeters, true, "Nearby (< 30 m)");
        }

        // 1. Try Route-based calculation if route points exist
        if (routePoints != null && routePoints.size() >= 2) {
            int userIdx = findClosestRouteIndex(userLoc, routePoints);
            int targetIdx = findClosestRouteIndex(targetLoc, routePoints);

            if (userIdx >= 0 && targetIdx >= 0 && userIdx != targetIdx) {
                boolean isAhead = targetIdx > userIdx;
                double routeDistance = 0.0;

                int start = Math.min(userIdx, targetIdx);
                int end = Math.max(userIdx, targetIdx);

                for (int i = start; i < end; i++) {
                    routeDistance += routePoints.get(i).distanceTo(routePoints.get(i + 1));
                }

                String formatted = formatDistanceText(routeDistance, isAhead);
                return new RelativePositionResult(routeDistance, isAhead, formatted);
            }
        }

        // 2. Geographic fallback based on bearing relative to user bearing/heading
        float userHeading = userLoc.hasBearing() ? userLoc.getBearing() : 0.0f;
        float angleDiff = Math.abs(normalizeAngle(bearingToTarget - userHeading));

        boolean isAhead = angleDiff <= 90.0f;
        String formatted = formatDistanceText(directDistanceMeters, isAhead);
        return new RelativePositionResult(directDistanceMeters, isAhead, formatted);
    }

    private static int findClosestRouteIndex(Location loc, List<Location> routePoints) {
        int closestIdx = -1;
        float minDistance = Float.MAX_VALUE;

        for (int i = 0; i < routePoints.size(); i++) {
            float dist = loc.distanceTo(routePoints.get(i));
            if (dist < minDistance) {
                minDistance = dist;
                closestIdx = i;
            }
        }
        return closestIdx;
    }

    private static float normalizeAngle(float angle) {
        angle = angle % 360;
        if (angle > 180) angle -= 360;
        if (angle < -180) angle += 360;
        return angle;
    }

    private static String formatDistanceText(double distanceMeters, boolean isAhead) {
        String direction = isAhead ? "ahead" : "behind";
        if (distanceMeters < 1000) {
            return String.format(Locale.getDefault(), "%d m %s", Math.round(distanceMeters), direction);
        } else {
            return String.format(Locale.getDefault(), "%.1f km %s", distanceMeters / 1000.0, direction);
        }
    }
}
