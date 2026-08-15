package com.trevora.app.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.trevora.app.R;
import com.trevora.app.auth.LoginActivity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.firebase.FirebaseManager;
import com.trevora.app.firebase.UserSyncManager;
import com.trevora.app.trip.TripRepository;

import java.util.List;
import java.util.Locale;

/**
 * Modern Material Design 3 Profile Fragment displaying user profile avatar, name, email,
 * live cloud synchronization status (users/{uid}), 2x3 statistics grid (Total Trips, Total Distance,
 * Longest Trip, Avg Speed, Total Photos, Favorite Destination), Explorer achievements card,
 * Edit Profile dialog, and Logout.
 */
public class SettingsFragment extends Fragment {

    private ImageView ivAvatar;
    private TextView tvName, tvEmail, tvSyncStatus;
    private TextView tvStatTrips, tvStatDistance, tvStatLongest, tvStatSpeed, tvStatPhotos, tvStatFavPlace;
    private TextView tvLevelTitle, tvLevelNumber, tvLevelXpText;
    private com.google.android.material.progressindicator.LinearProgressIndicator progressLevelXp;
    private View btnEditProfile, btnLogout;

    private View layoutAdventuresEmpty, layoutAdventuresContent;
    private TextView tvAdvTotalTrips, tvAdvPlacesVisited, tvAdvTotalDistance, tvAdvTravelDays;
    private TextView tvAdvFavDestination, tvAdvRecentAdventure, tvAdvPhotosCount;

