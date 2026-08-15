package com.trevora.app;

import android.app.Application;
import com.trevora.app.util.ThemeManager;

/**
 * Trevora Main Application class.
 * Initializes persistent theme settings before any Activity renders to avoid startup flicker.
 */
public class TrevoraApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Apply stored theme and language settings globally on app initialization
        ThemeManager.applyStoredTheme(this);
        com.trevora.app.util.LanguageManager.applyStoredLanguage(this);
    }
}
