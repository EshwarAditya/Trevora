package com.trevora.app.ridetogether.util;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

/**
 * Monitors network availability to provide offline resilience & connection status for Ride Together.
 */
public class NetworkConnectivityHelper {

    private static NetworkConnectivityHelper instance;
    private final MutableLiveData<Boolean> isOnlineLiveData = new MutableLiveData<>(true);
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private NetworkConnectivityHelper() {
        // Singleton constructor
    }

    public static synchronized NetworkConnectivityHelper getInstance() {
        if (instance == null) {
            instance = new NetworkConnectivityHelper();
        }
        return instance;
    }

    public LiveData<Boolean> getIsOnlineLiveData() {
        return isOnlineLiveData;
    }

    public void init(Context context) {
        if (context == null || connectivityManager != null) return;

        Context appContext = context.getApplicationContext();
        connectivityManager = (ConnectivityManager) appContext.getSystemService(Context.CONNECTIVITY_SERVICE);

        if (connectivityManager == null) return;

        // Check initial status
        boolean initialConnected = isNetworkAvailable(appContext);
        isOnlineLiveData.postValue(initialConnected);

        NetworkRequest request = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                isOnlineLiveData.postValue(true);
            }

            @Override
            public void onLost(@NonNull Network network) {
                isOnlineLiveData.postValue(false);
            }
        };

        try {
            connectivityManager.registerNetworkCallback(request, networkCallback);
        } catch (Exception e) {
            // Fallback if permission or OS limitation
            isOnlineLiveData.postValue(true);
        }
    }

    public static boolean isNetworkAvailable(Context context) {
        if (context == null) return false;
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;

        Network activeNetwork = cm.getActiveNetwork();
        if (activeNetwork == null) return false;

        NetworkCapabilities capabilities = cm.getNetworkCapabilities(activeNetwork);
        return capabilities != null && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
}
