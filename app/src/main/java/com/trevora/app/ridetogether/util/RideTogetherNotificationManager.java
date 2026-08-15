package com.trevora.app.ridetogether.util;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.trevora.app.R;
import com.trevora.app.ridetogether.ui.RideTogetherActivity;

/**
 * Utility managing local notifications for Ride Together group events
 * (Join, Leave, Ride Start, Participant Arrival, and Ride Complete).
 */
public class RideTogetherNotificationManager {

    public static final String CHANNEL_ID = "trevora_ride_together_channel";
    private static final String CHANNEL_NAME = "Ride Together Group Updates";

    private static int notificationIdCounter = 4000;

    public static void showNotification(Context context, String title, String body) {
        if (context == null) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Notifications for group trip events and rider position updates.");
            nm.createNotificationChannel(channel);
        }

        Intent intent = new Intent(context, RideTogetherActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_place)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent);

        nm.notify(notificationIdCounter++, builder.build());
    }

    public static void notifyParticipantJoined(Context context, String riderName) {
        showNotification(context, "New Rider Joined 👋", riderName + " joined your Ride Together group trip!");
    }

    public static void notifyRideStarted(Context context, String destination) {
        showNotification(context, "Group Ride Started! 🏍️", "The host started the trip to " + destination + "!");
    }

    public static void notifyParticipantLeft(Context context, String riderName) {
        showNotification(context, "Rider Left", riderName + " left the group session.");
    }

    public static void notifyParticipantArrived(Context context, String riderName) {
        showNotification(context, "Rider Arrived! 🎉", riderName + " arrived safely at the destination!");
    }

    public static void notifyRideCompleted(Context context, String destination) {
        showNotification(context, "Ride Completed 🏁", "Group trip to " + destination + " is now complete!");
    }
}
