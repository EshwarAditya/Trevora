package com.trevora.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

/**
 * Utility for persisting and applying application locale/language settings (English, Telugu, Hindi).
 */
public class LanguageManager {

    private static final String PREF_NAME = "trevora_language_prefs";
    private static final String KEY_LANGUAGE = "app_language_code";

    public static final String LANG_ENGLISH = "en";
    public static final String LANG_TELUGU = "te";
    public static final String LANG_HINDI = "hi";

    public static void setLanguage(Context context, String languageCode) {
        if (context == null || languageCode == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_LANGUAGE, languageCode).apply();

        LocaleListCompat locales = LocaleListCompat.forLanguageTags(languageCode);
        AppCompatDelegate.setApplicationLocales(locales);
    }

    public static String getStoredLanguage(Context context) {
        if (context == null) return LANG_ENGLISH;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return prefs.getString(KEY_LANGUAGE, LANG_ENGLISH);
    }

    public static void applyStoredLanguage(Context context) {
        if (context == null) return;
        String langCode = getStoredLanguage(context);
        LocaleListCompat currentLocales = AppCompatDelegate.getApplicationLocales();
        if (currentLocales.isEmpty() || !langCode.equals(currentLocales.toLanguageTags())) {
            LocaleListCompat locales = LocaleListCompat.forLanguageTags(langCode);
            AppCompatDelegate.setApplicationLocales(locales);
        }
    }
}
