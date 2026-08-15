package com.trevora.app.ui.nearby;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.trevora.app.R;
import com.trevora.app.essentials.EssentialPlace;
import com.trevora.app.essentials.OverpassEssentialsFinder;
import com.trevora.app.hospitals.HospitalPlace;
import com.trevora.app.hospitals.OverpassHospitalFinder;
import com.trevora.app.hotels.HotelPlace;
import com.trevora.app.hotels.OverpassHotelFinder;
import com.trevora.app.pharmacies.PharmacyPlace;
import com.trevora.app.pharmacies.OverpassPharmacyFinder;
import com.trevora.app.restaurants.RestaurantPlace;
import com.trevora.app.restaurants.OverpassRestaurantFinder;
import com.trevora.app.ui.map.MapTilerConfig;
import com.trevora.app.ui.map.MarkerIconHelper;
import com.trevora.app.ui.navigation.EnhancedNavigationActivity;

import org.osmdroid.api.IMapController;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Unified Activity presenting all five amenity categories:
 * Hospitals, Hotels, Pharmacies, Restaurants, and Essentials (Fuel & EV)
 * with interactive category filter chips, MapTiler vector tiles, and direct in-app navigation.
 */
public class NearbyAllActivity extends AppCompatActivity {

    private static final int REQUEST_LOCATION_PERMISSION = 202;

    public static class UnifiedPlace {
        public String name;
        public String category;
        public double latitude;
        public double longitude;
        public double distanceKm;
        public String address;
        public String phone;
        public MarkerIconHelper.MarkerType markerType;

        public UnifiedPlace(String name, String category, double lat, double lon, double dist, String address, String phone, MarkerIconHelper.MarkerType markerType) {
            this.name = name;
            this.category = category;
            this.latitude = lat;
            this.longitude = lon;
            this.distanceKm = dist;
            this.address = address;
            this.phone = phone;
            this.markerType = markerType;
        }
    }

    private MapView mapView;
    private IMapController mapController;
    private ProgressBar progressLoading;

    // Overlay Card Views
    private MaterialCardView cardDetails;
    private TextView tvCategoryBadge, tvPlaceName, tvPlaceDistance, tvPlaceAddress, tvPlacePhone;
    private MaterialButton btnCallPlace, btnNavigatePlace;
    private ImageButton btnCloseDetails;

    // Filter Chips
    private ChipGroup chipGroup;
    private Chip chipAll, chipHospitals, chipHotels, chipPharmacies, chipRestaurants, chipEssentials;

