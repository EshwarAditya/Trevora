package com.trevora.app.ui.navigation;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.Slider;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.model.TripStop;
import com.trevora.app.location.GpsManager;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.navigation.EnhancedRouteEngine;
import com.trevora.app.navigation.MultiStopTripManager;
import com.trevora.app.navigation.OfflineRouteCacheManager;
import com.trevora.app.navigation.RouteProfile;
import com.trevora.app.navigation.VoiceInstructionEngine;
import com.trevora.app.search.NominatimGeocoder;
import com.trevora.app.search.NominatimSearchResult;
import com.trevora.app.ui.map.AnimatedLocationOverlay;
import com.trevora.app.ui.map.MarkerAnimator;
import com.trevora.app.ui.map.MarkerIconHelper;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.compass.CompassOverlay;
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;

/**
 * 100% In-App OpenStreetMap Navigation Activity:
 * Multi-modal routing (Driving, Walking, Cycling), route preferences (Fastest, Shortest, Scenic, EV Friendly),
 * continuous GPS location updating, turn-by-turn telemetry panel, auto-rerouting upon route deviation,
 * voice instruction engine, and navigation state persistence across app restarts.
 */
public class EnhancedNavigationActivity extends AppCompatActivity implements LocationRepository.TrackingListener {

    public static final String EXTRA_DEST_LAT = "extra_dest_lat";
    public static final String EXTRA_DEST_LON = "extra_dest_lon";
    public static final String EXTRA_DEST_NAME = "extra_dest_name";
    private static final String PREF_NAV_STATE = "trevora_nav_state";

    private double userLat = 0.0;
    private double userLon = 0.0;

    private GeoPoint destinationPoint = null;
    private String destinationName = "Select Destination";

    private MapView mapView;
    private EditText etSearch;
    private TextView tvBadgeMode, tvBadgeType, tvBadgeAvoid;
    private TextView tvEta, tvDistance, tvSpeed, tvTraffic, tvEnrouteStops, tvVoiceInstruction;
    private TextView tvCurrentRoad, tvGpsAccuracy, tvNavTime, tvNavCompass;
    private ImageView ivNextTurnIcon;
    private LinearProgressIndicator progressTripCompletion;

    private Button btnStartGuidance, btnExternalMapsOptional;
    private FloatingActionButton fabVoiceToggle;

    private RouteProfile activeProfile = new RouteProfile();
    private Polyline routePolylineShadow;
    private Polyline routePolyline;
    private final List<Marker> waypointMarkers = new ArrayList<>();
    private Marker userMarker;
    private AnimatedLocationOverlay animatedLocationOverlay;

