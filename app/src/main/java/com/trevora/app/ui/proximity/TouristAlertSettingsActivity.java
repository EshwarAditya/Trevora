package com.trevora.app.ui.proximity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TouristAlertSettingsEntity;
import com.trevora.app.data.repository.TouristAlertSettingsRepository;
import com.trevora.app.location.NearbyTouristService;

/**
 * Senior Developer Activity managing Tourist Alert Settings:
 * Notification Radius (1, 2, 3, 5, 10 km), Notification Sound, Vibration, Silent Mode,
 * Only During Active Trips vs Always Enabled, Minimum Distance (15m, 50m, 100m, 200m),
 * Maximum Notifications Per Trip (3, 5, 10, Unlimited).
 * Synchronizes with Room Database and Cloud Firestore automatically.
 */
public class TouristAlertSettingsActivity extends AppCompatActivity {

    private SwitchMaterial switchProximityAlerts;
    private RadioGroup rgTriggerMode;
    private RadioButton rbAlwaysEnabled, rbOnlyActiveTrips;
    private Spinner spinnerRadius, spinnerMinDistance, spinnerMaxNotifications;
    private SwitchMaterial switchSound, switchNarration, switchVibration, switchSilentMode;
    private MaterialButton btnSave;

    private TouristAlertSettingsRepository repository;
    private TouristAlertSettingsEntity currentSettings;

    private static final String[] RADIUS_OPTIONS = {"1.0 km", "2.0 km", "3.0 km (Default)", "5.0 km", "10.0 km"};
    private static final double[] RADIUS_VALUES  = {1.0, 2.0, 3.0, 5.0, 10.0};

    private static final String[] MIN_DIST_OPTIONS = {"15 meters (Default)", "50 meters", "100 meters", "200 meters"};
    private static final float[] MIN_DIST_VALUES   = {15.0f, 50.0f, 100.0f, 200.0f};

