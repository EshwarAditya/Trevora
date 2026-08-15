package com.trevora.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Utility for persisting and applying application appearance settings (System Default, Light Mode, Dark Mode).
 */
public class ThemeManager {

    private static final String PREF_NAME = "trevora_theme_prefs";
    private static final String KEY_THEME_MODE = "app_theme_mode";

    public static final int THEME_SYSTEM_DEFAULT = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    public static final int THEME_LIGHT = AppCompatDelegate.MODE_NIGHT_NO;
    public static final int THEME_DARK = AppCompatDelegate.MODE_NIGHT_YES;

    public static void applyStoredTheme(Context context) {
        if (context == null) return;
        int mode = getStoredThemeMode(context);
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    public static void setThemeMode(Context context, int nightMode) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_THEME_MODE, nightMode).apply();
        AppCompatDelegate.setDefaultNightMode(nightMode);
    }

    public static int getStoredThemeMode(Context context) {
        if (context == null) return THEME_SYSTEM_DEFAULT;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_THEME_MODE, THEME_SYSTEM_DEFAULT);
    }
}
