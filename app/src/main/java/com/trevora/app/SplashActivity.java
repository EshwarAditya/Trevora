package com.trevora.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

import androidx.appcompat.app.AppCompatActivity;

import com.trevora.app.auth.LoginActivity;
import com.trevora.app.firebase.FirebaseManager;
import com.trevora.app.firebase.UserSyncManager;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DISPLAY_LENGTH = 1600;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.trevora.app.util.ThemeManager.applyStoredTheme(this);
        setContentView(R.layout.activity_splash);

        // Apply smooth hardware-accelerated fade & subtle scaling animation
        View contentContainer = findViewById(R.id.layout_splash_content);
        View bottomTagline = findViewById(R.id.layout_bottom_tagline);
        
        if (contentContainer != null) {
            Animation fadeInAnim = AnimationUtils.loadAnimation(this, R.anim.anim_splash_fade_in);
            contentContainer.startAnimation(fadeInAnim);
        }
        if (bottomTagline != null) {
            Animation fadeInAnim = AnimationUtils.loadAnimation(this, R.anim.anim_splash_fade_in);
            bottomTagline.startAnimation(fadeInAnim);
        }

        // Automatic non-blocking continuation handler
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try {
                FirebaseManager.initialize(getApplicationContext());
            } catch (Exception e) {
                e.printStackTrace();
            }

            Intent nextIntent;
            if (FirebaseManager.getInstance().getAuth().isLoggedIn()) {
                com.trevora.app.auth.GuestSessionManager.clearGuestMode(getApplicationContext());
                // Background user data sync
                try {
                    UserSyncManager.getInstance().syncAndRestoreAllUserData(getApplicationContext(), null);
                } catch (Exception ignored) {}
                nextIntent = new Intent(SplashActivity.this, MainActivity.class);
            } else if (com.trevora.app.auth.GuestSessionManager.isGuestMode(getApplicationContext())) {
                nextIntent = new Intent(SplashActivity.this, MainActivity.class);
            } else {
                nextIntent = new Intent(SplashActivity.this, com.trevora.app.auth.OnboardingActivity.class);
            }

            startActivity(nextIntent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        }, SPLASH_DISPLAY_LENGTH);
    }
}
