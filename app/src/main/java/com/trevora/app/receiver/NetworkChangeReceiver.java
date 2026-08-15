package com.trevora.app.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.util.Log;

import com.trevora.app.worker.NotificationScheduler;

/**
 * Senior Offline Synchronization Receiver:
 * Detects when internet connectivity is restored and automatically queues
 * immediate WorkManager synchronization of offline Room DB Tourist Notifications.
 */
public class NetworkChangeReceiver extends BroadcastReceiver {

    private static final String TAG = "NetworkChangeReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;

        if (ConnectivityManager.CONNECTIVITY_ACTION.equals(intent.getAction())) {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;

            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            boolean isConnected = activeNetwork != null && activeNetwork.isConnected();

            if (isConnected) {
                Log.d(TAG, "Internet connectivity restored. Triggering automated Tourist Notification sync.");
                NotificationScheduler.triggerImmediateSync(context);
            }
        }
    }
}
