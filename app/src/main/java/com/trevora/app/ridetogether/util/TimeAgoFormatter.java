package com.trevora.app.ridetogether.util;

import java.util.Locale;

/**
 * Formats timestamps into human-readable "Last seen X ago" strings for Ride Together participants.
 */
public class TimeAgoFormatter {

    public static String formatLastSeen(long timestampMs) {
        if (timestampMs <= 0) return "Last seen recently";

        long diffMs = System.currentTimeMillis() - timestampMs;
        if (diffMs < 0) diffMs = 0;

        long seconds = diffMs / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;

        if (seconds < 15) {
            return "Active just now";
        } else if (seconds < 60) {
            return String.format(Locale.getDefault(), "Last seen %d sec ago", seconds);
        } else if (minutes < 60) {
            return String.format(Locale.getDefault(), "Last seen %d min ago", minutes);
        } else if (hours < 24) {
            return String.format(Locale.getDefault(), "Last seen %d hr ago", hours);
        } else {
            return "Last seen > 1 day ago";
        }
    }
}
