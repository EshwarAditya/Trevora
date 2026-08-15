package com.trevora.app.data.model;

import java.util.Calendar;

/**
 * Placeholder architecture for real-time and predictive Tourist Place Crowd Level analysis.
 * Evaluates time of day, day of week, and historical popularity metrics to estimate current crowd density.
 */
public class CrowdLevelManager {

    public static final String CROWD_LOW = "Low Crowd 🟢 (Estimated)";
    public static final String CROWD_MODERATE = "Moderate Crowd 👥 (Estimated)";
    public static final String CROWD_HIGH = "Peak Hours 🔴 (Estimated)";
    public static final String CROWD_UNAVAILABLE = "Crowd information unavailable";

    public static String getEstimatedCrowdLevel(TouristPlace place) {
        if (place == null) return CROWD_UNAVAILABLE;

        Calendar calendar = Calendar.getInstance();
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK);

        boolean isWeekend = (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY);

        if (hour < 10 || hour >= 18) {
            return CROWD_LOW;
        } else if (hour >= 11 && hour <= 16 && isWeekend) {
            return CROWD_HIGH;
        } else {
            return CROWD_MODERATE;
        }
    }
}
