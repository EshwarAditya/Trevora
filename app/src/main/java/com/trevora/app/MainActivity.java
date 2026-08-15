package com.trevora.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;
import com.trevora.app.firebase.FirebaseManager;
import com.trevora.app.firebase.UserSyncManager;
import com.trevora.app.location.GpsManager;
import com.trevora.app.ui.analytics.AnalyticsActivity;
import com.trevora.app.ui.contacts.EmergencyContactsActivity;
import com.trevora.app.ui.favorite.FavoritePlacesActivity;
import com.trevora.app.ui.essentials.NearbyEssentialsActivity;
import com.trevora.app.ui.sos.SosDashboardActivity;
import com.trevora.app.ui.proximity.TouristAlertSettingsActivity;
import com.trevora.app.ui.map.TripPreparationActivity;
import com.trevora.app.worker.SyncScheduler;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.trevora.app.util.ThemeManager.applyStoredTheme(this);
        setContentView(R.layout.activity_main);
        
        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.nav_view_drawer);
        if (navigationView != null) {
            navigationView.setNavigationItemSelectedListener(this);
            updateDrawerHeader(navigationView);
        }

        // Initialize Firebase
        try {
            FirebaseManager.initialize(this);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Trigger automatic user data restoration upon startup / reinstall / APK update
        try {
            UserSyncManager.getInstance().syncAndRestoreAllUserData(getApplicationContext(), null);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Schedule periodic background sync
        try {
            SyncScheduler.schedulePeriodicSync(this);
        } catch (Exception e) {
            e.printStackTrace();
        }

        BottomNavigationView navView = findViewById(R.id.bottom_navigation);
        
        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.nav_host_fragment);
        
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(navView, navController);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavigationView navigationView = findViewById(R.id.nav_view_drawer);
        if (navigationView != null) {
            updateDrawerHeader(navigationView);
        }
        // Check GPS state when application starts / resumes
        GpsManager.checkGpsOrPrompt(this, null);
    }

    public void openDrawer() {
        if (drawerLayout != null) {
            NavigationView navigationView = findViewById(R.id.nav_view_drawer);
            if (navigationView != null) {
                updateDrawerHeader(navigationView);
            }
            drawerLayout.openDrawer(GravityCompat.START);
        }
    }

    private void updateDrawerHeader(NavigationView navigationView) {
        if (navigationView == null || navigationView.getHeaderCount() == 0) return;
        View headerView = navigationView.getHeaderView(0);
        headerView.setOnClickListener(v -> {
            closeDrawer();
            if (navController != null) navController.navigate(R.id.nav_settings);
        });

        android.widget.ImageView ivProfile = headerView.findViewById(R.id.iv_drawer_profile);
        android.widget.TextView tvName = headerView.findViewById(R.id.tv_drawer_user_name);
        android.widget.TextView tvSubtitle = headerView.findViewById(R.id.tv_drawer_user_subtitle);

        com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            if (tvName != null) {
                if (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()) {
                    tvName.setText(user.getDisplayName());
                } else if (user.getEmail() != null) {
                    String username = user.getEmail().split("@")[0];
                    tvName.setText(username.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + username.substring(1));
                } else {
                    tvName.setText("Trevora Traveler");
                }
            }
            if (tvSubtitle != null) {
                tvSubtitle.setText(user.getEmail() != null ? user.getEmail() : "Smart Telangana Explorer");
                tvSubtitle.setVisibility(View.VISIBLE);
            }
            if (ivProfile != null && user.getPhotoUrl() != null) {
                com.bumptech.glide.Glide.with(this)
                        .load(user.getPhotoUrl())
                        .placeholder(R.drawable.ic_profile)
                        .error(R.drawable.ic_profile)
                        .into(ivProfile);
            }
        } else {
            if (tvName != null) tvName.setText("Guest Traveler");
            if (tvSubtitle != null) tvSubtitle.setText("Explore Telangana");
        }
    }

    public void closeDrawer() {
        if (drawerLayout != null) {
            drawerLayout.closeDrawer(GravityCompat.START);
        }
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else if (navController != null && navController.getCurrentDestination() != null && navController.getCurrentDestination().getId() != R.id.nav_home) {
            navController.navigate(R.id.nav_home);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull android.view.MenuItem item) {
        int id = item.getItemId();
        closeDrawer();

        if (id == R.id.nav_drawer_home) {
            if (navController != null) navController.navigate(R.id.nav_home);
            return true;
        } else if (id == R.id.nav_drawer_explore) {
            if (navController != null) navController.navigate(R.id.nav_tourist);
            return true;
        } else if (id == R.id.nav_drawer_trips) {
            if (navController != null) navController.navigate(R.id.nav_calendar);
            return true;
        } else if (id == R.id.nav_drawer_diary) {
            startActivity(new Intent(this, AnalyticsActivity.class));
            return true;
        } else if (id == R.id.nav_drawer_favorites) {
            startActivity(new Intent(this, FavoritePlacesActivity.class));
            return true;
        } else if (id == R.id.nav_drawer_nearby) {
            startActivity(new Intent(this, NearbyEssentialsActivity.class));
            return true;
        } else if (id == R.id.nav_drawer_adventures) {
            startActivity(new Intent(this, TripPreparationActivity.class));
            return true;
        } else if (id == R.id.nav_drawer_emergency) {
            startActivity(new Intent(this, SosDashboardActivity.class));
            return true;
        } else if (id == R.id.nav_drawer_settings) {
            if (navController != null) navController.navigate(R.id.nav_settings);
            return true;
        } else if (id == R.id.nav_drawer_profile) {
            if (navController != null) navController.navigate(R.id.nav_settings);
            return true;
        }
        return false;
    }
}
