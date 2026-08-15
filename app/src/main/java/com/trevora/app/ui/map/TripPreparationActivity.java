package com.trevora.app.ui.map;

import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.data.repository.PackingRepository;
import com.trevora.app.location.LocationTrackingService;
import com.trevora.app.location.energy.EnergyStation;
import com.trevora.app.location.energy.EnergyStationFinder;
import com.trevora.app.trip.TripEstimator;
import com.trevora.app.ui.packing.TripPackingActivity;

import java.util.List;
import java.util.Locale;

/**
 * Activity providing pre-flight Trip Preparation review before starting navigation:
 * Displays Weather Forecast, Packing Progress, Vehicle Status, Nearby Fuel/EV Stations,
 * Tourist Places, Est. Travel Time, Est. Fuel Cost, Est. Charging Stops, and Total Distance.
 */
public class TripPreparationActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";
    public static final String EXTRA_VEHICLE_ID = "extra_vehicle_id";

    private String tripId;
    private String vehicleId;

    private TripEntity currentTrip;
    private VehicleEntity currentVehicle;

    private TextView tvTripTitle, tvDistance, tvDuration, tvCost, tvStops;
    private TextView tvWeatherTemp, tvWeatherDesc, tvWeatherDetails;
    private LinearProgressIndicator progressPacking;
    private TextView tvPackingCounter;
    private TextView tvVehicleName, tvVehicleSpecs;
    private TextView tvStationTitle, tvTouristPlaces;
    private RecyclerView rvStations;
    private EnergyStationAdapter stationAdapter;

    public static Intent newIntent(Context context, String tripId, String vehicleId) {
        Intent intent = new Intent(context, TripPreparationActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        intent.putExtra(EXTRA_VEHICLE_ID, vehicleId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!com.trevora.app.auth.GuestAccessGuard.check(this)) {
            finish();
            return;
        }
        setContentView(R.layout.activity_trip_preparation);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        vehicleId = getIntent().getStringExtra(EXTRA_VEHICLE_ID);

        bindViews();
        loadPreparationData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_prep);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvTripTitle = findViewById(R.id.tv_prep_trip_title);
        tvDistance = findViewById(R.id.tv_prep_distance);
        tvDuration = findViewById(R.id.tv_prep_duration);
        tvCost = findViewById(R.id.tv_prep_cost);
        tvStops = findViewById(R.id.tv_prep_stops);

        tvWeatherTemp = findViewById(R.id.tv_prep_weather_temp);
        tvWeatherDesc = findViewById(R.id.tv_prep_weather_desc);
        tvWeatherDetails = findViewById(R.id.tv_prep_weather_details);

        progressPacking = findViewById(R.id.progress_prep_packing);
        tvPackingCounter = findViewById(R.id.tv_prep_packing_counter);

        tvVehicleName = findViewById(R.id.tv_prep_vehicle_name);
        tvVehicleSpecs = findViewById(R.id.tv_prep_vehicle_specs);

        tvStationTitle = findViewById(R.id.tv_prep_station_title);
        tvTouristPlaces = findViewById(R.id.tv_prep_tourist_places);

        rvStations = findViewById(R.id.rv_prep_stations);
        rvStations.setLayoutManager(new LinearLayoutManager(this));
        stationAdapter = new EnergyStationAdapter(this);
        rvStations.setAdapter(stationAdapter);

        Button btnManagePacking = findViewById(R.id.btn_prep_manage_packing);
        btnManagePacking.setOnClickListener(v -> {
            if (tripId != null) {
                startActivity(TripPackingActivity.newIntent(this, tripId));
            }
        });

        Button btnChangeVehicle = findViewById(R.id.btn_prep_change_vehicle);
        btnChangeVehicle.setOnClickListener(v -> {
            VehicleSelectionBottomSheetDialog dialog = VehicleSelectionBottomSheetDialog.newInstance(null, vehicle -> {
                currentVehicle = vehicle;
                renderVehicleInfo();
                recalculateEstimations();
            });
            dialog.show(getSupportFragmentManager(), "prep_change_vehicle");
        });

        Button btnConfirmStart = findViewById(R.id.btn_prep_confirm_start);
        btnConfirmStart.setOnClickListener(v -> confirmAndStartTrip());
    }

    private void loadPreparationData() {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            String userId = currentUser != null ? currentUser.getUid() : "anonymous";

            if (tripId == null || tripId.isEmpty()) {
                List<TripEntity> allTrips = null;
                if (!"anonymous".equals(userId) && !com.trevora.app.auth.GuestSessionManager.isGuestMode(getApplicationContext())) {
                    allTrips = db.tripDao().getAllByUser(userId);
                }
                if (allTrips != null && !allTrips.isEmpty()) {
                    currentTrip = allTrips.get(0);
                    tripId = currentTrip.id;
                } else {
                    tripId = "default_prep_trip";
                }
            } else {
                currentTrip = db.tripDao().getById(tripId);
            }

            if (vehicleId != null) {
                currentVehicle = db.vehicleDao().getById(vehicleId);
            }
            if (currentVehicle == null) {
                currentVehicle = db.vehicleDao().getPreferredVehicle(userId);
            }

            int totalPacking = db.packingDao().getTotalCountForTrip(tripId);
            int completedPacking = db.packingDao().getCompletedCountForTrip(tripId);

            // Auto-populate default packing checklist if empty
            if (totalPacking == 0) {
                PackingRepository.getInstance(getApplicationContext()).applyTemplate(tripId, "WEEKEND_GETAWAY", null);
                totalPacking = db.packingDao().getTotalCountForTrip(tripId);
                completedPacking = db.packingDao().getCompletedCountForTrip(tripId);
            }

            final int finalTotal = totalPacking;
            final int finalCompleted = completedPacking;

            runOnUiThread(() -> {
                renderTripInfo();
                renderVehicleInfo();
                renderPackingProgress(finalCompleted, finalTotal);
                recalculateEstimations();
            });
        });
    }

    private void renderTripInfo() {
        if (currentTrip != null && currentTrip.title != null && !currentTrip.title.isEmpty()) {
            tvTripTitle.setText(currentTrip.title);
        } else {
            tvTripTitle.setText("Not available");
        }
    }

    private void renderVehicleInfo() {
        if (currentVehicle != null) {
            tvVehicleName.setText(currentVehicle.name != null ? currentVehicle.name : currentVehicle.vehicleType);
            if (currentVehicle.isElectric()) {
                tvVehicleSpecs.setText(String.format(Locale.US,
                        "Battery: %.1f kWh • Mileage: %.1f km/kWh • Plug: %s",
                        currentVehicle.batteryCapacityKwh, currentVehicle.mileage,
                        currentVehicle.chargingConnector != null ? currentVehicle.chargingConnector : "CCS2"));
                tvStationTitle.setText("⚡ Nearby EV Charging Stations");
            } else {
                tvVehicleSpecs.setText(String.format(Locale.US,
                        "Tank: %.1f L • Mileage: %.1f km/L • Fuel: %s",
                        currentVehicle.fuelTankCapacityLiters, currentVehicle.mileage,
                        currentVehicle.fuelType != null ? currentVehicle.fuelType : "Petrol"));
                tvStationTitle.setText("⛽ Nearby Fuel / Gas Stations");
            }
        } else {
            tvVehicleName.setText("Not available");
            tvVehicleSpecs.setText("Not available");
        }
    }

    private void renderPackingProgress(int completed, int total) {
        if (total > 0) {
            int percent = (completed * 100) / total;
            progressPacking.setProgress(percent);
            tvPackingCounter.setText(String.format(Locale.US, "%d of %d items packed • %d%% ready", completed, total, percent));
        } else {
            progressPacking.setProgress(100);
            tvPackingCounter.setText("Checklist empty • Ready to go!");
        }
    }

    private void recalculateEstimations() {
        if (currentTrip == null || currentTrip.distanceKm <= 0) {
            tvDistance.setText("Not available");
            tvDuration.setText("Not available");
            tvCost.setText("Not available");
            tvStops.setText("Not available");
            tvWeatherTemp.setText("Not available");
            tvWeatherDesc.setText("Not available");
            tvWeatherDetails.setText("Not available");
            tvTouristPlaces.setText("Not available");
            stationAdapter.setStations(new java.util.ArrayList<>());
            return;
        }

        double distKm = currentTrip.distanceKm;
        TripEstimator.EstimationResult result = TripEstimator.calculateEstimations(distKm, currentVehicle);

        tvDistance.setText(String.format(Locale.US, "%.1f km", result.totalDistanceKm));
        tvDuration.setText(result.travelTimeFormatted);
        tvCost.setText(String.format(Locale.US, "₹ %,d", (int) result.estimatedCostInr));

        if (currentVehicle != null && currentVehicle.isElectric()) {
            tvStops.setText(result.evChargingStopsRequired + " Stops");
        } else {
            tvStops.setText("0 Stops");
        }

        // Fetch real weather for destination or current GPS location
        fetchWeatherForTripOrLocation();

        // Load real nearby tourist places from TelanganaTouristRepository
        List<com.trevora.app.data.model.TouristPlace> realPlaces = com.trevora.app.data.repository.TelanganaTouristRepository.getInstance().getAllPlaces();
        if (realPlaces != null && !realPlaces.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            int count = 0;
            for (com.trevora.app.data.model.TouristPlace p : realPlaces) {
                if (count > 0) sb.append(" • ");
                sb.append(p.getName());
                count++;
                if (count >= 5) break;
            }
            tvTouristPlaces.setText(sb.toString());
        } else {
            tvTouristPlaces.setText("Not available");
        }

        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this)
                    .getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            List<EnergyStation> stations = EnergyStationFinder.findNearbyStations(location, currentVehicle);
                            stationAdapter.setStations(stations);
                        } else {
                            if (tvStationTitle != null) tvStationTitle.setText("Nearby Stations (Location unavailable)");
                        }
                    });
        } else {
            if (tvStationTitle != null) tvStationTitle.setText("Nearby Stations (Location permission required)");
        }
    }

    private void fetchWeatherForTripOrLocation() {
        double targetLat = 0.0;
        double targetLon = 0.0;

        if (currentTrip != null) {
            if (currentTrip.destination != null && !currentTrip.destination.isEmpty()) {
                List<com.trevora.app.data.model.TouristPlace> places = com.trevora.app.data.repository.TelanganaTouristRepository.getInstance().getAllPlaces();
                for (com.trevora.app.data.model.TouristPlace p : places) {
                    if (currentTrip.destination.equalsIgnoreCase(p.getName())) {
                        targetLat = p.getLatitude();
                        targetLon = p.getLongitude();
                        break;
                    }
                }
            }

            if (targetLat == 0.0 && currentTrip.coordinatesJson != null && !currentTrip.coordinatesJson.isEmpty()) {
                try {
                    org.json.JSONArray array = new org.json.JSONArray(currentTrip.coordinatesJson);
                    if (array.length() > 0) {
                        org.json.JSONObject lastObj = array.getJSONObject(array.length() - 1);
                        targetLat = lastObj.getDouble("lat");
                        targetLon = lastObj.getDouble("lng");
                    }
                } catch (Exception ignored) {}
            }
        }

        if (targetLat != 0.0 && targetLon != 0.0) {
            fetchWeatherForCoordinates(targetLat, targetLon, "Destination");
        } else if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this)
                    .getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            fetchWeatherForCoordinates(location.getLatitude(), location.getLongitude(), "Current Location");
                        } else {
                            showWeatherUnavailable("Location unavailable");
                        }
                    })
                    .addOnFailureListener(e -> showWeatherUnavailable("Location unavailable"));
        } else {
            showWeatherUnavailable("Location permission required");
        }
    }

    private void fetchWeatherForCoordinates(double lat, double lon, String label) {
        com.trevora.app.data.repository.WeatherRepository.getInstance(this).fetchWeatherForLocation(
                lat, lon, new com.trevora.app.data.repository.WeatherRepository.WeatherCallback() {
                    @Override
                    public void onWeatherLoaded(com.trevora.app.data.repository.WeatherRepository.WeatherData data) {
                        if (data != null) {
                            tvWeatherTemp.setText((data.weatherIcon != null ? data.weatherIcon + " " : "") + data.temp);
                            tvWeatherDesc.setText(data.condition + " (" + label + ")");
                            tvWeatherDetails.setText("Humidity: " + data.humidity + " • Wind: " + data.windSpeed);
                        } else {
                            showWeatherUnavailable("Weather unavailable");
                        }
                    }

                    @Override
                    public void onError(String message) {
                        showWeatherUnavailable("Weather unavailable");
                    }
                });
    }

    private void showWeatherUnavailable(String reason) {
        tvWeatherTemp.setText("--°C");
        tvWeatherDesc.setText("Weather unavailable");
        tvWeatherDetails.setText(reason);
    }

    private void confirmAndStartTrip() {
        Intent intent = new Intent(this, LocationTrackingService.class);
        intent.setAction(LocationTrackingService.ACTION_START);

        if (currentVehicle != null) {
            intent.putExtra("extra_vehicle_id", currentVehicle.id);
            intent.putExtra("extra_vehicle_name", currentVehicle.name);
        }

        ContextCompat.startForegroundService(this, intent);
        Toast.makeText(this, "🚀 Trip started! Tracking location & route...", Toast.LENGTH_LONG).show();
        finish();
    }
}