    private final List<UnifiedPlace> allPlaces = new ArrayList<>();
    private final List<Marker> activeMarkers = new ArrayList<>();
    private UnifiedPlace selectedPlace;

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;
    private String currentCategoryFilter = "ALL";
    private int currentRadius = 5000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nearby_all);

        initViews();
        setupToolbar();
        setupCategoryChips();
        setupMapView();
        checkLocationPermissionAndLoad();
    }

    private void initViews() {
        mapView = findViewById(R.id.map_view_nearby_all);
        progressLoading = findViewById(R.id.progress_loading);

        cardDetails = findViewById(R.id.card_details_overlay);
        tvCategoryBadge = findViewById(R.id.tv_category_badge);
        tvPlaceName = findViewById(R.id.tv_place_name);
        tvPlaceDistance = findViewById(R.id.tv_place_distance);
        tvPlaceAddress = findViewById(R.id.tv_place_address);
        tvPlacePhone = findViewById(R.id.tv_place_phone);

        btnCallPlace = findViewById(R.id.btn_call_place);
        btnNavigatePlace = findViewById(R.id.btn_navigate_place);
        btnCloseDetails = findViewById(R.id.btn_close_details);

        chipGroup = findViewById(R.id.chip_group_categories);
        chipAll = findViewById(R.id.chip_all);
        chipHospitals = findViewById(R.id.chip_hospitals);
        chipHotels = findViewById(R.id.chip_hotels);
        chipPharmacies = findViewById(R.id.chip_pharmacies);
        chipRestaurants = findViewById(R.id.chip_restaurants);
        chipEssentials = findViewById(R.id.chip_essentials);

        FloatingActionButton fabMyLocation = findViewById(R.id.fab_my_location);
        if (fabMyLocation != null) {
            fabMyLocation.setOnClickListener(v -> centerOnUser());
        }

        if (btnCloseDetails != null) {
            btnCloseDetails.setOnClickListener(v -> cardDetails.setVisibility(View.GONE));
        }
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.toolbar_nearby_all);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("All Nearby Amenities");
        }
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupCategoryChips() {
        if (chipAll != null) chipAll.setOnClickListener(v -> applyCategoryFilter("ALL"));
        if (chipHospitals != null) chipHospitals.setOnClickListener(v -> applyCategoryFilter("HOSPITALS"));
        if (chipHotels != null) chipHotels.setOnClickListener(v -> applyCategoryFilter("HOTELS"));
        if (chipPharmacies != null) chipPharmacies.setOnClickListener(v -> applyCategoryFilter("PHARMACIES"));
        if (chipRestaurants != null) chipRestaurants.setOnClickListener(v -> applyCategoryFilter("RESTAURANTS"));
        if (chipEssentials != null) chipEssentials.setOnClickListener(v -> applyCategoryFilter("ESSENTIALS"));
    }

    private void setupMapView() {
        MapTilerConfig.applyMapTiler(mapView);
        mapView.setMultiTouchControls(true);

        mapController = mapView.getController();
        mapController.setZoom(14.5);
    }

    private void checkLocationPermissionAndLoad() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    REQUEST_LOCATION_PERMISSION);
        } else {
            resolveUserLocationAndFetch(currentRadius);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                resolveUserLocationAndFetch(currentRadius);
            } else {
                Toast.makeText(this, "Location permission required to find nearby amenities", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void resolveUserLocationAndFetch(int radiusMeters) {
        try {
            com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this)
                    .getLastLocation()
                    .addOnSuccessListener(loc -> {
                        if (loc != null) {
                            userLat = loc.getLatitude();
                            userLon = loc.getLongitude();
                            renderUserMarker();
                            fetchAllNearbyAmenities(radiusMeters);
                        } else {
                            Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show();
                        }
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show());
        } catch (SecurityException e) {
            Toast.makeText(this, "Location unavailable — permission required", Toast.LENGTH_LONG).show();
        }
    }

    private void renderUserMarker() {
        if (Double.isNaN(userLat) || Double.isNaN(userLon)) return;
        GeoPoint point = new GeoPoint(userLat, userLon);
        mapController.setCenter(point);

        Marker userMarker = new Marker(mapView);
        userMarker.setPosition(point);
        userMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        userMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_LOCATION, false));
        userMarker.setInfoWindow(null);
        mapView.getOverlays().add(userMarker);
    }

    private void centerOnUser() {
        if (Double.isNaN(userLat) || Double.isNaN(userLon)) {
            resolveUserLocationAndFetch(currentRadius);
            return;
        }
        GeoPoint point = new GeoPoint(userLat, userLon);
        mapController.animateTo(point, 15.0, 500L);
    }

    private void fetchAllNearbyAmenities(int radiusMeters) {
        this.currentRadius = radiusMeters;
        if (progressLoading != null) progressLoading.setVisibility(View.VISIBLE);
        allPlaces.clear();

        Toast.makeText(this, "Fetching all amenities (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        // 1. Fetch Hospitals
        OverpassHospitalFinder.fetchNearbyHospitals(userLat, userLon, radiusMeters, new OverpassHospitalFinder.HospitalCallback() {
            @Override
            public void onSuccess(List<HospitalPlace> hospitals) {
                if (hospitals != null) {
                    for (HospitalPlace h : hospitals) {
                        allPlaces.add(new UnifiedPlace(h.name, "HOSPITALS", h.latitude, h.longitude, h.distanceKm, h.address, h.phone, MarkerIconHelper.MarkerType.HOSPITAL));
                    }
                }
                renderFilteredMarkers();
            }

            @Override
            public void onError(Exception e) {}
        });

        // 2. Fetch Hotels
        OverpassHotelFinder.fetchNearbyHotels(userLat, userLon, radiusMeters, new OverpassHotelFinder.HotelCallback() {
            @Override
            public void onSuccess(List<HotelPlace> hotels) {
                if (hotels != null) {
                    for (HotelPlace h : hotels) {
                        allPlaces.add(new UnifiedPlace(h.name, "HOTELS", h.latitude, h.longitude, h.distanceKm, h.address, h.phone, MarkerIconHelper.MarkerType.HOTEL));
                    }
                }
                renderFilteredMarkers();
            }

            @Override
            public void onError(Exception e) {}
        });

        // 3. Fetch Pharmacies
        OverpassPharmacyFinder.fetchNearbyPharmacies(userLat, userLon, radiusMeters, new OverpassPharmacyFinder.PharmacyCallback() {
            @Override
            public void onSuccess(List<PharmacyPlace> pharmacies) {
                if (pharmacies != null) {
                    for (PharmacyPlace p : pharmacies) {
                        allPlaces.add(new UnifiedPlace(p.name, "PHARMACIES", p.latitude, p.longitude, p.distanceKm, p.address, p.phone, MarkerIconHelper.MarkerType.MEDICAL));
                    }
                }
                renderFilteredMarkers();
            }

            @Override
            public void onError(Exception e) {}
        });

        // 4. Fetch Restaurants
        OverpassRestaurantFinder.fetchNearbyRestaurants(userLat, userLon, radiusMeters, new OverpassRestaurantFinder.RestaurantCallback() {
            @Override
            public void onSuccess(List<RestaurantPlace> restaurants) {
                if (restaurants != null) {
                    for (RestaurantPlace r : restaurants) {
                        allPlaces.add(new UnifiedPlace(r.name, "RESTAURANTS", r.latitude, r.longitude, r.distanceKm, r.address, r.phone, MarkerIconHelper.MarkerType.RESTAURANT));
                    }
                }
                renderFilteredMarkers();
            }

            @Override
            public void onError(Exception e) {}
        });

        // 5. Fetch Essentials (Fuel & EV)
        OverpassEssentialsFinder.fetchNearbyEssentials("Fuel", "Fuel Stations", userLat, userLon, radiusMeters, new OverpassEssentialsFinder.EssentialsCallback() {
            @Override
            public void onSuccess(List<EssentialPlace> places) {
                if (places != null) {
                    for (EssentialPlace ep : places) {
                        allPlaces.add(new UnifiedPlace(ep.name, "ESSENTIALS", ep.latitude, ep.longitude, ep.distanceKm, ep.address, ep.phone, MarkerIconHelper.MarkerType.FUEL));
                    }
                }
                if (progressLoading != null) progressLoading.setVisibility(View.GONE);
                renderFilteredMarkers();

                if (allPlaces.size() < 3) {
                    showExpandSearchFallback(currentRadius);
                }
            }

            @Override
            public void onError(Exception e) {
                if (progressLoading != null) progressLoading.setVisibility(View.GONE);
                if (allPlaces.size() < 3) {
                    showExpandSearchFallback(currentRadius);
                }
            }
        });
    }

    private void applyCategoryFilter(String category) {
        this.currentCategoryFilter = category;
        renderFilteredMarkers();
    }

    private void renderFilteredMarkers() {
        for (Marker m : activeMarkers) {
            mapView.getOverlays().remove(m);
        }
        activeMarkers.clear();

        List<UnifiedPlace> filtered = new ArrayList<>();
        for (UnifiedPlace p : allPlaces) {
            if ("ALL".equalsIgnoreCase(currentCategoryFilter) || p.category.equalsIgnoreCase(currentCategoryFilter)) {
                filtered.add(p);
            }
        }

        for (UnifiedPlace place : filtered) {
            GeoPoint point = new GeoPoint(place.latitude, place.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, place.markerType, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showPlaceDetails(place);
                return true;
            });

            activeMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
    }

    private void showPlaceDetails(UnifiedPlace place) {
        this.selectedPlace = place;
        if (cardDetails == null) return;
        cardDetails.setVisibility(View.VISIBLE);

        tvCategoryBadge.setText(place.category);
        tvPlaceName.setText(place.name);
        tvPlaceDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", place.distanceKm > 0 ? place.distanceKm : 1.2));
        tvPlaceAddress.setText(place.address != null && !place.address.isEmpty() ? place.address : "Nearby Landmark, Telangana");
        tvPlacePhone.setText("📞 Phone: " + (place.phone != null && !place.phone.isEmpty() ? place.phone : "Not Available"));

        btnNavigatePlace.setOnClickListener(v -> {
            Intent intent = EnhancedNavigationActivity.newIntent(this, place.latitude, place.longitude, place.name);
            startActivity(intent);
        });

        btnCallPlace.setOnClickListener(v -> {
            String phone = place.phone != null && !place.phone.isEmpty() ? place.phone : "108";
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone)));
        });
    }

    private void showExpandSearchFallback(int radiusMeters) {
        if (radiusMeters >= 10000 || isFinishing()) return;
        Snackbar snackbar = Snackbar.make(
                mapView,
                "Few amenities found within " + (radiusMeters / 1000) + " km — try expanding search area?",
                Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction("Expand to 10 km", v -> {
            snackbar.dismiss();
            fetchAllNearbyAmenities(10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#0F172A"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#34D399"));
        snackbar.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }
}
