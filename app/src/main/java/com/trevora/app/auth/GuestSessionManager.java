package com.trevora.app.auth;

import android.content.Context;
import android.content.SharedPreferences;

public class GuestSessionManager {

    private static final String PREF_NAME = "trevora_session_prefs";
    private static final String KEY_GUEST_MODE = "is_guest_mode";
    private static final String KEY_ONBOARDING_COMPLETED = "has_completed_onboarding";

    private static SharedPreferences getPrefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static void setGuestMode(Context context, boolean isGuest) {
        if (context == null) return;
        getPrefs(context).edit()
                .putBoolean(KEY_GUEST_MODE, isGuest)
                .putBoolean(KEY_ONBOARDING_COMPLETED, true)
                .apply();
    }

    public static boolean isGuestMode(Context context) {
        if (context == null) return false;
        return getPrefs(context).getBoolean(KEY_GUEST_MODE, false);
    }

    public static void setOnboardingCompleted(Context context, boolean completed) {
        if (context == null) return;
        getPrefs(context).edit()
                .putBoolean(KEY_ONBOARDING_COMPLETED, completed)
                .apply();
    }

    public static boolean hasCompletedOnboarding(Context context) {
        if (context == null) return false;
        return getPrefs(context).getBoolean(KEY_ONBOARDING_COMPLETED, false);
    }

    public static void clearGuestMode(Context context) {
        if (context == null) return;
        getPrefs(context).edit()
                .remove(KEY_GUEST_MODE)
                .apply();
    }
}