    private static final String[] MAX_NOTIF_OPTIONS = {"Unlimited (Default)", "3 per trip", "5 per trip", "10 per trip"};
    private static final int[] MAX_NOTIF_VALUES     = {-1, 3, 5, 10};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tourist_alert_settings);

        repository = TouristAlertSettingsRepository.getInstance(this);

        bindViews();
        setupSpinners();
        loadSettings();
    }

    private void bindViews() {
        ImageButton btnBack = findViewById(R.id.btn_back);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        switchProximityAlerts = findViewById(R.id.switch_proximity_alerts);
        rgTriggerMode = findViewById(R.id.rg_trigger_mode);
        rbAlwaysEnabled = findViewById(R.id.rb_always_enabled);
        rbOnlyActiveTrips = findViewById(R.id.rb_only_active_trips);

        spinnerRadius = findViewById(R.id.spinner_radius);
        spinnerMinDistance = findViewById(R.id.spinner_min_distance);
        spinnerMaxNotifications = findViewById(R.id.spinner_max_notifications);

        switchSound = findViewById(R.id.switch_sound);
        switchNarration = findViewById(R.id.switch_narration);
        switchVibration = findViewById(R.id.switch_vibration);
        switchSilentMode = findViewById(R.id.switch_silent_mode);

        btnSave = findViewById(R.id.btn_save_settings);
        btnSave.setOnClickListener(v -> saveSettings());
    }

    private void setupSpinners() {
        ArrayAdapter<String> radiusAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, RADIUS_OPTIONS);
        spinnerRadius.setAdapter(radiusAdapter);

        ArrayAdapter<String> minDistAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, MIN_DIST_OPTIONS);
        spinnerMinDistance.setAdapter(minDistAdapter);

        ArrayAdapter<String> maxNotifAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, MAX_NOTIF_OPTIONS);
        spinnerMaxNotifications.setAdapter(maxNotifAdapter);
    }

    private void loadSettings() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";

        repository.getSettingsLiveData(uid).observe(this, entity -> {
            if (entity != null) {
                currentSettings = entity;
                populateUi(entity);
            } else {
                currentSettings = new TouristAlertSettingsEntity(uid);
                populateUi(currentSettings);
            }
        });
    }

    private void populateUi(TouristAlertSettingsEntity settings) {
        switchProximityAlerts.setChecked(settings.isProximityAlertsEnabled);

        if (settings.onlyDuringActiveTrips) {
            rbOnlyActiveTrips.setChecked(true);
        } else {
            rbAlwaysEnabled.setChecked(true);
        }

        // Radius index
        for (int i = 0; i < RADIUS_VALUES.length; i++) {
            if (Math.abs(RADIUS_VALUES[i] - settings.radiusKm) < 0.1) {
                spinnerRadius.setSelection(i);
                break;
            }
        }

        // Min Distance index
        for (int i = 0; i < MIN_DIST_VALUES.length; i++) {
            if (Math.abs(MIN_DIST_VALUES[i] - settings.minDistanceMeters) < 1.0f) {
                spinnerMinDistance.setSelection(i);
                break;
            }
        }

        // Max Notifs index
        for (int i = 0; i < MAX_NOTIF_VALUES.length; i++) {
            if (MAX_NOTIF_VALUES[i] == settings.maxNotificationsPerTrip) {
                spinnerMaxNotifications.setSelection(i);
                break;
            }
        }

        switchSound.setChecked(settings.soundEnabled);
        if (switchNarration != null) {
            switchNarration.setChecked(settings.narrationEnabled);
        }
        switchVibration.setChecked(settings.vibrationEnabled);
        switchSilentMode.setChecked(settings.silentMode);
    }

    private void saveSettings() {
        if (currentSettings == null) {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            String uid = user != null ? user.getUid() : "anonymous";
            currentSettings = new TouristAlertSettingsEntity(uid);
        }

        currentSettings.isProximityAlertsEnabled = switchProximityAlerts.isChecked();
        currentSettings.onlyDuringActiveTrips = rbOnlyActiveTrips.isChecked();

        if (currentSettings.isProximityAlertsEnabled && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }

        int radiusIdx = spinnerRadius.getSelectedItemPosition();
        if (radiusIdx >= 0 && radiusIdx < RADIUS_VALUES.length) {
            currentSettings.radiusKm = RADIUS_VALUES[radiusIdx];
        }

        int minDistIdx = spinnerMinDistance.getSelectedItemPosition();
        if (minDistIdx >= 0 && minDistIdx < MIN_DIST_VALUES.length) {
            currentSettings.minDistanceMeters = MIN_DIST_VALUES[minDistIdx];
        }

        int maxNotifIdx = spinnerMaxNotifications.getSelectedItemPosition();
        if (maxNotifIdx >= 0 && maxNotifIdx < MAX_NOTIF_VALUES.length) {
            currentSettings.maxNotificationsPerTrip = MAX_NOTIF_VALUES[maxNotifIdx];
        }

        currentSettings.soundEnabled = switchSound.isChecked();
        if (switchNarration != null) {
            currentSettings.narrationEnabled = switchNarration.isChecked();
        }
        currentSettings.vibrationEnabled = switchVibration.isChecked();
        currentSettings.silentMode = switchSilentMode.isChecked();

        repository.saveSettings(currentSettings, new TouristAlertSettingsRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(TouristAlertSettingsActivity.this, "Settings saved & synced! 💾", Toast.LENGTH_SHORT).show();
                if (currentSettings.isProximityAlertsEnabled) {
                    Intent serviceIntent = new Intent(TouristAlertSettingsActivity.this, NearbyTouristService.class);
                    serviceIntent.setAction(NearbyTouristService.ACTION_START_SERVICE);
                    androidx.core.content.ContextCompat.startForegroundService(TouristAlertSettingsActivity.this, serviceIntent);
                }
                finish();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(TouristAlertSettingsActivity.this, "Settings saved locally!", Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }
}