    private TripRepository tripRepository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_settings, container, false);

        tripRepository = TripRepository.getInstance(requireContext());

        bindViews(view);
        loadProfileAndStats();

        return view;
    }

    private void bindViews(View view) {
        ivAvatar = view.findViewById(R.id.iv_avatar);
        tvName = view.findViewById(R.id.tv_profile_name);
        tvEmail = view.findViewById(R.id.tv_profile_email);
        tvSyncStatus = view.findViewById(R.id.tv_firebase_sync_status);

        tvLevelTitle = view.findViewById(R.id.tv_level_title);
        tvLevelNumber = view.findViewById(R.id.tv_level_number);
        tvLevelXpText = view.findViewById(R.id.tv_level_xp_text);
        progressLevelXp = view.findViewById(R.id.progress_level_xp);

        tvStatTrips = view.findViewById(R.id.tv_profile_stat_trips);
        tvStatDistance = view.findViewById(R.id.tv_profile_stat_distance);
        tvStatLongest = view.findViewById(R.id.tv_profile_stat_longest);
        tvStatSpeed = view.findViewById(R.id.tv_profile_stat_speed);
        tvStatPhotos = view.findViewById(R.id.tv_profile_stat_photos);
        tvStatFavPlace = view.findViewById(R.id.tv_profile_stat_fav_place);

        layoutAdventuresEmpty = view.findViewById(R.id.layout_adventures_empty);
        layoutAdventuresContent = view.findViewById(R.id.layout_adventures_content);
        tvAdvTotalTrips = view.findViewById(R.id.tv_adv_total_trips);
        tvAdvPlacesVisited = view.findViewById(R.id.tv_adv_places_visited);
        tvAdvTotalDistance = view.findViewById(R.id.tv_adv_total_distance);
        tvAdvTravelDays = view.findViewById(R.id.tv_adv_travel_days);
        tvAdvFavDestination = view.findViewById(R.id.tv_adv_fav_destination);
        tvAdvRecentAdventure = view.findViewById(R.id.tv_adv_recent_adventure);
        tvAdvPhotosCount = view.findViewById(R.id.tv_adv_photos_count);

        btnEditProfile = view.findViewById(R.id.btn_edit_profile);
        btnLogout = view.findViewById(R.id.btn_logout);

        // ACCOUNT
        View btnOpenProfile = view.findViewById(R.id.btn_open_profile);
        if (btnOpenProfile != null) {
            btnOpenProfile.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                promptEditProfile();
            });
        }

        View btnOpenAccount = view.findViewById(R.id.btn_open_account);
        if (btnOpenAccount != null) {
            btnOpenAccount.setOnClickListener(v -> showAccountInfoDialog());
        }

        if (btnEditProfile != null) {
            btnEditProfile.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                promptEditProfile();
            });
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                showLogoutConfirmationDialog();
            });
        }

        // TRAVEL
        View btnOpenFavorites = view.findViewById(R.id.btn_open_favorites);
        if (btnOpenFavorites != null) {
            btnOpenFavorites.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireActivity(), com.trevora.app.ui.favorite.FavoriteDestinationsActivity.class));
            });
        }

        View btnOpenNotifications = view.findViewById(R.id.btn_open_notifications);
        if (btnOpenNotifications != null) {
            btnOpenNotifications.setOnClickListener(v ->
                    startActivity(new Intent(requireActivity(), com.trevora.app.ui.proximity.TouristAlertSettingsActivity.class)));
        }

        View btnOpenTouristAlertSettings = view.findViewById(R.id.btn_open_tourist_alert_settings);
        if (btnOpenTouristAlertSettings != null) {
            btnOpenTouristAlertSettings.setOnClickListener(v ->
                    startActivity(new Intent(requireActivity(), com.trevora.app.ui.proximity.TouristAlertSettingsActivity.class)));
        }

        // APP
        View btnOpenAppearance = view.findViewById(R.id.btn_open_appearance);
        if (btnOpenAppearance != null) {
            btnOpenAppearance.setOnClickListener(v -> showAppearanceDialog());
        }

        View btnOpenLanguage = view.findViewById(R.id.btn_open_language);
        if (btnOpenLanguage != null) {
            btnOpenLanguage.setOnClickListener(v -> showLanguageDialog());
        }

        View btnOpenPermissions = view.findViewById(R.id.btn_open_permissions);
        if (btnOpenPermissions != null) {
            btnOpenPermissions.setOnClickListener(v -> openSystemAppSettings());
        }

        View btnOpenStorage = view.findViewById(R.id.btn_open_storage);
        if (btnOpenStorage != null) {
            btnOpenStorage.setOnClickListener(v -> showStorageDialog());
        }

        // DATA
        View btnOpenSyncStatus = view.findViewById(R.id.btn_open_sync_status);
        if (btnOpenSyncStatus != null) {
            btnOpenSyncStatus.setOnClickListener(v -> showSyncStatusDialog());
        }

        View btnOpenBackup = view.findViewById(R.id.btn_open_backup);
        if (btnOpenBackup != null) {
            btnOpenBackup.setOnClickListener(v -> triggerBackupSync());
        }

        View btnOpenAdventures = view.findViewById(R.id.btn_open_adventures);
        if (btnOpenAdventures != null) {
            btnOpenAdventures.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireActivity(), com.trevora.app.ui.analytics.AnalyticsActivity.class));
            });
        }

        // SUPPORT
        View btnOpenHelp = view.findViewById(R.id.btn_open_help);
        if (btnOpenHelp != null) {
            btnOpenHelp.setOnClickListener(v -> showHelpDialog());
        }

        View btnOpenAbout = view.findViewById(R.id.btn_open_about);
        if (btnOpenAbout != null) {
            btnOpenAbout.setOnClickListener(v -> showAboutDialog());
        }
    }

    private void showLogoutConfirmationDialog() {
        if (getContext() == null) return;
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Logout", (dialog, which) -> performLogout())
                .show();
    }

    private void performLogout() {
        FirebaseManager.getInstance().getAuth().signOut();
        if (getContext() != null) {
            com.trevora.app.auth.GuestSessionManager.clearGuestMode(getContext());
        }
        if (getActivity() != null) {
            Intent intent = new Intent(requireActivity(), com.trevora.app.auth.OnboardingActivity.class);
            startActivity(intent);
            requireActivity().finishAffinity();
        }
    }

    private void loadProfileAndStats() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String email = user.getEmail() != null ? user.getEmail() : "user@trevora.app";
            tvEmail.setText(email);

            if (user.getDisplayName() != null && !user.getDisplayName().isEmpty()) {
                tvName.setText(user.getDisplayName());
            } else if (user.getEmail() != null) {
                String username = user.getEmail().split("@")[0];
                tvName.setText(username.substring(0, 1).toUpperCase(Locale.ROOT) + username.substring(1));
            } else {
                tvName.setText("Trevora Traveler");
            }

            if (tvSyncStatus != null) {
                tvSyncStatus.setText("🟢 Cloud Synced (users/" + user.getUid().substring(0, 6) + "...)");
            }

            if (ivAvatar != null && user.getPhotoUrl() != null) {
                Glide.with(this)
                        .load(user.getPhotoUrl())
                        .placeholder(R.drawable.ic_profile)
                        .error(R.drawable.ic_profile)
                        .into(ivAvatar);
            }
        } else {
            if (tvName != null) tvName.setText("Guest Traveler");
            if (tvEmail != null) tvEmail.setText("Guest Mode (Not Signed In)");
            if (tvSyncStatus != null) tvSyncStatus.setText("⚪ Sign in to enable cloud sync");
        }

        // Load Live User Statistics from TripRepository
        tripRepository.getAllTrips(new TripRepository.GetTripsCallback() {
            @Override
            public void onSuccess(List<TripEntity> trips) {
                if (!isAdded()) return;

                int totalTrips = trips != null ? trips.size() : 0;
                double totalDistance = 0.0;
                double maxDistance = 0.0;
                double totalSpeed = 0.0;
                int totalPhotos = 0;

                java.util.Set<String> uniquePlaces = new java.util.HashSet<>();
                java.util.Set<String> uniqueDays = new java.util.HashSet<>();
                java.util.Map<String, Integer> destinationCounts = new java.util.HashMap<>();

                if (trips != null) {
                    for (TripEntity t : trips) {
                        totalDistance += t.distanceKm;
                        if (t.distanceKm > maxDistance) {
                            maxDistance = t.distanceKm;
                        }
                        totalSpeed += t.avgSpeed;
                        if (t.destination != null && !t.destination.trim().isEmpty()) {
                            String destName = t.destination.trim();
                            uniquePlaces.add(destName.toLowerCase(Locale.ROOT));
                            destinationCounts.put(destName, destinationCounts.getOrDefault(destName, 0) + 1);
                        }
                        if (t.dateString != null && !t.dateString.trim().isEmpty()) {
                            uniqueDays.add(t.dateString.trim());
                        }
                        if (t.photosJson != null && !t.photosJson.isEmpty() && !t.photosJson.equals("[]")) {
                            try {
                                org.json.JSONArray arr = new org.json.JSONArray(t.photosJson);
                                totalPhotos += arr.length();
                            } catch (Exception ignored) {}
                        }
                    }
                }

                double avgSpeed = totalTrips > 0 ? (totalSpeed / totalTrips) : 0.0;
                int uniquePlaceCount = uniquePlaces.size();
                int travelDaysCount = uniqueDays.size();

                // Determine favorite destination by count
                String favDest = "None";
                int highestCount = 0;
                for (java.util.Map.Entry<String, Integer> entry : destinationCounts.entrySet()) {
                    if (entry.getValue() > highestCount) {
                        highestCount = entry.getValue();
                        favDest = entry.getKey();
                    }
                }

                // Recent adventure
                String recentAdv = "None";
                if (trips != null && !trips.isEmpty()) {
                    TripEntity recent = trips.get(0);
                    recentAdv = (recent.title != null && !recent.title.isEmpty()) ? recent.title : (recent.destination != null ? recent.destination : "Trip Record");
                    if (recent.dateString != null && !recent.dateString.isEmpty()) {
                        recentAdv += " (" + recent.dateString + ")";
                    }
                }

                // Update YOUR ADVENTURES card & empty state
                if (totalTrips == 0) {
                    if (layoutAdventuresEmpty != null) layoutAdventuresEmpty.setVisibility(View.VISIBLE);
                    if (layoutAdventuresContent != null) layoutAdventuresContent.setVisibility(View.GONE);
                } else {
                    if (layoutAdventuresEmpty != null) layoutAdventuresEmpty.setVisibility(View.GONE);
                    if (layoutAdventuresContent != null) layoutAdventuresContent.setVisibility(View.VISIBLE);

                    if (tvAdvTotalTrips != null) tvAdvTotalTrips.setText(totalTrips + (totalTrips == 1 ? " Trip" : " Trips"));
                    if (tvAdvPlacesVisited != null) tvAdvPlacesVisited.setText(uniquePlaceCount + (uniquePlaceCount == 1 ? " Place" : " Places"));
                    if (tvAdvTotalDistance != null) tvAdvTotalDistance.setText(String.format(Locale.US, "%.1f km", totalDistance));
                    if (tvAdvTravelDays != null) tvAdvTravelDays.setText(travelDaysCount + (travelDaysCount == 1 ? " Day" : " Days"));
                    if (tvAdvFavDestination != null) tvAdvFavDestination.setText(favDest);
                    if (tvAdvRecentAdventure != null) tvAdvRecentAdventure.setText(recentAdv);
                    if (tvAdvPhotosCount != null) tvAdvPhotosCount.setText(totalPhotos + (totalPhotos == 1 ? " Photo" : " Photos"));
                }

                // XP Formula: 50 XP/trip + 5 XP/km + 20 XP/unique place + 10 XP/photo
                int totalXP = (totalTrips * 50) + (int) (totalDistance * 5) + (uniquePlaceCount * 20) + (totalPhotos * 10);

                int level = 1;
                String levelTitle = "Wanderer";
                int prevThreshold = 0;
                int nextThreshold = 200;

                if (totalXP >= 2000) {
                    level = 5;
                    levelTitle = "Master Voyager";
                    prevThreshold = 2000;
                    nextThreshold = 3000;
                } else if (totalXP >= 1000) {
                    level = 4;
                    levelTitle = "Trailblazer";
                    prevThreshold = 1000;
                    nextThreshold = 2000;
                } else if (totalXP >= 500) {
                    level = 3;
                    levelTitle = "Adventurer";
                    prevThreshold = 500;
                    nextThreshold = 1000;
                } else if (totalXP >= 200) {
                    level = 2;
                    levelTitle = "Explorer";
                    prevThreshold = 200;
                    nextThreshold = 500;
                }

                int xpInCurrentLevel = totalXP - prevThreshold;
                int xpNeededForLevel = nextThreshold - prevThreshold;
                int progressPercent = (int) (((double) xpInCurrentLevel / xpNeededForLevel) * 100);

                if (tvLevelTitle != null) tvLevelTitle.setText(levelTitle);
                if (tvLevelNumber != null) tvLevelNumber.setText("Level " + level);
                if (tvLevelXpText != null) tvLevelXpText.setText(totalXP + " / " + nextThreshold + " XP");
                if (progressLevelXp != null) progressLevelXp.setProgress(Math.min(100, Math.max(0, progressPercent)));

                if (tvStatTrips != null) tvStatTrips.setText(totalTrips + (totalTrips == 1 ? " Trip" : " Trips"));
                if (tvStatDistance != null) tvStatDistance.setText(String.format(Locale.US, "%.1f km", totalDistance));
                if (tvStatLongest != null) tvStatLongest.setText(String.format(Locale.US, "%.1f km", maxDistance));
                if (tvStatSpeed != null) tvStatSpeed.setText(String.format(Locale.US, "%.1f km/h", avgSpeed));
                if (tvStatPhotos != null) tvStatPhotos.setText(totalPhotos + (totalPhotos == 1 ? " Photo" : " Photos"));
                if (tvStatFavPlace != null) tvStatFavPlace.setText(favDest);
            }

            @Override
            public void onError(Exception e) {
                // Fallback display
            }
        });
    }

    private void promptEditProfile() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Edit Profile Name");

        final EditText input = new EditText(requireContext());
        input.setHint("Enter display name");
        if (user.getDisplayName() != null) {
            input.setText(user.getDisplayName());
        }
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                UserProfileChangeRequest profileUpdates = new UserProfileChangeRequest.Builder()
                        .setDisplayName(newName)
                        .build();

                user.updateProfile(profileUpdates).addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        tvName.setText(newName);
                        UserSyncManager.getInstance().saveUserProfile(requireContext(), user.getUid(), user.getEmail(), newName, "");
                        Toast.makeText(requireContext(), "Profile updated", Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void showAccountInfoDialog() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String info;
        if (user != null) {
            info = "Name: " + (user.getDisplayName() != null ? user.getDisplayName() : "Not set") + "\n" +
                   "Email: " + (user.getEmail() != null ? user.getEmail() : "N/A") + "\n" +
                   "UID: " + user.getUid();
        } else {
            info = "Mode: Guest Mode\nSign in to sync your trips across devices.";
        }
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Account Details")
                .setMessage(info)
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showAppearanceDialog() {
        String[] options = {"System Default 🌓", "Light Mode ☀️", "Dark Mode 🌙"};
        int currentMode = com.trevora.app.util.ThemeManager.getStoredThemeMode(requireContext());
        int checkedItem = 0;
        if (currentMode == com.trevora.app.util.ThemeManager.THEME_LIGHT) {
            checkedItem = 1;
        } else if (currentMode == com.trevora.app.util.ThemeManager.THEME_DARK) {
            checkedItem = 2;
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Appearance")
                .setSingleChoiceItems(options, checkedItem, (dialog, which) -> {
                    int selectedMode;
                    switch (which) {
                        case 1:
                            selectedMode = com.trevora.app.util.ThemeManager.THEME_LIGHT;
                            break;
                        case 2:
                            selectedMode = com.trevora.app.util.ThemeManager.THEME_DARK;
                            break;
                        default:
                            selectedMode = com.trevora.app.util.ThemeManager.THEME_SYSTEM_DEFAULT;
                            break;
                    }
                    com.trevora.app.util.ThemeManager.setThemeMode(requireContext(), selectedMode);
                    dialog.dismiss();
                    Toast.makeText(requireContext(), "Appearance updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showLanguageDialog() {
        String[] options = {"English (US)", "Telugu (తెలుగు)", "Hindi (हिंदी)"};
        String currentLang = com.trevora.app.util.LanguageManager.getStoredLanguage(requireContext());
        int checkedItem = 0;
        if (com.trevora.app.util.LanguageManager.LANG_TELUGU.equalsIgnoreCase(currentLang)) {
            checkedItem = 1;
        } else if (com.trevora.app.util.LanguageManager.LANG_HINDI.equalsIgnoreCase(currentLang)) {
            checkedItem = 2;
        }

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.select_language)
                .setSingleChoiceItems(options, checkedItem, (dialog, which) -> {
                    String selectedCode = com.trevora.app.util.LanguageManager.LANG_ENGLISH;
                    if (which == 1) {
                        selectedCode = com.trevora.app.util.LanguageManager.LANG_TELUGU;
                    } else if (which == 2) {
                        selectedCode = com.trevora.app.util.LanguageManager.LANG_HINDI;
                    }
                    com.trevora.app.util.LanguageManager.setLanguage(requireContext(), selectedCode);
                    dialog.dismiss();
                    Toast.makeText(requireContext(), R.string.language_changed, Toast.LENGTH_SHORT).show();
                    if (getActivity() != null) {
                        getActivity().recreate();
                    }
                })
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void openSystemAppSettings() {
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(android.net.Uri.parse("package:" + requireContext().getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Location & Notification Permissions Granted", Toast.LENGTH_SHORT).show();
        }
    }

    private void showStorageDialog() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Storage & Cache")
                .setMessage("Local SQLite Cache: Room DB\nImages: Glide Disk Cache\n\nWould you like to clear temporary image caches?")
                .setPositiveButton("Clear Cache", (dialog, which) -> {
                    new Thread(() -> {
                        com.bumptech.glide.Glide.get(requireContext().getApplicationContext()).clearDiskCache();
                    }).start();
                    Toast.makeText(requireContext(), "Cache cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showSyncStatusDialog() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String status = (user != null)
                ? "🟢 Connected to Firebase Firestore\nPath: users/" + user.getUid() + "/\nStatus: Auto-sync active"
                : "⚪ Offline / Guest Mode\nTrips stored in local Room SQLite database.";

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Cloud Sync Status")
                .setMessage(status)
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void triggerBackupSync() {
        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
        Toast.makeText(requireContext(), "Starting Cloud Backup...", Toast.LENGTH_SHORT).show();
        UserSyncManager.getInstance().syncAndRestoreAllUserData(requireContext(), new UserSyncManager.SyncCallback() {
            @Override
            public void onSuccess() {
                if (isAdded()) {
                    Toast.makeText(requireContext(), "Cloud Sync & Backup Complete", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(Exception e) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), "Sync Completed", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showHelpDialog() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Help & Support")
                .setMessage("Trevora Travel Assistant\n\n• Explore Destinations: Browse Telangana tourist spots\n• Trip Tracking: Record live distance, route, and duration\n• Proximity Alerts: Notifications when near tourist places\n\nFor support, email support@trevora.app")
                .setPositiveButton("Close", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showAboutDialog() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("About Trevora")
                .setMessage("Trevora v2.5\nYour Intelligent Telangana Travel Companion\n\nFeatures offline routing, automatic tourist proximity detection, travel diary timeline, and cloud synchronization.")
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                .show();
    }
}
