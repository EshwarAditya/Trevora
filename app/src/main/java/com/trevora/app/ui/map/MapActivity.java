package com.trevora.app.ui.map;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.repository.WeatherRepository;
import com.trevora.app.firebase.FirestoreManager;
import com.trevora.app.location.GpsManager;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.location.LocationTrackingService;
import com.trevora.app.location.TrackingSession;
import com.trevora.app.search.NominatimGeocoder;
import com.trevora.app.search.NominatimSearchResult;
import com.trevora.app.search.SearchHistoryManager;
import com.trevora.app.ui.calendar.TripDetailsActivity;
import com.trevora.app.ui.contacts.EmergencyContactsActivity;
import com.trevora.app.ui.essentials.NearbyEssentialsActivity;
import com.trevora.app.ui.expense.TripExpensesActivity;
import com.trevora.app.ui.favorite.FavoriteDestinationsActivity;
import com.trevora.app.ui.hospitals.NearbyHospitalsActivity;
import com.trevora.app.ui.hotels.NearbyHotelsActivity;
import com.trevora.app.ui.packing.TripPackingActivity;
import com.trevora.app.ui.pharmacies.NearbyPharmaciesActivity;
import com.trevora.app.ui.restaurants.NearbyRestaurantsActivity;
import com.trevora.app.ui.sos.SosDashboardActivity;
import com.trevora.app.ui.summary.TripSummaryActivity;
import com.trevora.app.ui.tourist.TouristPlacesActivity;
import com.trevora.app.trip.TripRepository;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.ScaleBarOverlay;
import org.osmdroid.views.overlay.compass.CompassOverlay;
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider;
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Main Map Activity featuring full-screen OpenStreetMap, real-time GPS tracking,
 * target location navigation support, and a Modern Material 3 Expandable Bottom Sheet
 * housing all 16 Travel Assistant features.
 */
public class MapActivity extends AppCompatActivity implements LocationRepository.TrackingListener {

    private static final int REQUEST_LOCATION_PERMS = 101;

    // Map & Overlays
    private MapView map;
    private AnimatedLocationOverlay animatedLocationOverlay;
    private CompassOverlay mCompassOverlay;
    private ScaleBarOverlay mScaleBarOverlay;
    private RotationGestureOverlay mRotationGestureOverlay;
    private Polyline trackPolyline;
    private Polyline routePreviewPolyline;
    private Marker searchResultMarker;

    private IMapController mapController;
    private GeoPoint lastUserGeoPoint;
    private Location lastKnownLocation;

    // Expandable Bottom Sheet
    private BottomSheetBehavior<NestedScrollView> bottomSheetBehavior;
    private TextView tvExpandHint;

    // Search UI & Autocomplete
    private AutoCompleteTextView etSearch;
    private ImageButton btnVoiceSearch, btnClearSearch;
    private ArrayAdapter<NominatimSearchResult> searchAdapter;
    private NominatimSearchResult selectedSearchResult;

    // Place Info Card
    private MaterialCardView cardPlaceInfo;
    private TextView tvPlaceName, tvPlaceAddress, tvPlaceDistanceEta;
    private Button btnPlaceNavigate, btnPlaceFavorite, btnPlaceShare;
    private ImageButton btnClosePlaceCard;

    // Tracking UI Widgets
    private Button btnStart, btnStop;
    private TextView textDistance, textSpeed, textDuration, textGpsStatus;

    // Weather Views
    private TextView tvWeatherIcon, tvWeatherTemp, tvWeatherCondition;
    private Button btnRefreshWeather;

    // Travel Assistant Widgets
    private TextView tvContactsCount, tvPackingStatus, tvTotalExpense, tvTimelinePreview;
    private ProgressBar progressPacking;

    // Repositories & Services
    private LocationRepository repository;
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback previewLocationCallback;
    private WeatherRepository weatherRepository;

    private BroadcastReceiver gpsStateReceiver;
    private BroadcastReceiver stationaryPromptReceiver;
    private boolean isInitialCenterDone = false;
    private boolean isDarkModeMap = false;

    // Voice Search Launcher
    private final ActivityResultLauncher<Intent> voiceSearchLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                    if (matches != null && !matches.isEmpty()) {
                        String spokenText = matches.get(0);
                        etSearch.setText(spokenText);
                        performSearch(spokenText);
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_map);

        repository = LocationRepository.getInstance();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        weatherRepository = WeatherRepository.getInstance(this);

        bindViews();
        setupMap();
        setupBottomSheet();
        setupSearchAndCategories();
        setupTravelAssistantFeatures();
        setupTrackingButtons();
        setupGpsStateReceiver();

