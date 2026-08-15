package com.trevora.app.ui.pharmacies;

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
import com.trevora.app.pharmacies.OverpassPharmacyFinder;
import com.trevora.app.pharmacies.PharmacyPlace;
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
 * Activity presenting Nearby Medical Shops / Pharmacies using OpenStreetMap with custom vector marker icons.
 * Features zero numeric labels, zero titles on markers, and full Dark Mode support.
 */
public class NearbyPharmaciesActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LON = "extra_lon";

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;

    private MapView mapView;
    private MaterialCardView cardDetailsOverlay;
    private PharmacyPlace selectedPharmacy;

    private TextView tvName, tvBadge, tvDistance, tvAddress, tvPhone, tvHours;
    private Button btnNavigate, btnCall, btnFavorite, btnShare;

    private final List<Marker> pharmacyMarkers = new ArrayList<>();
    private Marker userMarkerOverlay;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_nearby_pharmacies);

        if (getIntent() != null && getIntent().hasExtra(EXTRA_LAT) && getIntent().hasExtra(EXTRA_LON)) {
            double lat = getIntent().getDoubleExtra(EXTRA_LAT, Double.NaN);
            double lon = getIntent().getDoubleExtra(EXTRA_LON, Double.NaN);
            if (!Double.isNaN(lat) && !Double.isNaN(lon) && (lat != 0.0 || lon != 0.0)) {
                userLat = lat;
                userLon = lon;
            }
        }

        bindViews();
        setupMap();
        resolveLocationAndLoad();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_pharmacies);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_nearby_pharmacies);
        cardDetailsOverlay = findViewById(R.id.card_pharmacy_details_overlay);

        tvName = findViewById(R.id.tv_pharm_dialog_name);
        tvBadge = findViewById(R.id.tv_pharm_dialog_badge);
        tvDistance = findViewById(R.id.tv_pharm_dialog_distance);
        tvAddress = findViewById(R.id.tv_pharm_dialog_address);
        tvPhone = findViewById(R.id.tv_pharm_dialog_phone);
        tvHours = findViewById(R.id.tv_pharm_dialog_hours);

        btnNavigate = findViewById(R.id.btn_pharm_navigate);
        btnCall = findViewById(R.id.btn_pharm_call);
        btnFavorite = findViewById(R.id.btn_pharm_favorite);
        btnShare = findViewById(R.id.btn_pharm_share);

        ImageButton btnClose = findViewById(R.id.btn_pharm_dialog_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> cardDetailsOverlay.setVisibility(View.GONE));
        }

        FloatingActionButton fabRefresh = findViewById(R.id.fab_refresh_pharmacies);
        if (fabRefresh != null) {
            fabRefresh.setOnClickListener(v -> resolveLocationAndLoad());
        }
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.0);
    }

    private void resolveLocationAndLoad() {
        if (!Double.isNaN(userLat) && !Double.isNaN(userLon)) {
            updateUserMarkerOnMap();
            loadNearbyPharmacies();
            return;
        }

        if (!com.trevora.app.location.GpsManager.hasLocationPermission(this)) {
            com.trevora.app.location.GpsManager.requestLocationPermissions(this, 1001);
            Toast.makeText(this, "Location permission required to find nearby pharmacies", Toast.LENGTH_LONG).show();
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
                            loadNearbyPharmacies();
                        } else {
                            Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show();
                        }
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show());
        } catch (SecurityException e) {
            Toast.makeText(this, "Location unavailable — permission required", Toast.LENGTH_LONG).show();
        }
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

    private void loadNearbyPharmacies() {
        loadNearbyPharmacies(5000);
    }

    private void loadNearbyPharmacies(int radiusMeters) {
        Toast.makeText(this, "Searching nearby medical shops (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        OverpassPharmacyFinder.fetchNearbyPharmacies(userLat, userLon, radiusMeters, new OverpassPharmacyFinder.PharmacyCallback() {
            @Override
            public void onSuccess(List<PharmacyPlace> pharmacies) {
                renderPharmacyMarkers(pharmacies);
                if (pharmacies == null || pharmacies.size() < 3) {
                    showExpandSearchFallback(radiusMeters);
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyPharmaciesActivity.this, "Error fetching medical shops", Toast.LENGTH_SHORT).show();
                showExpandSearchFallback(radiusMeters);
            }
        });
    }

    private void showExpandSearchFallback(int currentRadius) {
        if (currentRadius >= 10000 || isFinishing()) return;
        com.google.android.material.snackbar.Snackbar snackbar = com.google.android.material.snackbar.Snackbar.make(
                mapView,
                "No or few results within " + (currentRadius / 1000) + " km — try expanding search area?",
                com.google.android.material.snackbar.Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction("Expand to 10 km", v -> {
            snackbar.dismiss();
            loadNearbyPharmacies(10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#1E293B"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#38BDF8"));
        snackbar.show();
    }

    private void renderPharmacyMarkers(List<PharmacyPlace> pharmacies) {
        for (Marker m : pharmacyMarkers) {
            mapView.getOverlays().remove(m);
        }
        pharmacyMarkers.clear();

        if (pharmacies == null || pharmacies.isEmpty()) {
            Toast.makeText(this, "No medical shops found nearby", Toast.LENGTH_SHORT).show();
            return;
        }

        for (PharmacyPlace pharmacy : pharmacies) {
            GeoPoint point = new GeoPoint(pharmacy.latitude, pharmacy.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.MEDICAL, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showPharmacyDetails(pharmacy);
                return true;
            });

            pharmacyMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
        Toast.makeText(this, "Found " + pharmacies.size() + " nearby medical shops", Toast.LENGTH_SHORT).show();
    }

    private void showPharmacyDetails(PharmacyPlace pharmacy) {
        this.selectedPharmacy = pharmacy;
        cardDetailsOverlay.setVisibility(View.VISIBLE);

        tvName.setText(pharmacy.name);
        if (tvBadge != null) tvBadge.setText(pharmacy.is24Hours ? "💊 24/7 OPEN" : "💊 MEDICAL STORE");
        tvDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", pharmacy.distanceKm > 0 ? pharmacy.distanceKm : 0.5));
        tvAddress.setText(pharmacy.address != null && !pharmacy.address.isEmpty() ? pharmacy.address : "Nearby Pharmacy Store");
        tvPhone.setText("📞 Phone: " + (pharmacy.phone != null && !pharmacy.phone.isEmpty() ? pharmacy.phone : "Not Available"));
        tvHours.setText("⏰ Opening Hours: " + (pharmacy.openingHours != null ? pharmacy.openingHours : "08:00 AM - 10:30 PM"));

        btnNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, pharmacy.latitude, pharmacy.longitude, pharmacy.name);
            startActivity(intent);
        });

        btnCall.setOnClickListener(v -> {
            if (pharmacy.phone != null && !pharmacy.phone.isEmpty()) {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + pharmacy.phone)));
            } else {
                Toast.makeText(this, "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        btnFavorite.setOnClickListener(v -> savePharmacyToFavorites(pharmacy));

        btnShare.setOnClickListener(v -> {
            String text = "Medical Shop: " + pharmacy.name + "\n" + pharmacy.address;
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(shareIntent, "Share Pharmacy"));
        });
    }

    private void savePharmacyToFavorites(PharmacyPlace pharmacy) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        FavoriteEntity fav = new FavoriteEntity(userId, pharmacy.name, pharmacy.latitude, pharmacy.longitude,
                FavoriteEntity.CATEGORY_MEDICAL, pharmacy.address, "Medical Store");

        FavoriteRepository.getInstance(this).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(NearbyPharmaciesActivity.this, "⭐ Saved to Favorites", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyPharmaciesActivity.this, "Error saving favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
