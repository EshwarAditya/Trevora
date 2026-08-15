package com.trevora.app.ui.essentials;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.repository.FavoriteRepository;
import com.trevora.app.essentials.EssentialPlace;
import com.trevora.app.essentials.OverpassEssentialsFinder;
import com.trevora.app.ui.map.MarkerIconHelper;
import com.trevora.app.ui.map.TripPreparationActivity;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity presenting Fuel Stations and EV Charging Stations using OpenStreetMap
 * with custom vector marker icons. Features zero numeric labels, zero titles on markers,
 * and full Dark Mode support.
 */
public class NearbyEssentialsActivity extends AppCompatActivity implements NearbyEssentialsBottomSheet.OnCategorySelectedListener {

    public static final String EXTRA_CATEGORY = "CATEGORY";

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;

    private MapView mapView;
    private MaterialCardView cardDetailsOverlay;
    private EssentialPlace selectedPlace;

    private TextView tvName, tvCategory, tvDistance, tvAddress, tvHours;
    private Button btnNavigate, btnCall, btnFavorite, btnShare;

    private final List<Marker> placeMarkers = new ArrayList<>();
    private Marker userMarkerOverlay;

    private String currentCategoryKey = "fuel";
    private String currentCategoryDisplayName = "Fuel Stations";
    private int currentRadiusMeters = 5000;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_nearby_essentials);

        if (getIntent() != null && getIntent().hasExtra(EXTRA_CATEGORY)) {
            String cat = getIntent().getStringExtra(EXTRA_CATEGORY);
            if (cat != null && cat.equalsIgnoreCase("EV Chargers")) {
                currentCategoryKey = "ev_charger";
                currentCategoryDisplayName = "EV Charging Stations";
            }
        }

        bindViews();
        setupMap();
        resolveLocationAndLoad();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_essentials);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_nearby_essentials);
        cardDetailsOverlay = findViewById(R.id.card_essential_place_overlay);

        tvName = findViewById(R.id.tv_ess_card_name);
        tvCategory = findViewById(R.id.tv_ess_card_category);
        tvDistance = findViewById(R.id.tv_ess_card_distance);
        tvAddress = findViewById(R.id.tv_ess_card_address);
        tvHours = findViewById(R.id.tv_ess_card_hours);

        btnNavigate = findViewById(R.id.btn_ess_navigate);
        btnCall = findViewById(R.id.btn_ess_call);
        btnFavorite = findViewById(R.id.btn_ess_favorite);
        btnShare = findViewById(R.id.btn_ess_share);

        ImageButton btnClose = findViewById(R.id.btn_ess_card_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> cardDetailsOverlay.setVisibility(View.GONE));
        }

        View fabCategories = findViewById(R.id.fab_open_essentials_sheet);
        if (fabCategories != null) {
            fabCategories.setOnClickListener(v -> openCategoryBottomSheet());
        }

        FloatingActionButton fabRefresh = findViewById(R.id.fab_refresh_essentials);
        if (fabRefresh != null) {
            fabRefresh.setOnClickListener(v -> {
                Toast.makeText(this, "Refreshing " + currentCategoryDisplayName + "...", Toast.LENGTH_SHORT).show();
                resolveLocationAndLoad();
            });
        }
    }

    private void resolveLocationAndLoad() {
        if (!com.trevora.app.location.GpsManager.hasLocationPermission(this)) {
            com.trevora.app.location.GpsManager.requestLocationPermissions(this, 1001);
            Toast.makeText(this, "Location permission required to find nearby places", Toast.LENGTH_LONG).show();
            return;
        }

        if (!com.trevora.app.location.GpsManager.isGpsEnabled(this)) {
            com.trevora.app.location.GpsManager.checkGpsOrPrompt(this, null);
            Toast.makeText(this, "Location unavailable — GPS disabled", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this)
                    .getLastLocation()
                    .addOnSuccessListener(loc -> {
                        if (loc != null) {
                            userLat = loc.getLatitude();
                            userLon = loc.getLongitude();
                            updateUserMarkerOnMap();
                            loadCategoryPlaces(currentCategoryKey, currentCategoryDisplayName, currentRadiusMeters);
                        } else {
                            showLocationUnavailableError();
                        }
                    })
                    .addOnFailureListener(e -> showLocationUnavailableError());
        } catch (SecurityException e) {
            showLocationUnavailableError();
        }
    }

    private void showLocationUnavailableError() {
        Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show();
    }

    private void updateUserMarkerOnMap() {
        if (Double.isNaN(userLat) || Double.isNaN(userLon)) return;
        GeoPoint centerPoint = new GeoPoint(userLat, userLon);
        mapView.getController().setZoom(15.0);
        mapView.getController().setCenter(centerPoint);

        if (userMarkerOverlay != null) {
            mapView.getOverlays().remove(userMarkerOverlay);
        }
        userMarkerOverlay = new Marker(mapView);
        userMarkerOverlay.setPosition(centerPoint);
        userMarkerOverlay.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        userMarkerOverlay.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_LOCATION, false));
        userMarkerOverlay.setInfoWindow(null);
        mapView.getOverlays().add(userMarkerOverlay);
        mapView.invalidate();
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.0);
    }

    private void openCategoryBottomSheet() {
        NearbyEssentialsBottomSheet sheet = NearbyEssentialsBottomSheet.newInstance();
        sheet.setListener(this);
        sheet.show(getSupportFragmentManager(), "essentials_bottom_sheet");
    }

    @Override
    public void onCategorySelected(String categoryKey, String displayName, int radiusMeters) {
        this.currentCategoryKey = categoryKey;
        this.currentCategoryDisplayName = displayName;
        this.currentRadiusMeters = radiusMeters;
        loadCategoryPlaces(categoryKey, displayName, radiusMeters);
    }

    private void loadCategoryPlaces(String categoryKey, String displayName, int radiusMeters) {
        if (radiusMeters <= 0) radiusMeters = 5000;
        final int finalRadius = radiusMeters;
        Toast.makeText(this, "Searching nearby " + displayName + " (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        OverpassEssentialsFinder.fetchNearbyEssentials(categoryKey, displayName, userLat, userLon, radiusMeters, new OverpassEssentialsFinder.EssentialsCallback() {
            @Override
            public void onSuccess(List<EssentialPlace> places) {
                renderPlaceMarkers(places);
                if (places == null || places.size() < 3) {
                    showExpandSearchFallback(categoryKey, displayName, finalRadius);
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyEssentialsActivity.this, "Error loading " + displayName, Toast.LENGTH_SHORT).show();
                showExpandSearchFallback(categoryKey, displayName, finalRadius);
            }
        });
    }

    private void showExpandSearchFallback(String categoryKey, String displayName, int currentRadius) {
        if (currentRadius >= 10000 || isFinishing()) return;
        com.google.android.material.snackbar.Snackbar snackbar = com.google.android.material.snackbar.Snackbar.make(
                mapView,
                "No or few results for " + displayName + " within " + (currentRadius / 1000) + " km — try expanding search area?",
                com.google.android.material.snackbar.Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction("Expand to 10 km", v -> {
            snackbar.dismiss();
            loadCategoryPlaces(categoryKey, displayName, 10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#1E293B"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#38BDF8"));
        snackbar.show();
    }

    private void renderPlaceMarkers(List<EssentialPlace> places) {
        for (Marker m : placeMarkers) {
            mapView.getOverlays().remove(m);
        }
        placeMarkers.clear();

        if (places == null || places.isEmpty()) {
            Toast.makeText(this, "No " + currentCategoryDisplayName + " found within radius", Toast.LENGTH_SHORT).show();
            return;
        }

        MarkerIconHelper.MarkerType mType = currentCategoryKey.contains("ev")
                ? MarkerIconHelper.MarkerType.EV_CHARGER
                : MarkerIconHelper.MarkerType.FUEL;

        for (EssentialPlace place : places) {
            GeoPoint point = new GeoPoint(place.latitude, place.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, mType, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showPlaceDetails(place);
                return true;
            });

            placeMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
        Toast.makeText(this, "Found " + places.size() + " nearby " + currentCategoryDisplayName, Toast.LENGTH_SHORT).show();
    }

    private void showPlaceDetails(EssentialPlace place) {
        this.selectedPlace = place;
        cardDetailsOverlay.setVisibility(View.VISIBLE);

        tvName.setText(place.name);
        tvCategory.setText("🏷️ Category: " + currentCategoryDisplayName);
        tvDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", place.distanceKm > 0 ? place.distanceKm : 1.5));
        tvAddress.setText(place.address != null && !place.address.isEmpty() ? place.address : "Nearby Station");
        tvHours.setText("⏰ Hours: " + (place.openingHours != null ? place.openingHours : "24 Hours Service"));

        btnNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, place.latitude, place.longitude, place.name);
            startActivity(intent);
        });

        btnCall.setOnClickListener(v -> {
            if (place.phone != null && !place.phone.isEmpty()) {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + place.phone)));
            } else {
                Toast.makeText(this, "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        btnFavorite.setOnClickListener(v -> savePlaceToFavorites(place));

        btnShare.setOnClickListener(v -> {
            String text = "Essential Station: " + place.name + "\n" + place.address;
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(shareIntent, "Share Station"));
        });
    }

    private void savePlaceToFavorites(EssentialPlace place) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        String catType = currentCategoryKey.contains("ev") ? FavoriteEntity.CATEGORY_EV : FavoriteEntity.CATEGORY_FUEL;
        FavoriteEntity fav = new FavoriteEntity(userId, place.name, place.latitude, place.longitude,
                catType, place.address, currentCategoryDisplayName);

        FavoriteRepository.getInstance(this).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(NearbyEssentialsActivity.this, "⭐ Saved to Favorites", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyEssentialsActivity.this, "Error saving favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