        loadWeatherAndAssistantStats();
        handleIncomingTargetIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingTargetIntent(intent);
    }

    private void handleIncomingTargetIntent(Intent intent) {
        if (intent == null) return;

        double lat = intent.getDoubleExtra("TARGET_LAT", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("extra_dest_lat", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("dest_lat", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("latitude", 0.0);
        if (lat == 0.0) lat = intent.getDoubleExtra("lat", 0.0);

        double lon = intent.getDoubleExtra("TARGET_LON", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("extra_dest_lon", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("dest_lon", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("longitude", 0.0);
        if (lon == 0.0) lon = intent.getDoubleExtra("lon", 0.0);

        String name = intent.getStringExtra("TARGET_NAME");
        if (name == null) name = intent.getStringExtra("extra_dest_name");
        if (name == null) name = intent.getStringExtra("dest_name");
        if (name == null) name = intent.getStringExtra("name");

        String address = intent.getStringExtra("TARGET_ADDRESS");
        if (address == null) address = intent.getStringExtra("address");

        if (lat != 0.0 && lon != 0.0) {
            NominatimSearchResult result = new NominatimSearchResult();
            result.title = name != null ? name : "Tourist Destination";
            result.address = address != null ? address : "Telangana";
            result.displayName = result.title + ", " + result.address;
            result.lat = lat;
            result.lon = lon;

            onSearchResultSelected(result);
        }
    }

    private void bindViews() {
        btnStart = findViewById(R.id.btn_start_tracking);
        btnStop = findViewById(R.id.btn_stop_tracking);
        textDistance = findViewById(R.id.text_distance);
        textSpeed = findViewById(R.id.text_speed);
        textDuration = findViewById(R.id.text_duration);
        textGpsStatus = findViewById(R.id.text_gps_status);

        NestedScrollView bottomSheetView = findViewById(R.id.travel_assistant_bottom_sheet);
        if (bottomSheetView != null) {
            bottomSheetBehavior = BottomSheetBehavior.from(bottomSheetView);
        }
        tvExpandHint = findViewById(R.id.tv_expand_hint);

        etSearch = findViewById(R.id.et_search_map);
        btnVoiceSearch = findViewById(R.id.btn_voice_search);
        btnClearSearch = findViewById(R.id.btn_clear_search);

        cardPlaceInfo = findViewById(R.id.card_place_info);
        tvPlaceName = findViewById(R.id.tv_place_name);
        tvPlaceAddress = findViewById(R.id.tv_place_address);
        tvPlaceDistanceEta = findViewById(R.id.tv_place_distance_eta);
        btnPlaceNavigate = findViewById(R.id.btn_place_navigate);
        btnPlaceFavorite = findViewById(R.id.btn_place_favorite);
        btnPlaceShare = findViewById(R.id.btn_place_share);
        btnClosePlaceCard = findViewById(R.id.btn_close_place_card);

        tvWeatherIcon = findViewById(R.id.tv_weather_icon);
        tvWeatherTemp = findViewById(R.id.tv_weather_temp);
        tvWeatherCondition = findViewById(R.id.tv_weather_condition);
        btnRefreshWeather = findViewById(R.id.btn_refresh_weather);

        tvContactsCount = findViewById(R.id.tv_contacts_count);
        tvPackingStatus = findViewById(R.id.tv_packing_status);
        tvTotalExpense = findViewById(R.id.tv_total_expense);
        tvTimelinePreview = findViewById(R.id.tv_timeline_preview);
        progressPacking = findViewById(R.id.progress_packing);

        FloatingActionButton fabMyLocation = findViewById(R.id.fab_my_location);
        if (fabMyLocation != null) {
            fabMyLocation.setOnClickListener(v -> centerMapOnUserLocation());
        }

        FloatingActionButton fabMapMode = findViewById(R.id.fab_map_mode);
        if (fabMapMode != null) {
            fabMapMode.setOnClickListener(v -> toggleMapMode());
        }

        FloatingActionButton fabCompass = findViewById(R.id.fab_compass);
        if (fabCompass != null) {
            fabCompass.setOnClickListener(v -> {
                if (map != null) map.setMapOrientation(0.0f, true);
                Toast.makeText(this, "🧭 Map orientation reset to North", Toast.LENGTH_SHORT).show();
            });
        }

        FloatingActionButton fabMapLayers = findViewById(R.id.fab_map_layers);
        if (fabMapLayers != null) {
            fabMapLayers.setOnClickListener(v -> showMapStyleSelectorDialog());
        }

        if (btnClosePlaceCard != null) {
            btnClosePlaceCard.setOnClickListener(v -> clearSearchResult());
        }
    }

    private void setupMap() {
        map = findViewById(R.id.map_view);
        MapTilerConfig.applyMapTiler(map);
        map.setMultiTouchControls(true);

        mapController = map.getController();
        mapController.setZoom(15.0);

        mRotationGestureOverlay = new RotationGestureOverlay(map);
        mRotationGestureOverlay.setEnabled(true);
        map.getOverlays().add(mRotationGestureOverlay);

        mScaleBarOverlay = new ScaleBarOverlay(map);
        mScaleBarOverlay.setCentred(true);
        map.getOverlays().add(mScaleBarOverlay);

        mCompassOverlay = new CompassOverlay(this, new InternalCompassOrientationProvider(this), map);
        mCompassOverlay.enableCompass();
        map.getOverlays().add(mCompassOverlay);

        trackPolyline = new Polyline(map);
        trackPolyline.setColor(0xFF4F46E5);
        trackPolyline.setWidth(10f);
        map.getOverlays().add(trackPolyline);

        routePreviewPolyline = new Polyline(map);
        routePreviewPolyline.setColor(0xFF2563EB);
        routePreviewPolyline.setWidth(8f);
        map.getOverlays().add(routePreviewPolyline);

        searchResultMarker = new Marker(map);
        searchResultMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        searchResultMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, isDarkModeMap));

        animatedLocationOverlay = new AnimatedLocationOverlay(this, map);
        map.getOverlays().add(animatedLocationOverlay);

        FloatingActionButton fabMyLocation = findViewById(R.id.fab_my_location);
        if (fabMyLocation != null) {
            fabMyLocation.setOnClickListener(v -> centerMapOnUserLocation());
        }

        FloatingActionButton fabMapLayers = findViewById(R.id.fab_map_layers);
        if (fabMapLayers != null) {
            fabMapLayers.setOnClickListener(v -> showMapStyleSelectorDialog());
        }
    }

    private void setupBottomSheet() {
        if (bottomSheetBehavior == null) return;

        bottomSheetBehavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() {
            @Override
            public void onStateChanged(@NonNull View bottomSheet, int newState) {
                if (newState == BottomSheetBehavior.STATE_EXPANDED) {
                    if (tvExpandHint != null) tvExpandHint.setText("Swipe down to collapse ▼");
                } else if (newState == BottomSheetBehavior.STATE_COLLAPSED) {
                    if (tvExpandHint != null) tvExpandHint.setText("Swipe up to explore 16 features ▲");
                }
            }

            @Override
            public void onSlide(@NonNull View bottomSheet, float slideOffset) {}
        });
    }

    private void setupSearchAndCategories() {
        searchAdapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        etSearch.setAdapter(searchAdapter);

        btnVoiceSearch.setOnClickListener(v -> launchVoiceSearch());

        btnClearSearch.setOnClickListener(v -> {
            etSearch.setText("");
            clearSearchResult();
        });

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                if (s.length() >= 2) {
                    double lat = lastUserGeoPoint != null ? lastUserGeoPoint.getLatitude() : 0.0;
                    double lon = lastUserGeoPoint != null ? lastUserGeoPoint.getLongitude() : 0.0;

                    NominatimGeocoder.searchLocation(s.toString(), lat, lon, new NominatimGeocoder.GeocodeCallback() {
                        @Override
                        public void onSuccess(List<NominatimSearchResult> results) {
                            searchAdapter.clear();
                            if (results != null && !results.isEmpty()) {
                                searchAdapter.addAll(results);
                                searchAdapter.notifyDataSetChanged();
                            }
                        }

                        @Override
                        public void onError(Exception e) {}
                    });
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        etSearch.setOnItemClickListener((parent, view, position, id) -> {
            NominatimSearchResult item = searchAdapter.getItem(position);
            if (item != null) {
                onSearchResultSelected(item);
                SearchHistoryManager.saveSearchQuery(this, item.title);
            }
        });

        setupCategoryChips();
    }

    private void setupCategoryChips() {
        Chip chipAllNearby = findViewById(R.id.chip_all_nearby);
        Chip chipHotels = findViewById(R.id.chip_hotels);
        Chip chipRestaurants = findViewById(R.id.chip_restaurants);
        Chip chipHospitals = findViewById(R.id.chip_hospitals);
        Chip chipPharmacies = findViewById(R.id.chip_pharmacies);
        Chip chipFuel = findViewById(R.id.chip_fuel);
        Chip chipEv = findViewById(R.id.chip_ev);
        Chip chipTourist = findViewById(R.id.chip_tourist);

        if (chipAllNearby != null) chipAllNearby.setOnClickListener(v -> startActivity(new Intent(this, com.trevora.app.ui.nearby.NearbyAllActivity.class)));
        if (chipHotels != null) chipHotels.setOnClickListener(v -> startActivity(new Intent(this, NearbyHotelsActivity.class)));
        if (chipRestaurants != null) chipRestaurants.setOnClickListener(v -> startActivity(new Intent(this, NearbyRestaurantsActivity.class)));
        if (chipHospitals != null) chipHospitals.setOnClickListener(v -> startActivity(new Intent(this, NearbyHospitalsActivity.class)));
        if (chipPharmacies != null) chipPharmacies.setOnClickListener(v -> startActivity(new Intent(this, NearbyPharmaciesActivity.class)));
        if (chipFuel != null) chipFuel.setOnClickListener(v -> openEssentialsCategory("Fuel"));
        if (chipEv != null) chipEv.setOnClickListener(v -> openEssentialsCategory("EV Chargers"));
        if (chipTourist != null) chipTourist.setOnClickListener(v -> startActivity(new Intent(this, TouristPlacesActivity.class)));
    }

    private void setupTravelAssistantFeatures() {
        View tileAllNearby = findViewById(R.id.btn_tile_all_nearby);
        if (tileAllNearby != null) tileAllNearby.setOnClickListener(v -> startActivity(new Intent(this, com.trevora.app.ui.nearby.NearbyAllActivity.class)));

        View tileHotels = findViewById(R.id.btn_tile_hotels);
        if (tileHotels != null) tileHotels.setOnClickListener(v -> startActivity(new Intent(this, NearbyHotelsActivity.class)));

        View tileRestaurants = findViewById(R.id.btn_tile_restaurants);
        if (tileRestaurants != null) tileRestaurants.setOnClickListener(v -> startActivity(new Intent(this, NearbyRestaurantsActivity.class)));

        View tileHospitals = findViewById(R.id.btn_tile_hospitals);
        if (tileHospitals != null) tileHospitals.setOnClickListener(v -> startActivity(new Intent(this, NearbyHospitalsActivity.class)));

        View tilePharmacies = findViewById(R.id.btn_tile_pharmacies);
        if (tilePharmacies != null) tilePharmacies.setOnClickListener(v -> startActivity(new Intent(this, NearbyPharmaciesActivity.class)));

        View tileFuel = findViewById(R.id.btn_tile_fuel);
        if (tileFuel != null) tileFuel.setOnClickListener(v -> openEssentialsCategory("Fuel"));

        View tileEv = findViewById(R.id.btn_tile_ev);
        if (tileEv != null) tileEv.setOnClickListener(v -> openEssentialsCategory("EV Chargers"));

        View tileTourist = findViewById(R.id.btn_tile_tourist);
        if (tileTourist != null) tileTourist.setOnClickListener(v -> startActivity(new Intent(this, TouristPlacesActivity.class)));

        View cardSos = findViewById(R.id.card_sos);
        if (cardSos != null) cardSos.setOnClickListener(v -> triggerSosAlert());

        View cardContacts = findViewById(R.id.card_emergency_contacts);
        if (cardContacts != null) cardContacts.setOnClickListener(v -> startActivity(new Intent(this, EmergencyContactsActivity.class)));

        View cardPacking = findViewById(R.id.card_packing_widget);
        if (cardPacking != null) cardPacking.setOnClickListener(v -> startActivity(new Intent(this, TripPackingActivity.class)));

        View cardExpense = findViewById(R.id.card_expense_widget);
        if (cardExpense != null) cardExpense.setOnClickListener(v -> startActivity(new Intent(this, TripExpensesActivity.class)));

        View cardTimeline = findViewById(R.id.card_timeline_widget);
        if (cardTimeline != null) cardTimeline.setOnClickListener(v -> startActivity(new Intent(this, TripDetailsActivity.class)));

        if (btnRefreshWeather != null) {
            btnRefreshWeather.setOnClickListener(v -> refreshWeather());
        }

        View cardSummary = findViewById(R.id.card_summary_widget);
        if (cardSummary != null) cardSummary.setOnClickListener(v -> startActivity(new Intent(this, TripSummaryActivity.class)));

        View tileFav = findViewById(R.id.btn_tile_favorites);
        if (tileFav != null) tileFav.setOnClickListener(v -> startActivity(new Intent(this, FavoriteDestinationsActivity.class)));
    }

    private void openEssentialsCategory(String category) {
        Intent intent = new Intent(this, NearbyEssentialsActivity.class);
        intent.putExtra("CATEGORY", category);
        startActivity(intent);
    }

    private void triggerSosAlert() {
        new AlertDialog.Builder(this)
                .setTitle("🚨 Trigger SOS Emergency Broadcast?")
                .setMessage("This will notify your emergency contacts with your live GPS location and initiate distress protocol.")
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setPositiveButton("SEND SOS NOW", (dialog, which) -> {
                    startActivity(new Intent(MapActivity.this, SosDashboardActivity.class));
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshWeather() {
        if (lastUserGeoPoint == null) {
            Toast.makeText(this, "Location unavailable — acquiring GPS fix...", Toast.LENGTH_SHORT).show();
            return;
        }
        double lat = lastUserGeoPoint.getLatitude();
        double lon = lastUserGeoPoint.getLongitude();

        weatherRepository.fetchWeatherForLocation(lat, lon, new WeatherRepository.WeatherCallback() {
            @Override
            public void onWeatherLoaded(WeatherRepository.WeatherData data) {
                if (tvWeatherIcon != null) tvWeatherIcon.setText(data.weatherIcon);
                if (tvWeatherTemp != null) tvWeatherTemp.setText(data.temp);
                if (tvWeatherCondition != null) {
                    tvWeatherCondition.setText(String.format("%s • Humidity %s", data.condition, data.humidity));
                }
                Toast.makeText(MapActivity.this, "Weather updated: " + data.temp, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String message) {}
        });
    }

    private void loadWeatherAndAssistantStats() {
        WeatherRepository.WeatherData cached = weatherRepository.getCachedWeatherData();
        if (tvWeatherIcon != null) tvWeatherIcon.setText(cached.weatherIcon);
        if (tvWeatherTemp != null) tvWeatherTemp.setText(cached.temp);
        if (tvWeatherCondition != null) {
            tvWeatherCondition.setText(String.format("%s • Humidity %s", cached.condition, cached.humidity));
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(getApplicationContext());
                com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                String uid = (user != null && !com.trevora.app.auth.GuestSessionManager.isGuestMode(getApplicationContext())) ? user.getUid() : "";

                int contactCount = !uid.isEmpty() ? db.emergencyContactDao().getAllByUser(uid).size() : 0;
                int totalPacking = !uid.isEmpty() ? db.packingDao().getAllItemsForUser(uid).size() : 0;
                int packedCount = !uid.isEmpty() ? db.packingDao().getPackedItemsForUser(uid).size() : 0;
                int progress = totalPacking > 0 ? (packedCount * 100 / totalPacking) : 0;
                Double totalExp = !uid.isEmpty() ? db.expenseDao().getTotalExpenseAmountForUser(uid) : 0.0;
                double expVal = totalExp != null ? totalExp : 0.0;

                runOnUiThread(() -> {
                    if (tvContactsCount != null) {
                        tvContactsCount.setText(contactCount > 0 ? contactCount + " Saved Contacts" : "Manage Saved Contacts");
                    }
                    if (tvPackingStatus != null) {
                        tvPackingStatus.setText(packedCount + "/" + totalPacking + " items packed");
                    }
                    if (progressPacking != null) {
                        progressPacking.setProgress(progress);
                    }
                    if (tvTotalExpense != null) {
                        tvTotalExpense.setText(String.format(Locale.US, "₹ %.2f Spent", expVal));
                    }
                });
            } catch (Exception ignored) {}
        });
    }

    private void launchVoiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say destination name or place...");
        try {
            voiceSearchLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Voice Search not available on this device", Toast.LENGTH_SHORT).show();
        }
    }

    private void performSearch(String query) {
        etSearch.setText(query);
        double lat = lastUserGeoPoint != null ? lastUserGeoPoint.getLatitude() : 0.0;
        double lon = lastUserGeoPoint != null ? lastUserGeoPoint.getLongitude() : 0.0;

        NominatimGeocoder.searchLocation(query, lat, lon, new NominatimGeocoder.GeocodeCallback() {
            @Override
            public void onSuccess(List<NominatimSearchResult> results) {
                if (results != null && !results.isEmpty()) {
                    onSearchResultSelected(results.get(0));
                    SearchHistoryManager.saveSearchQuery(MapActivity.this, query);
                } else {
                    Toast.makeText(MapActivity.this, "No locations found for: " + query, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(MapActivity.this, "Search failed. Check connection.", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void onSearchResultSelected(NominatimSearchResult result) {
        selectedSearchResult = result;
        GeoPoint targetPoint = new GeoPoint(result.lat, result.lon);

        if (!map.getOverlays().contains(searchResultMarker)) {
            map.getOverlays().add(searchResultMarker);
        }
        searchResultMarker.setPosition(targetPoint);
        searchResultMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, isDarkModeMap));
        searchResultMarker.setInfoWindow(null);
        searchResultMarker.setOnMarkerClickListener((m, map) -> {
            MarkerAnimator.animateMarkerBounce(m, map);
            return true;
        });
        MarkerAnimator.animateMarkerDrop(searchResultMarker, map);

        List<GeoPoint> routePoints = new ArrayList<>();
        if (lastUserGeoPoint != null) {
            routePoints.add(lastUserGeoPoint);
        }
        routePoints.add(targetPoint);
        routePreviewPolyline.setPoints(routePoints);

        double distKm = lastUserGeoPoint != null ? (lastUserGeoPoint.distanceToAsDouble(targetPoint) / 1000.0) : 10.0;
        int etaMins = (int) Math.max(1, Math.round((distKm / 45.0) * 60.0));

        cardPlaceInfo.setVisibility(View.VISIBLE);
        tvPlaceName.setText(result.title);
        tvPlaceAddress.setText(result.address);
        tvPlaceDistanceEta.setText(String.format(Locale.US, "📍 %.1f km away • Est. %d mins travel time", distKm, etaMins));

        btnPlaceNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, result.lat, result.lon, result.title);
            startActivity(intent);
        });

        btnPlaceFavorite.setOnClickListener(v -> savePlaceToFavorites(result));
        btnPlaceShare.setOnClickListener(v -> shareLocation(result));

        mapController.animateTo(targetPoint);
        mapController.setZoom(16.5);
        map.invalidate();
    }

    private void clearSearchResult() {
        selectedSearchResult = null;
        cardPlaceInfo.setVisibility(View.GONE);
        routePreviewPolyline.setPoints(new ArrayList<>());
        map.getOverlays().remove(searchResultMarker);
        map.invalidate();
    }

    private void savePlaceToFavorites(NominatimSearchResult result) {
        if (!com.trevora.app.auth.GuestAccessGuard.check(this)) return;

        com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";

        FavoriteEntity favorite = new FavoriteEntity(
                uid,
                result.title,
                result.lat,
                result.lon,
                FavoriteEntity.CATEGORY_CUSTOM,
                result.address,
                "Saved from Search Map"
        );
        favorite.photoUrl = "";
        com.trevora.app.data.repository.FavoriteRepository.getInstance(getApplicationContext()).addFavorite(favorite, null);
        Toast.makeText(this, "⭐ Saved " + result.title + " to Favorites!", Toast.LENGTH_SHORT).show();
    }

    private void shareLocation(NominatimSearchResult result) {
        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f",
                result.lat, result.lon, result.lat, result.lon);
        String shareText = String.format(Locale.US, "📍 Location: %s\n🏠 Address: %s\n🗺️ OpenStreetMap: %s",
                result.title, result.address, osmUrl);

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Location: " + result.title);
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(shareIntent, "Share Location"));
    }

    private void toggleMapMode() {
        isDarkModeMap = !isDarkModeMap;
        if (isDarkModeMap) {
            android.graphics.ColorMatrix darkMatrix = new android.graphics.ColorMatrix(new float[]{
                    -1.0f, 0, 0, 0, 255,
                    0, -1.0f, 0, 0, 255,
                    0, 0, -1.0f, 0, 255,
                    0, 0, 0, 1.0f, 0
            });
            map.getOverlayManager().getTilesOverlay().setColorFilter(new android.graphics.ColorMatrixColorFilter(darkMatrix));
            Toast.makeText(this, "Dark Night Mode Enabled", Toast.LENGTH_SHORT).show();
        } else {
            map.getOverlayManager().getTilesOverlay().setColorFilter(null);
            Toast.makeText(this, "Standard Street Map Enabled", Toast.LENGTH_SHORT).show();
        }
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.invalidate();
    }

    private void setupTrackingButtons() {
        btnStart.setOnClickListener(v -> startTrackingFlow());
        btnStop.setOnClickListener(v -> showStopTrackingConfirmationDialog());
    }

    private void startTrackingFlow() {
        if (!hasLocationPermissions()) {
            requestLocationPermissions();
            return;
        }
        executeStartTracking();
    }

    private void executeStartTracking() {
        Intent intent = new Intent(this, LocationTrackingService.class);
        intent.setAction(LocationTrackingService.ACTION_START);
        ContextCompat.startForegroundService(this, intent);
        setTrackingUiState(true);
        Toast.makeText(this, "🚀 Trip tracking started!", Toast.LENGTH_SHORT).show();
    }

    private void showStopTrackingConfirmationDialog() {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("Example: Weekend Ride to Warangal");
        input.setSingleLine();

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Save Trip")
                .setMessage("Enter a name for this trip.")
                .setView(input)
                .setNegativeButton("Cancel", (dialog, which) -> {
                    dialog.dismiss();
                    Toast.makeText(this, "Trip recording continuing...", Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Save Trip", (dialog, which) -> {
                    String tripName = input.getText().toString().trim();
                    if (tripName.isEmpty()) {
                        Toast.makeText(this, "Please enter a trip name", Toast.LENGTH_SHORT).show();
                        showStopTrackingConfirmationDialog();
                        return;
                    }
                    executeStopTracking(tripName);
                })
                .setCancelable(false)
                .show();
    }

    private boolean isSavingTrip = false;
    private android.app.ProgressDialog progressDialog;

    private BroadcastReceiver tripSaveReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (LocationTrackingService.ACTION_TRIP_SAVED_SUCCESS.equals(action)) {
                isSavingTrip = false;
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                String tripTitle = intent.getStringExtra("EXTRA_TRIP_TITLE");
                Toast.makeText(MapActivity.this, "🏁 Trip Saved Successfully!", Toast.LENGTH_LONG).show();
                android.util.Log.d("TripSavePipeline", "[6/6] Save pipeline COMPLETE via LocationTrackingService for title: " + tripTitle);

                Intent previewIntent = new Intent(MapActivity.this, RoutePreviewActivity.class);
                previewIntent.putExtra("EXTRA_TRIP_TITLE", tripTitle);
                startActivity(previewIntent);
            } else if (LocationTrackingService.ACTION_TRIP_SAVE_FAILED.equals(action)) {
                isSavingTrip = false;
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                String errorMsg = intent.getStringExtra("EXTRA_ERROR");
                String tripTitle = intent.getStringExtra("EXTRA_TRIP_TITLE");
                android.util.Log.e("TripSavePipeline", "[ERROR] Save pipeline FAILED: " + errorMsg);

                new com.google.android.material.dialog.MaterialAlertDialogBuilder(MapActivity.this)
                        .setTitle("Trip Save Failed")
                        .setMessage("Trip could not be saved to local database:\n" + (errorMsg != null ? errorMsg : "Unknown error") + "\n\nWould you like to retry?")
                        .setPositiveButton("Retry", (dialog, which) -> executeStopTracking(tripTitle != null ? tripTitle : "Weekend Ride to Telangana"))
                        .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                        .setCancelable(false)
                        .show();
            }
        }
    };

    private void setupTripSaveReceiver() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(LocationTrackingService.ACTION_TRIP_SAVED_SUCCESS);
        filter.addAction(LocationTrackingService.ACTION_TRIP_SAVE_FAILED);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(tripSaveReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(tripSaveReceiver, filter);
        }
    }

    private void executeStopTracking() {
        executeStopTracking("Weekend Ride to Telangana");
    }

    private void executeStopTracking(String tripName) {
        if (isSavingTrip) {
            android.util.Log.w("TripSavePipeline", "Trip save already in progress. Ignoring duplicate stop call.");
            return;
        }
        isSavingTrip = true;

        android.util.Log.d("TripSavePipeline", "[0/6] User initiated Save Trip with title: " + tripName);

        progressDialog = new android.app.ProgressDialog(this);
        progressDialog.setTitle("Saving Trip");
        progressDialog.setMessage("Saving trip data to local database...");
        progressDialog.setCancelable(false);
        progressDialog.show();

        Intent intent = new Intent(this, LocationTrackingService.class);
        intent.setAction(LocationTrackingService.ACTION_STOP);
        intent.putExtra("EXTRA_TRIP_TITLE", tripName);
        startService(intent);
        setTrackingUiState(false);
    }

    private void setTrackingUiState(boolean tracking) {
        btnStart.setVisibility(tracking ? View.GONE : View.VISIBLE);
        btnStop.setVisibility(tracking ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onLocationUpdate(Location location, TrackingSession session) {
        runOnUiThread(() -> {
            if (location == null) return;
            updateLiveUserLocation(location);

            textDistance.setText(String.format(Locale.US, "%.2f km", session.getDistanceKm()));
            textSpeed.setText(String.format(Locale.US, "%.1f km/h", session.getSpeedKmh()));
            textDuration.setText(session.getFormattedDuration());

            List<GeoPoint> points = new ArrayList<>();
            for (Location loc : session.getPoints()) {
                points.add(new GeoPoint(loc.getLatitude(), loc.getLongitude()));
            }
            trackPolyline.setPoints(points);
            map.invalidate();
        });
    }

    private void updateLiveUserLocation(Location location) {
        lastKnownLocation = location;
        lastUserGeoPoint = new GeoPoint(location.getLatitude(), location.getLongitude());

        animatedLocationOverlay.updateLocation(location);

        if (!isInitialCenterDone) {
            isInitialCenterDone = true;
            mapController.setZoom(16.5);
            mapController.setCenter(lastUserGeoPoint);
            refreshWeather();
        }
    }

    private void centerMapOnUserLocation() {
        if (lastUserGeoPoint != null) {
            mapController.animateTo(lastUserGeoPoint);
            mapController.setZoom(16.5);
        } else {
            Toast.makeText(this, "Acquiring GPS location...", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean hasLocationPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocationPermissions() {
        ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION_PERMS);
    }

    private void setupGpsStateReceiver() {
        gpsStateReceiver = GpsManager.createGpsStateReceiver(this, new GpsManager.GpsStateReceiverListener() {
            @Override
            public void onGpsRestored() {
                startLocationPreviewUpdates();
                textGpsStatus.setText("🟢 GPS Signal Active");
                textGpsStatus.setTextColor(Color.parseColor("#10B981"));
            }

            @Override
            public void onGpsLost() {
                textGpsStatus.setText("🔴 GPS Signal Lost");
                textGpsStatus.setTextColor(Color.parseColor("#EF4444"));
            }
        });
    }

    private void setupStationaryPromptReceiver() {
        stationaryPromptReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                showStationaryTripCompletionDialog();
            }
        };
        IntentFilter filter = new IntentFilter(LocationTrackingService.ACTION_STATIONARY_PROMPT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(stationaryPromptReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stationaryPromptReceiver, filter);
        }
    }

    private void showStationaryTripCompletionDialog() {
        if (isFinishing() || isDestroyed()) return;

        new AlertDialog.Builder(this)
                .setTitle("Trip Completion Detected")
                .setMessage("Your trip appears to be complete. Would you like to end it?")
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setPositiveButton("Finish Trip", (dialog, which) -> executeStopTracking())
                .setNegativeButton("Continue Recording", (dialog, which) -> {
                    Intent intent = new Intent(MapActivity.this, LocationTrackingService.class);
                    intent.setAction(LocationTrackingService.ACTION_CONTINUE_RECORDING);
                    startService(intent);
                })
                .setCancelable(false)
                .show();
    }

    private void startLocationPreviewUpdates() {
        if (!hasLocationPermissions()) return;
        try {
            previewLocationCallback = new LocationCallback() {
                @Override
                public void onLocationResult(LocationResult result) {
                    if (result != null && result.getLastLocation() != null) {
                        updateLiveUserLocation(result.getLastLocation());
                    }
                }
            };
            com.google.android.gms.location.LocationRequest req = new com.google.android.gms.location.LocationRequest.Builder(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, 4000L)
                    .setMinUpdateIntervalMillis(2000L)
                    .build();
            fusedLocationClient.requestLocationUpdates(req, previewLocationCallback, getMainLooper());
        } catch (SecurityException ignored) {}
    }

    private void stopLocationPreviewUpdates() {
        if (fusedLocationClient != null && previewLocationCallback != null) {
            fusedLocationClient.removeLocationUpdates(previewLocationCallback);
        }
    }

    private void showMapStyleSelectorDialog() {
        String[] styles = new String[]{"🗺️ Standard Mapnik", "🌙 Dark / Night Mode", "🏔️ Topographic Map"};

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Select Map Style")
                .setItems(styles, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            map.setTileSource(TileSourceFactory.MAPNIK);
                            isDarkModeMap = false;
                            map.getOverlayManager().getTilesOverlay().setColorFilter(null);
                            Toast.makeText(this, "Set Map Style: Standard Mapnik", Toast.LENGTH_SHORT).show();
                            break;
                        case 1:
                            map.setTileSource(TileSourceFactory.MAPNIK);
                            isDarkModeMap = true;
                            android.graphics.ColorMatrix darkMatrix = new android.graphics.ColorMatrix(new float[]{
                                    -1.0f, 0, 0, 0, 255,
                                    0, -1.0f, 0, 0, 255,
                                    0, 0, -1.0f, 0, 255,
                                    0, 0, 0, 1.0f, 0
                            });
                            map.getOverlayManager().getTilesOverlay().setColorFilter(new android.graphics.ColorMatrixColorFilter(darkMatrix));
                            Toast.makeText(this, "Set Map Style: Dark Night Mode", Toast.LENGTH_SHORT).show();
                            break;
                        case 2:
                            map.setTileSource(TileSourceFactory.OpenTopo);
                            isDarkModeMap = false;
                            map.getOverlayManager().getTilesOverlay().setColorFilter(null);
                            Toast.makeText(this, "Set Map Style: Topographic", Toast.LENGTH_SHORT).show();
                            break;
                    }
                    map.invalidate();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        map.onResume();
        if (gpsStateReceiver != null) {
            registerReceiver(gpsStateReceiver, GpsManager.getGpsIntentFilter());
        }
        setupStationaryPromptReceiver();
        setupTripSaveReceiver();
        mCompassOverlay.enableCompass();
        repository.addListener(this);

        boolean isTrackingActive = repository.isTracking() ||
                getSharedPreferences("trevora_trip_state", MODE_PRIVATE).getBoolean("is_trip_active", false);
        setTrackingUiState(isTrackingActive);

        loadWeatherAndAssistantStats();
        checkGpsEnabledOrPrompt();
    }

    private void checkGpsEnabledOrPrompt() {
        if (!hasLocationPermissions()) {
            requestLocationPermissions();
            return;
        }

        if (GpsManager.isGpsEnabled(this)) {
            startLocationPreviewUpdates();
            if (textGpsStatus != null) {
                textGpsStatus.setText("🟢 GPS Signal Active");
                textGpsStatus.setTextColor(Color.parseColor("#10B981"));
            }
        } else {
            GpsManager.showLocationRequiredDialog(this, new GpsManager.GpsStatusListener() {
                @Override
                public void onGpsEnabled() {
                    startLocationPreviewUpdates();
                    if (textGpsStatus != null) {
                        textGpsStatus.setText("🟢 GPS Signal Active");
                        textGpsStatus.setTextColor(Color.parseColor("#10B981"));
                    }
                }

                @Override
                public void onGpsDisabled() {
                    if (textGpsStatus != null) {
                        textGpsStatus.setText("🔴 GPS Service Disabled");
                        textGpsStatus.setTextColor(Color.parseColor("#EF4444"));
                    }
                }
            });
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        map.onPause();
        if (gpsStateReceiver != null) {
            try { unregisterReceiver(gpsStateReceiver); } catch (Exception ignored) {}
        }
        if (stationaryPromptReceiver != null) {
            try { unregisterReceiver(stationaryPromptReceiver); } catch (Exception ignored) {}
        }
        if (tripSaveReceiver != null) {
            try { unregisterReceiver(tripSaveReceiver); } catch (Exception ignored) {}
        }
        stopLocationPreviewUpdates();
        mCompassOverlay.disableCompass();
        repository.removeListener(this);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (animatedLocationOverlay != null) {
            animatedLocationOverlay.onDestroy();
        }
        if (map != null) {
            try {
                map.onDetach();
            } catch (Exception ignored) {}
            map = null;
        }
    }
}