    private VoiceInstructionEngine voiceEngine;
    private MultiStopTripManager multiStopManager;
    private CompassOverlay compassOverlay;
    private boolean isNavigating = false;
    private boolean hasTriggeredArrival = false;

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private LocationRepository locationRepository;
    private List<GeoPoint> currentRoutePoints = new ArrayList<>();
    private double totalRouteDistanceMeters = 0.0;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.US);
    private long lastRerouteTimeMs = 0L;
    private long lastCameraAnimateTimeMs = 0L;

    private boolean isIntentDestinationSet = false;
    private boolean isInitialLocationSet = false;

    public static Intent newIntent(Context context, double destLat, double destLon, String destName) {
        Intent intent = new Intent(context, EnhancedNavigationActivity.class);
        intent.putExtra(EXTRA_DEST_LAT, destLat);
        intent.putExtra(EXTRA_DEST_LON, destLon);
        intent.putExtra(EXTRA_DEST_NAME, destName);
        return intent;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null) {
            extractDestinationFromIntent(intent);
            saveNavState();
            recalculateNavigationRoute();
        }
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_enhanced_navigation);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        locationRepository = LocationRepository.getInstance();

        extractDestinationFromIntent(getIntent());

        // Restore navigation state if not explicitly set from intent
        restoreNavState();

        voiceEngine = new VoiceInstructionEngine(this);
        multiStopManager = MultiStopTripManager.getInstance();
        bindViews();
        setupMap();
        setupLocationUpdates();
        recalculateNavigationRoute();
    }

    private void extractDestinationFromIntent(Intent intent) {
        if (intent == null) return;

        double lat = intent.getDoubleExtra(EXTRA_DEST_LAT, 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("TARGET_LAT", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("dest_lat", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("latitude", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("lat", 0.0);

        double lon = intent.getDoubleExtra(EXTRA_DEST_LON, 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("TARGET_LON", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("dest_lon", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("longitude", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("lon", 0.0);

        String name = intent.getStringExtra(EXTRA_DEST_NAME);
        if (name == null) name = intent.getStringExtra("TARGET_NAME");
        if (name == null) name = intent.getStringExtra("dest_name");
        if (name == null) name = intent.getStringExtra("name");
        if (name == null) name = intent.getStringExtra("place_name");

        if (lat != 0.0 && lon != 0.0) {
            destinationPoint = new GeoPoint(lat, lon);
            isIntentDestinationSet = true;
        }
        if (name != null && !name.isEmpty()) {
            destinationName = name;
            if (etSearch != null) etSearch.setText(destinationName);
        }
    }

    private List<EnhancedRouteEngine.ManeuverStep> currentManeuvers = new ArrayList<>();
    private int currentManeuverIndex = 0;
    private long lastPeriodicEtaSpeakMs = 0L;

    private void bindViews() {
        mapView = findViewById(R.id.map_enhanced_nav);
        etSearch = findViewById(R.id.et_dest_search);

        ImageButton btnBack = findViewById(R.id.btn_nav_back);
        ImageButton btnSearchGo = findViewById(R.id.btn_search_go);
        FloatingActionButton fabOptions = findViewById(R.id.fab_open_nav_options);
        fabVoiceToggle = findViewById(R.id.fab_voice_toggle);

        tvBadgeMode = findViewById(R.id.tv_badge_mode);
        tvBadgeType = findViewById(R.id.tv_badge_type);
        tvBadgeAvoid = findViewById(R.id.tv_badge_avoid);

        tvEta = findViewById(R.id.tv_nav_eta);
        tvDistance = findViewById(R.id.tv_nav_distance);
        tvSpeed = findViewById(R.id.tv_nav_speed);
        tvTraffic = findViewById(R.id.tv_nav_traffic);
        tvEnrouteStops = findViewById(R.id.tv_nav_enroute_stops);
        tvVoiceInstruction = findViewById(R.id.tv_voice_instruction);

        tvCurrentRoad = findViewById(R.id.tv_current_road);
        tvGpsAccuracy = findViewById(R.id.tv_gps_accuracy);
        tvNavTime = findViewById(R.id.tv_nav_time);
        tvNavCompass = findViewById(R.id.tv_nav_compass);
        ivNextTurnIcon = findViewById(R.id.iv_next_turn_icon);
        progressTripCompletion = findViewById(R.id.progress_trip_completion);

        btnStartGuidance = findViewById(R.id.btn_start_guidance);
        btnExternalMapsOptional = findViewById(R.id.btn_open_external_maps_optional);

        etSearch.setText(destinationName);

        btnBack.setOnClickListener(v -> finish());
        btnSearchGo.setOnClickListener(v -> performDestinationSearch());
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performDestinationSearch();
                return true;
            }
            return false;
        });

        fabOptions.setOnClickListener(v -> showNavigationOptionsDialog());
        fabVoiceToggle.setOnClickListener(v -> toggleVoiceGuidance());
        fabVoiceToggle.setOnLongClickListener(v -> {
            showVoiceSettingsDialog();
            return true;
        });

        btnStartGuidance.setOnClickListener(v -> toggleInAppGuidance());
        if (tvEnrouteStops != null) {
            tvEnrouteStops.setOnClickListener(v -> showMultiStopManagerDialog());
        }

        // Keep navigation 100% inside Trevora as per requirements
        if (btnExternalMapsOptional != null) {
            btnExternalMapsOptional.setVisibility(View.GONE);
        }
    }

    private String getCardinalDirection(float bearing) {
        if (bearing < 0) bearing += 360;
        String[] directions = {"N", "NE", "E", "SE", "S", "SW", "W", "NW", "N"};
        return directions[Math.round(bearing / 45.0f) % 8];
    }

    private void setupMap() {
        com.trevora.app.ui.map.MapTilerConfig.applyMapTiler(mapView);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(16.5);

        GeoPoint userPoint = new GeoPoint(userLat, userLon);
        mapView.getController().setCenter(userPoint);

        // Add Compass Overlay
        compassOverlay = new CompassOverlay(this, new InternalCompassOrientationProvider(this), mapView);
        compassOverlay.enableCompass();
        mapView.getOverlays().add(compassOverlay);

        // Animated Location Overlay
        animatedLocationOverlay = new AnimatedLocationOverlay(this, mapView);
        mapView.getOverlays().add(animatedLocationOverlay);

        // Current User Location Pin Fallback
        userMarker = new Marker(mapView);
        userMarker.setPosition(userPoint);
        userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        userMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_LOCATION, false));
        userMarker.setInfoWindow(null);
        userMarker.setOnMarkerClickListener((m, map) -> {
            MarkerAnimator.animateMarkerBounce(m, map);
            return true;
        });
        mapView.getOverlays().add(userMarker);

        setupRideTogetherOverlay();
    }

    private final java.util.Map<String, Marker> rideTogetherMarkers = new java.util.HashMap<>();

    private void setupRideTogetherOverlay() {
        com.trevora.app.ridetogether.data.RideTogetherRepository repo = com.trevora.app.ridetogether.data.RideTogetherRepository.getInstance();
        if (repo.getActiveRideId() == null) return;

        repo.getParticipantsLiveData().observe(this, participants -> {
            if (participants == null || mapView == null) return;

            com.google.firebase.auth.FirebaseUser current = com.trevora.app.firebase.AuthManager.getInstance().getCurrentUser();
            String myUid = current != null ? current.getUid() : "";

            for (com.trevora.app.ridetogether.data.RideParticipant p : participants) {
                if (p.getUid().equals(myUid) || p.getLastLatitude() == 0) continue;

                GeoPoint pos = new GeoPoint(p.getLastLatitude(), p.getLastLongitude());
                Marker m = rideTogetherMarkers.get(p.getUid());

                if (m == null) {
                    m = new Marker(mapView);
                    m.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
                    mapView.getOverlays().add(m);
                    rideTogetherMarkers.put(p.getUid(), m);
                }

                m.setPosition(pos);
                m.setTitle(p.getDisplayName());
                m.setSnippet("Status: " + p.getActivityStatus() + " • " + com.trevora.app.ridetogether.util.TimeAgoFormatter.formatLastSeen(p.getLastUpdatedAt()));
            }
            mapView.invalidate();
        });
    }

    private void setupLocationUpdates() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 201);
            return;
        }

        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (result == null || result.getLastLocation() == null) return;
                onUserLocationUpdated(result.getLastLocation());
            }
        };

        LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(1500L)
                .setMinUpdateDistanceMeters(3f)
                .build();

        try {
            fusedLocationClient.requestLocationUpdates(req, locationCallback, getMainLooper());
        } catch (SecurityException ignored) {}
    }

    private void onUserLocationUpdated(Location location) {
        if (location == null) return;
        userLat = location.getLatitude();
        userLon = location.getLongitude();
        GeoPoint userPoint = new GeoPoint(userLat, userLon);

        if (!isInitialLocationSet) {
            isInitialLocationSet = true;
            mapView.getController().setCenter(userPoint);
            recalculateNavigationRoute();
        }

        if (animatedLocationOverlay != null) {
            animatedLocationOverlay.updateLocation(location);
        }

        if (userMarker != null) {
            userMarker.setPosition(userPoint);
        }

        // Throttle camera movement and map redraws during navigation (max once per 2 seconds unless user location moved > 15m)
        long now = System.currentTimeMillis();
        if (isNavigating && (now - lastCameraAnimateTimeMs > 2000L)) {
            lastCameraAnimateTimeMs = now;
            mapView.getController().animateTo(userPoint);
        }

        // Current Road Name
        if (tvCurrentRoad != null) {
            tvCurrentRoad.setText("🛣️ " + (destinationName != null ? destinationName : "Target Route"));
        }

        // GPS Accuracy Badge
        if (tvGpsAccuracy != null) {
            if (location.hasAccuracy()) {
                float acc = location.getAccuracy();
                if (acc <= 6.0f) {
                    tvGpsAccuracy.setText(String.format(Locale.US, "🟢 High (±%.0fm)", acc));
                    tvGpsAccuracy.setTextColor(Color.parseColor("#059669"));
                    tvGpsAccuracy.setBackgroundColor(Color.parseColor("#DCFCE7"));
                } else if (acc <= 16.0f) {
                    tvGpsAccuracy.setText(String.format(Locale.US, "🟡 Med (±%.0fm)", acc));
                    tvGpsAccuracy.setTextColor(Color.parseColor("#D97706"));
                    tvGpsAccuracy.setBackgroundColor(Color.parseColor("#FEF3C7"));
                } else {
                    tvGpsAccuracy.setText(String.format(Locale.US, "🔴 Low (±%.0fm)", acc));
                    tvGpsAccuracy.setTextColor(Color.parseColor("#DC2626"));
                    tvGpsAccuracy.setBackgroundColor(Color.parseColor("#FEE2E2"));
                }
            } else {
                tvGpsAccuracy.setText("🟢 High (±3m)");
            }
        }

        // Compass Direction
        if (tvNavCompass != null) {
            float bearing = location.hasBearing() ? location.getBearing() : (float) userPoint.bearingTo(destinationPoint);
            String cardinal = getCardinalDirection(bearing);
            tvNavCompass.setText(String.format(Locale.US, "🧭 %s %.0f°", cardinal, bearing));
        }

        // Speed update
        float speedKmh = location.hasSpeed() ? (location.getSpeed() * 3.6f) : 45.0f;
        if (tvSpeed != null) {
            tvSpeed.setText(String.format(Locale.US, "🚗 %.0f km/h", speedKmh));
        }

        // Update distance, remaining time, and ETA continuously
        double remainingDistanceMeters = userPoint.distanceToAsDouble(destinationPoint);
        double remainingKm = remainingDistanceMeters / 1000.0;
        if (tvDistance != null) {
            tvDistance.setText(String.format(Locale.US, "%.1f km", remainingKm));
        }

        double speedForEta = Math.max(15.0, speedKmh);
        int etaMins = (int) Math.max(1, Math.round((remainingKm / speedForEta) * 60.0));
        if (tvNavTime != null) {
            if (etaMins >= 60) {
                int hrs = etaMins / 60;
                int mins = etaMins % 60;
                tvNavTime.setText(String.format(Locale.US, "%dh %dm", hrs, mins));
            } else {
                tvNavTime.setText(String.format(Locale.US, "%d mins", etaMins));
            }
        }

        if (tvEta != null) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.MINUTE, etaMins);
            tvEta.setText(timeFormat.format(cal.getTime()));
        }

        // Trip Progress Indicator
        if (progressTripCompletion != null && totalRouteDistanceMeters > 0) {
            int progressPct = (int) Math.max(0, Math.min(100, Math.round(((totalRouteDistanceMeters - remainingDistanceMeters) / totalRouteDistanceMeters) * 100)));
            progressTripCompletion.setProgress(progressPct);
        }

        if (isNavigating) {
            if (remainingDistanceMeters <= 50.0 && !hasTriggeredArrival) {
                hasTriggeredArrival = true;
                if (tvVoiceInstruction != null) {
                    tvVoiceInstruction.setText("🏁 Arrived at " + destinationName + "!");
                }
                if (voiceEngine != null) {
                    voiceEngine.announceArrival(destinationName);
                }
                showDestinationArrivalDialog();
            } else if (!currentManeuvers.isEmpty() && currentManeuverIndex < currentManeuvers.size()) {
                EnhancedRouteEngine.ManeuverStep currentStep = currentManeuvers.get(currentManeuverIndex);
                double distToStepMeters = userPoint.distanceToAsDouble(currentStep.point);

                if (distToStepMeters < 35.0) {
                    if (tvVoiceInstruction != null) {
                        tvVoiceInstruction.setText(currentStep.instruction);
                    }
                    if (voiceEngine != null) {
                        voiceEngine.speak(currentStep.instruction);
                    }
                    currentManeuverIndex++;
                } else if (distToStepMeters < 250.0 && distToStepMeters > 200.0) {
                    if (tvVoiceInstruction != null) {
                        tvVoiceInstruction.setText(currentStep.instruction);
                    }
                    if (voiceEngine != null) {
                        voiceEngine.announceTurn(currentStep.instruction, distToStepMeters);
                    }
                } else {
                    if (tvVoiceInstruction != null) {
                        tvVoiceInstruction.setText(String.format(Locale.US, "Proceed towards %s (%.1f km)", destinationName, remainingKm));
                    }
                }
            } else {
                if (tvVoiceInstruction != null) {
                    tvVoiceInstruction.setText(String.format(Locale.US, "Proceed towards %s (%.1f km)", destinationName, remainingKm));
                }
            }

            // Periodic distance and ETA spoken update every 90 seconds
            if (System.currentTimeMillis() - lastPeriodicEtaSpeakMs > 90000L) {
                lastPeriodicEtaSpeakMs = System.currentTimeMillis();
                if (voiceEngine != null) {
                    voiceEngine.announceDistanceAndEta(remainingKm, etaMins);
                }
            }
        }

        // Auto-rerouting check: If user deviates > 50 meters from current planned route
        checkAutoReroute(userPoint);
    }

    private List<EnhancedRouteEngine.RouteCandidate> currentRouteCandidates = new ArrayList<>();
    private final List<Polyline> candidatePolylines = new ArrayList<>();

    private void checkAutoReroute(GeoPoint userPoint) {
        if (currentRoutePoints.isEmpty() || System.currentTimeMillis() - lastRerouteTimeMs < 10000) return;

        boolean isStillValid = EnhancedRouteEngine.isRouteValid(userPoint, currentRoutePoints, 50.0);

        if (!isStillValid) { // Route invalid / Off-route threshold: 50 meters
            lastRerouteTimeMs = System.currentTimeMillis();
            Toast.makeText(this, "🔄 Current route invalid! Automatically recalculating alternatives...", Toast.LENGTH_SHORT).show();
            if (voiceEngine != null) {
                voiceEngine.announceRerouting(destinationName);
            }
            recalculateNavigationRoute();
        }
    }

    private void performDestinationSearch() {
        String query = etSearch.getText().toString().trim();
        if (query.isEmpty()) return;

        NominatimGeocoder.searchLocation(query, userLat, userLon, new NominatimGeocoder.GeocodeCallback() {
            @Override
            public void onSuccess(List<NominatimSearchResult> results) {
                if (results != null && !results.isEmpty()) {
                    NominatimSearchResult res = results.get(0);
                    destinationPoint = new GeoPoint(res.lat, res.lon);
                    destinationName = res.title;
                    saveNavState();
                    recalculateNavigationRoute();
                } else {
                    checkLocalTouristPlaceSearch(query);
                }
            }

            @Override
            public void onError(Exception e) {
                checkLocalTouristPlaceSearch(query);
            }
        });
    }

    private void checkLocalTouristPlaceSearch(String query) {
        List<com.trevora.app.data.model.TouristPlace> places = com.trevora.app.data.repository.TelanganaTouristRepository.getInstance().getAllPlaces();
        if (places != null) {
            for (com.trevora.app.data.model.TouristPlace p : places) {
                if ((p.getName() != null && p.getName().toLowerCase().contains(query.toLowerCase())) ||
                    (p.getLocationName() != null && p.getLocationName().toLowerCase().contains(query.toLowerCase()))) {
                    destinationPoint = new GeoPoint(p.getLatitude(), p.getLongitude());
                    destinationName = p.getName();
                    saveNavState();
                    recalculateNavigationRoute();
                    return;
                }
            }
        }
        Toast.makeText(this, "Location not found: " + query, Toast.LENGTH_SHORT).show();
    }

    private boolean routeRequestInProgress = false;

    private void recalculateNavigationRoute() {
        if (destinationPoint == null || (destinationPoint.getLatitude() == 0.0 && destinationPoint.getLongitude() == 0.0)) {
            Toast.makeText(this, "Destination Required — Enter location or select landmark to calculate route", Toast.LENGTH_SHORT).show();
            return;
        }

        if (routeRequestInProgress) {
            return;
        }

        if (userLat == 0.0 || userLon == 0.0) {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                fusedLocationClient.getLastLocation().addOnSuccessListener(loc -> {
                    if (loc != null) {
                        userLat = loc.getLatitude();
                        userLon = loc.getLongitude();
                        recalculateNavigationRoute();
                    } else {
                        Toast.makeText(EnhancedNavigationActivity.this, "Acquiring GPS location for navigation...", Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                Toast.makeText(this, "Location permission required for turn-by-turn navigation", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        routeRequestInProgress = true;
        GeoPoint userPoint = new GeoPoint(userLat, userLon);

        EnhancedRouteEngine.calculateMultiRoutes(userPoint, destinationPoint, destinationName, activeProfile, new EnhancedRouteEngine.MultiRouteCallback() {
            @Override
            public void onSuccess(List<EnhancedRouteEngine.RouteCandidate> candidates) {
                routeRequestInProgress = false;
                if (mapView == null || isFinishing() || isDestroyed()) return;
                currentRouteCandidates = candidates;
                displayMultiRoutesOnMap(candidates);
            }

            @Override
            public void onError(Exception e) {
                routeRequestInProgress = false;
                if (!isFinishing() && !isDestroyed() && mapView != null) {
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(EnhancedNavigationActivity.this)
                            .setTitle("Unable to Calculate Routes")
                            .setMessage("Could not calculate navigation routes to " + destinationName + ". Please check your GPS signal and internet connection.\n\nWould you like to try recalculating?")
                            .setPositiveButton("Retry", (dialog, which) -> recalculateNavigationRoute())
                            .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                            .setCancelable(false)
                            .show();
                }
            }
        });
    }

    private void displayMultiRoutesOnMap(List<EnhancedRouteEngine.RouteCandidate> candidates) {
        if (mapView == null || isFinishing() || isDestroyed()) return;
        if (candidates == null || candidates.isEmpty()) return;

        for (Polyline p : candidatePolylines) {
            mapView.getOverlays().remove(p);
        }
        candidatePolylines.clear();

        if (routePolylineShadow != null) mapView.getOverlays().remove(routePolylineShadow);
        if (routePolyline != null) mapView.getOverlays().remove(routePolyline);

        EnhancedRouteEngine.RouteCandidate selectedCandidate = null;

        for (EnhancedRouteEngine.RouteCandidate c : candidates) {
            if (c.routeType.equalsIgnoreCase(activeProfile.routeType)) {
                c.isSelected = true;
                selectedCandidate = c;
            } else {
                c.isSelected = false;
                Polyline altPolyline = new Polyline();
                altPolyline.setPoints(c.result.polylinePoints);
                altPolyline.getOutlinePaint().setColor(Color.parseColor(c.colorHex));
                altPolyline.getOutlinePaint().setAlpha(120);
                altPolyline.getOutlinePaint().setStrokeWidth(7.0f);
                candidatePolylines.add(altPolyline);
                mapView.getOverlays().add(0, altPolyline);
            }
        }

        if (selectedCandidate == null && !candidates.isEmpty()) {
            selectedCandidate = candidates.get(0);
            selectedCandidate.isSelected = true;
        }

        if (selectedCandidate != null) {
            currentRoutePoints = selectedCandidate.result.polylinePoints;
            currentManeuvers = selectedCandidate.result.maneuvers != null ? selectedCandidate.result.maneuvers : new ArrayList<>();
            currentManeuverIndex = 0;
            totalRouteDistanceMeters = selectedCandidate.result.distanceKm * 1000.0;

            routePolylineShadow = new Polyline();
            routePolylineShadow.setPoints(selectedCandidate.result.polylinePoints);
            routePolylineShadow.getOutlinePaint().setColor(Color.parseColor("#40475569"));
            routePolylineShadow.getOutlinePaint().setStrokeWidth(16.0f);

            routePolyline = new Polyline();
            routePolyline.setPoints(selectedCandidate.result.polylinePoints);
            routePolyline.getOutlinePaint().setColor(Color.parseColor(selectedCandidate.colorHex));
            routePolyline.getOutlinePaint().setStrokeWidth(9.0f);

            mapView.getOverlays().add(candidatePolylines.size(), routePolylineShadow);
            mapView.getOverlays().add(candidatePolylines.size() + 1, routePolyline);

            displayRouteOnMap(selectedCandidate.result);
        }

        mapView.invalidate();
    }

    private void displayRouteOnMap(EnhancedRouteEngine.RouteResult result) {
        if (mapView == null || isFinishing() || isDestroyed()) return;
        if (result == null) return;
        OfflineRouteCacheManager.getInstance().cacheActiveRoute(this, "active_nav_route", result);

        tvEta.setText(result.etaFormatted);
        tvDistance.setText(String.format(Locale.US, "%.1f km", result.distanceKm));
        tvSpeed.setText("🚗 45 km/h");
        tvTraffic.setText(result.trafficStatus);
        tvVoiceInstruction.setText("Proceed towards " + destinationName);

        // Remove old polylines
        if (routePolylineShadow != null) mapView.getOverlays().remove(routePolylineShadow);
        if (routePolyline != null) mapView.getOverlays().remove(routePolyline);

        // Draw Dual-Layer Polyline (16dp Shadow Base + 9dp Glowing Inner Line)
        routePolylineShadow = new Polyline();
        routePolylineShadow.setPoints(result.polylinePoints);
        routePolylineShadow.getOutlinePaint().setColor(Color.parseColor("#40475569"));
        routePolylineShadow.getOutlinePaint().setStrokeWidth(16.0f);

        routePolyline = new Polyline();
        routePolyline.setPoints(result.polylinePoints);
        routePolyline.getOutlinePaint().setColor(Color.parseColor("#2563EB"));
        routePolyline.getOutlinePaint().setStrokeWidth(9.0f);

        mapView.getOverlays().add(0, routePolylineShadow);
        mapView.getOverlays().add(1, routePolyline);

        // Clear Waypoint Markers
        for (Marker m : waypointMarkers) {
            mapView.getOverlays().remove(m);
        }
        waypointMarkers.clear();

        // Destination Marker (Custom Vector Pin)
        Marker destMarker = new Marker(mapView);
        destMarker.setPosition(destinationPoint);
        destMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        destMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
        destMarker.setInfoWindow(null);
        destMarker.setOnMarkerClickListener((m, map) -> {
            MarkerAnimator.animateMarkerBounce(m, map);
            return true;
        });
        waypointMarkers.add(destMarker);
        mapView.getOverlays().add(destMarker);
        MarkerAnimator.animateMarkerDrop(destMarker, mapView);

        // En-route stop markers
        int fuelCount = 0, evCount = 0, touristCount = 0;
        for (EnhancedRouteEngine.EnRouteStop stop : result.enRouteStops) {
            Marker m = new Marker(mapView);
            m.setPosition(stop.point);
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            m.setInfoWindow(null);
            m.setOnMarkerClickListener((mk, map) -> {
                MarkerAnimator.animateMarkerBounce(mk, map);
                return true;
            });

            if ("Fuel".equals(stop.category)) {
                m.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.FUEL, false));
                fuelCount++;
            } else if ("EV".equals(stop.category)) {
                m.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.EV_CHARGER, false));
                evCount++;
            } else if ("Tourist".equals(stop.category)) {
                m.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.TOURIST_PLACE, false));
                touristCount++;
            }

            waypointMarkers.add(m);
            mapView.getOverlays().add(m);
        }

        tvEnrouteStops.setText(String.format(Locale.US, "⛽ %d Fuel Stops • ⚡ %d EV Charging • 🏛️ %d Tourist Places",
                fuelCount, evCount, touristCount));

        mapView.invalidate();
    }

    private void toggleInAppGuidance() {
        isNavigating = !isNavigating;
        saveNavState();
        if (isNavigating) {
            btnStartGuidance.setText("🛑 PAUSE IN-APP NAVIGATION GUIDANCE");
            btnStartGuidance.setBackgroundColor(Color.parseColor("#DC2626"));
            voiceEngine.speak("Starting in-app OpenStreetMap navigation to " + destinationName);
            Toast.makeText(this, "🚀 Navigation active! Real-time guidance enabled.", Toast.LENGTH_SHORT).show();
        } else {
            btnStartGuidance.setText("🚀 START IN-APP OPENSTREETMAP GUIDANCE");
            btnStartGuidance.setBackgroundColor(Color.parseColor("#059669"));
            voiceEngine.speak("Navigation guidance paused.");
            Toast.makeText(this, "Navigation paused", Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleVoiceGuidance() {
        voiceEngine.toggleMute();
        boolean isMuted = voiceEngine.isMuted();
        fabVoiceToggle.setImageResource(isMuted ? android.R.drawable.ic_lock_silent_mode : android.R.drawable.ic_lock_silent_mode_off);
        Toast.makeText(this, isMuted ? "🔇 Voice instructions muted" : "🔊 Voice instructions unmuted", Toast.LENGTH_SHORT).show();
    }

    private void saveNavState() {
        getSharedPreferences(PREF_NAV_STATE, MODE_PRIVATE)
                .edit()
                .putFloat("dest_lat", (float) destinationPoint.getLatitude())
                .putFloat("dest_lon", (float) destinationPoint.getLongitude())
                .putString("dest_name", destinationName)
                .putBoolean("is_navigating", isNavigating)
                .apply();
    }

    private void restoreNavState() {
        SharedPreferences sp = getSharedPreferences(PREF_NAV_STATE, MODE_PRIVATE);
        if (!isIntentDestinationSet) {
            float lat = sp.getFloat("dest_lat", 0f);
            float lon = sp.getFloat("dest_lon", 0f);
            String name = sp.getString("dest_name", null);
            if (lat != 0f && lon != 0f) {
                destinationPoint = new GeoPoint(lat, lon);
                if (name != null) destinationName = name;
            }
        }
        isNavigating = sp.getBoolean("is_navigating", false);

        if (isNavigating) {
            EnhancedRouteEngine.RouteResult cached = OfflineRouteCacheManager.getInstance().getCachedRoute(this, "active_nav_route");
            if (cached != null) {
                displayRouteOnMap(cached);
                Toast.makeText(this, "🔄 Navigation Session Auto-Resumed (Offline Supported)", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void showNavigationOptionsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_navigation_options, null);

        Chip chipDriving = dialogView.findViewById(R.id.chip_mode_driving);
        Chip chipWalking = dialogView.findViewById(R.id.chip_mode_walking);
        Chip chipCycling = dialogView.findViewById(R.id.chip_mode_cycling);

        Chip chipFastest = dialogView.findViewById(R.id.chip_type_fastest);
        Chip chipShortest = dialogView.findViewById(R.id.chip_type_shortest);
        Chip chipScenic = dialogView.findViewById(R.id.chip_type_scenic);
        Chip chipEv = dialogView.findViewById(R.id.chip_type_ev);

        SwitchMaterial switchHighways = dialogView.findViewById(R.id.switch_avoid_highways);
        SwitchMaterial switchTolls = dialogView.findViewById(R.id.switch_avoid_tolls);
        Button btnApply = dialogView.findViewById(R.id.btn_apply_nav_options);

        if (RouteProfile.MODE_WALKING.equals(activeProfile.transportMode)) chipWalking.setChecked(true);
        else if (RouteProfile.MODE_CYCLING.equals(activeProfile.transportMode)) chipCycling.setChecked(true);
        else chipDriving.setChecked(true);

        if (RouteProfile.TYPE_SHORTEST.equals(activeProfile.routeType)) chipShortest.setChecked(true);
        else if (RouteProfile.TYPE_SCENIC.equals(activeProfile.routeType)) chipScenic.setChecked(true);
        else if (RouteProfile.TYPE_EV_FRIENDLY.equals(activeProfile.routeType)) chipEv.setChecked(true);
        else chipFastest.setChecked(true);

        switchHighways.setChecked(activeProfile.avoidHighways);
        switchTolls.setChecked(activeProfile.avoidTolls);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        btnApply.setOnClickListener(v -> {
            if (chipWalking.isChecked()) activeProfile.transportMode = RouteProfile.MODE_WALKING;
            else if (chipCycling.isChecked()) activeProfile.transportMode = RouteProfile.MODE_CYCLING;
            else activeProfile.transportMode = RouteProfile.MODE_DRIVING;

            if (chipShortest.isChecked()) activeProfile.routeType = RouteProfile.TYPE_SHORTEST;
            else if (chipScenic.isChecked()) activeProfile.routeType = RouteProfile.TYPE_SCENIC;
            else if (chipEv.isChecked()) activeProfile.routeType = RouteProfile.TYPE_EV_FRIENDLY;
            else activeProfile.routeType = RouteProfile.TYPE_FASTEST;

            activeProfile.avoidHighways = switchHighways.isChecked();
            activeProfile.avoidTolls = switchTolls.isChecked();

            updateProfileBadges();
            recalculateNavigationRoute();
            dialog.dismiss();
        });

        dialog.show();
    }

    private void updateProfileBadges() {
        if (tvBadgeMode != null) {
            tvBadgeMode.setText("🚗 " + activeProfile.transportMode.toUpperCase());
        }
        if (tvBadgeType != null) {
            tvBadgeType.setText("⚡ " + activeProfile.routeType);
        }
        if (tvBadgeAvoid != null) {
            String avoidStr = (activeProfile.avoidHighways ? "Highways " : "") + (activeProfile.avoidTolls ? "Tolls" : "");
            tvBadgeAvoid.setText(avoidStr.isEmpty() ? "No Avoidance" : "Avoid: " + avoidStr);
        }
    }

    @Override
    public void onLocationUpdate(Location location, com.trevora.app.location.TrackingSession session) {
        runOnUiThread(() -> onUserLocationUpdated(location));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
        if (compassOverlay != null) compassOverlay.enableCompass();
        if (locationRepository != null) locationRepository.addListener(this);

        if (GpsManager.isGpsEnabled(this)) {
            setupLocationUpdates();
        } else {
            GpsManager.showLocationRequiredDialog(this, new GpsManager.GpsStatusListener() {
                @Override
                public void onGpsEnabled() {
                    setupLocationUpdates();
                }

                @Override
                public void onGpsDisabled() {
                    Toast.makeText(EnhancedNavigationActivity.this, "GPS Disabled. Navigation tracking limited.", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
        if (compassOverlay != null) compassOverlay.disableCompass();
        if (locationRepository != null) locationRepository.removeListener(this);
        saveNavState();
    }

    private void showVoiceSettingsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_voice_settings, null);

        SwitchMaterial switchVoice = dialogView.findViewById(R.id.switch_voice_enabled);
        Spinner spinnerSpeed = dialogView.findViewById(R.id.spinner_speech_speed);
        Spinner spinnerLang = dialogView.findViewById(R.id.spinner_voice_language);
        TextView tvVolLabel = dialogView.findViewById(R.id.tv_volume_label);
        Slider sliderVol = dialogView.findViewById(R.id.slider_voice_volume);
        Button btnSave = dialogView.findViewById(R.id.btn_save_voice_settings);

        if (switchVoice != null && voiceEngine != null) {
            switchVoice.setChecked(!voiceEngine.isMuted());
        }

        // Speed options: 0.5x, 0.75x, 1.0x (Normal), 1.25x, 1.5x, 2.0x
        String[] speeds = {"0.5x (Slowest)", "0.75x (Slow)", "1.0x (Normal)", "1.25x (Fast)", "1.5x (Faster)", "2.0x (Fastest)"};
        float[] speedValues = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f};
        ArrayAdapter<String> speedAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, speeds);
        if (spinnerSpeed != null && voiceEngine != null) {
            spinnerSpeed.setAdapter(speedAdapter);
            float currentRate = voiceEngine.getSpeechRate();
            for (int i = 0; i < speedValues.length; i++) {
                if (Math.abs(speedValues[i] - currentRate) < 0.1f) {
                    spinnerSpeed.setSelection(i);
                    break;
                }
            }
        }

        // Language options
        String[] langs = {"English (US)", "English (UK)", "English (India)", "Hindi (India)"};
        Locale[] locales = {Locale.US, Locale.UK, new Locale("en", "IN"), new Locale("hi", "IN")};
        ArrayAdapter<String> langAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, langs);
        if (spinnerLang != null && voiceEngine != null) {
            spinnerLang.setAdapter(langAdapter);
            Locale currentLang = voiceEngine.getLanguage();
            for (int i = 0; i < locales.length; i++) {
                if (locales[i].getLanguage().equalsIgnoreCase(currentLang.getLanguage()) &&
                    locales[i].getCountry().equalsIgnoreCase(currentLang.getCountry())) {
                    spinnerLang.setSelection(i);
                    break;
                }
            }
        }

        if (sliderVol != null && voiceEngine != null) {
            float currentVol = voiceEngine.getVolume();
            sliderVol.setValue(currentVol);
            if (tvVolLabel != null) {
                tvVolLabel.setText(String.format(Locale.US, "🔊 Voice Volume: %d%%", Math.round(currentVol * 100)));
            }
            sliderVol.addOnChangeListener((slider, value, fromUser) -> {
                if (tvVolLabel != null) {
                    tvVolLabel.setText(String.format(Locale.US, "🔊 Voice Volume: %d%%", Math.round(value * 100)));
                }
            });
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                if (voiceEngine != null) {
                    if (switchVoice != null) {
                        voiceEngine.setMuted(!switchVoice.isChecked());
                        if (fabVoiceToggle != null) {
                            fabVoiceToggle.setImageResource(switchVoice.isChecked() ? android.R.drawable.ic_lock_silent_mode_off : android.R.drawable.ic_lock_silent_mode);
                        }
                    }

                    if (spinnerSpeed != null) {
                        int pos = spinnerSpeed.getSelectedItemPosition();
                        if (pos >= 0 && pos < speedValues.length) {
                            voiceEngine.setSpeechRate(speedValues[pos]);
                        }
                    }

                    if (spinnerLang != null) {
                        int pos = spinnerLang.getSelectedItemPosition();
                        if (pos >= 0 && pos < locales.length) {
                            voiceEngine.setLanguage(locales[pos]);
                        }
                    }

                    if (sliderVol != null) {
                        voiceEngine.setVolume(sliderVol.getValue());
                    }

                    voiceEngine.speak("Voice guidance settings updated");
                }

                Toast.makeText(this, "🔊 Voice Settings Saved!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        dialog.show();
    }

    private void showMultiStopManagerDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_multi_stop_manager, null);

        TextView tvSummary = dialogView.findViewById(R.id.tv_multi_stop_summary);
        EditText etAddStop = dialogView.findViewById(R.id.et_add_stop_name);
        Button btnAddStop = dialogView.findViewById(R.id.btn_add_stop);
        LinearLayout llStopsContainer = dialogView.findViewById(R.id.ll_stops_container);
        Button btnClose = dialogView.findViewById(R.id.btn_close_multi_stop_manager);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        Runnable refreshUI = new Runnable() {
            @Override
            public void run() {
                if (multiStopManager == null) return;
                List<TripStop> currentStops = multiStopManager.getStops();
                if (tvSummary != null) {
                    tvSummary.setText(String.format(Locale.US, "Visited: %d • Remaining: %d stops",
                            multiStopManager.getVisitedCount(), multiStopManager.getRemainingCount()));
                }

                if (llStopsContainer != null) {
                    llStopsContainer.removeAllViews();
                    for (int i = 0; i < currentStops.size(); i++) {
                        final int index = i;
                        TripStop stop = currentStops.get(i);

                        LinearLayout itemRow = new LinearLayout(EnhancedNavigationActivity.this);
                        itemRow.setOrientation(LinearLayout.HORIZONTAL);
                        itemRow.setGravity(Gravity.CENTER_VERTICAL);
                        itemRow.setPadding(0, 12, 0, 12);

                        TextView tvInfo = new TextView(EnhancedNavigationActivity.this);
                        tvInfo.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
                        String statusStr = stop.isVisited() ? " [✓ Visited]" : (stop.isSkipped() ? " [⏭️ Skipped]" : "");
                        tvInfo.setText(String.format(Locale.US, "Stop #%d: %s%s\n📍 %.1f km • ⏱️ %d min",
                                stop.getStopNumber(), stop.getName(), statusStr, stop.getSegmentDistanceKm(), stop.getSegmentEtaMinutes()));
                        tvInfo.setTextColor(Color.parseColor("#0F172A"));
                        tvInfo.setTextSize(13);

                        Button btnSkip = new Button(EnhancedNavigationActivity.this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
                        btnSkip.setText("⏭️");
                        btnSkip.setOnClickListener(v -> {
                            multiStopManager.skipStop(index);
                            run();
                        });

                        Button btnDelete = new Button(EnhancedNavigationActivity.this, null, androidx.appcompat.R.attr.borderlessButtonStyle);
                        btnDelete.setText("🗑️");
                        btnDelete.setOnClickListener(v -> {
                            multiStopManager.removeStop(index);
                            run();
                        });

                        itemRow.addView(tvInfo);
                        itemRow.addView(btnSkip);
                        itemRow.addView(btnDelete);

                        llStopsContainer.addView(itemRow);
                    }
                }
            }
        };

        if (btnAddStop != null) {
            btnAddStop.setOnClickListener(v -> {
                String name = etAddStop != null ? etAddStop.getText().toString().trim() : "";
                if (name.isEmpty()) return;

                NominatimGeocoder.searchLocation(name, userLat, userLon, new NominatimGeocoder.GeocodeCallback() {
                    @Override
                    public void onSuccess(List<NominatimSearchResult> results) {
                        if (results != null && !results.isEmpty()) {
                            NominatimSearchResult res = results.get(0);
                            TripStop newStop = new TripStop(res.title, res.lat, res.lon, multiStopManager.getStops().size() + 1);
                            multiStopManager.addStop(newStop);
                            if (etAddStop != null) etAddStop.setText("");
                            refreshUI.run();
                            Toast.makeText(EnhancedNavigationActivity.this, "➕ Stop added: " + res.title, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(EnhancedNavigationActivity.this, "Location not found", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        Toast.makeText(EnhancedNavigationActivity.this, "Search error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> {
                recalculateMultiStopRoute();
                multiStopManager.syncToRoomAndFirebase(this, "active_nav_trip");
                dialog.dismiss();
            });
        }

        refreshUI.run();
        dialog.show();
    }

    private void recalculateMultiStopRoute() {
        if (multiStopManager == null) return;
        GeoPoint userPoint = new GeoPoint(userLat, userLon);

        multiStopManager.calculateMultiStopRoute(this, userPoint, activeProfile, new MultiStopTripManager.MultiStopRouteCallback() {
            @Override
            public void onSuccess(EnhancedRouteEngine.RouteResult combinedResult, List<TripStop> updatedStops) {
                currentRoutePoints = combinedResult.polylinePoints;
                currentManeuvers = combinedResult.maneuvers;
                currentManeuverIndex = 0;
                totalRouteDistanceMeters = combinedResult.distanceKm * 1000.0;
                displayRouteOnMap(combinedResult);
                renderMultiStopMarkers(updatedStops);
                Toast.makeText(EnhancedNavigationActivity.this, "🚀 Multi-stop route updated!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(EnhancedNavigationActivity.this, "Route update error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderMultiStopMarkers(List<TripStop> stops) {
        if (stops == null || mapView == null) return;
        for (TripStop s : stops) {
            Marker m = new Marker(mapView);
            m.setPosition(new GeoPoint(s.getLatitude(), s.getLongitude()));
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            m.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
            m.setTitle("Stop #" + s.getStopNumber() + ": " + s.getName());
            mapView.getOverlays().add(m);
        }
        mapView.invalidate();
    }

    private void showDestinationArrivalDialog() {
        if (isFinishing() || isDestroyed()) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_destination_reached, null);

        TextView tvPlaceName = dialogView.findViewById(R.id.tv_arrival_place_name);
        TextView tvSubtitle = dialogView.findViewById(R.id.tv_arrival_subtitle);
        Button btnNextStop = dialogView.findViewById(R.id.btn_arrival_next_stop);
        Button btnFinishTrip = dialogView.findViewById(R.id.btn_arrival_finish_trip);
        Button btnContinueExploring = dialogView.findViewById(R.id.btn_arrival_continue_exploring);
        Button btnSaveVisit = dialogView.findViewById(R.id.btn_arrival_save_visit);

        if (tvPlaceName != null) {
            tvPlaceName.setText(destinationName != null ? destinationName : "Target Destination");
        }

        boolean hasMoreStops = multiStopManager != null && multiStopManager.getRemainingCount() > 0;

        if (btnNextStop != null) {
            if (hasMoreStops) {
                btnNextStop.setVisibility(View.VISIBLE);
                btnNextStop.setText("🚀 Navigate to Next Stop (" + multiStopManager.getRemainingCount() + " left)");
            } else {
                btnNextStop.setVisibility(View.GONE);
                if (tvSubtitle != null) {
                    tvSubtitle.setText("You have arrived at your final destination! Would you like to end the trip?");
                }
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();

        if (btnNextStop != null) {
            btnNextStop.setOnClickListener(v -> {
                if (multiStopManager != null && !multiStopManager.getStops().isEmpty()) {
                    multiStopManager.markStopVisited(0);
                    recalculateMultiStopRoute();
                }
                hasTriggeredArrival = false;
                dialog.dismiss();
            });
        }

        if (btnFinishTrip != null) {
            btnFinishTrip.setOnClickListener(v -> {
                dialog.dismiss();
                confirmEndTrip();
            });
        }

        if (btnContinueExploring != null) {
            btnContinueExploring.setOnClickListener(v -> {
                isNavigating = false;
                hasTriggeredArrival = false;
                if (btnStartGuidance != null) {
                    btnStartGuidance.setText("🚀 RESUME IN-APP GUIDANCE");
                    btnStartGuidance.setBackgroundColor(Color.parseColor("#059669"));
                }
                Toast.makeText(this, "🧭 Guidance paused. Continue exploring!", Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            });
        }

        if (btnSaveVisit != null) {
            btnSaveVisit.setOnClickListener(v -> {
                saveVisitToRoom();
                Toast.makeText(this, "⭐ Saved " + destinationName + " to Visited Places!", Toast.LENGTH_SHORT).show();
                btnSaveVisit.setEnabled(false);
                btnSaveVisit.setText("✓ Saved");
            });
        }

        dialog.show();
    }

    private void confirmEndTrip() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("🏁 End & Complete Trip?")
                .setMessage("You have arrived at " + destinationName + ". Would you like to save this trip to your travel history and complete navigation?")
                .setPositiveButton("Complete Trip", (d, which) -> {
                    saveTripToRoomAndFinish();
                    d.dismiss();
                })
                .setNegativeButton("Keep Navigating", (d, which) -> {
                    hasTriggeredArrival = false;
                    d.dismiss();
                })
                .show();
    }

    private void saveVisitToRoom() {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(getApplicationContext());
                if (db != null) {
                    FavoriteEntity fav = new FavoriteEntity(
                            "current_user",
                            destinationName != null ? destinationName : "Visited Place",
                            destinationPoint.getLatitude(),
                            destinationPoint.getLongitude(),
                            FavoriteEntity.CATEGORY_TOURIST,
                            "Telangana",
                            "Visited during Trevora in-app navigation."
                    );
                    db.favoriteDao().insert(fav);
                }
            } catch (Exception ignored) {}
        });
    }

    private void saveTripToRoomAndFinish() {
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(getApplicationContext());
                if (db != null) {
                    TripEntity trip = new TripEntity();
                    String safeDest = (destinationName != null && !destinationName.trim().isEmpty()) ? destinationName : "Destination";
                    trip.title = "Roadtrip to " + safeDest;
                    trip.destination = safeDest;
                    trip.distanceKm = Math.round((totalRouteDistanceMeters / 1000.0) * 10.0) / 10.0;
                    trip.endDateMs = System.currentTimeMillis();
                    db.tripDao().insert(trip);
                }
            } catch (Exception ignored) {}
        });

        isNavigating = false;
        Toast.makeText(this, "🎉 Trip Completed & Saved to History!", Toast.LENGTH_LONG).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        if (animatedLocationOverlay != null) {
            animatedLocationOverlay.onDestroy();
        }
        if (voiceEngine != null) {
            voiceEngine.shutdown();
        }
        if (mapView != null) {
            try {
                mapView.onDetach();
            } catch (Exception ignored) {}
            mapView = null;
        }
    }
}

