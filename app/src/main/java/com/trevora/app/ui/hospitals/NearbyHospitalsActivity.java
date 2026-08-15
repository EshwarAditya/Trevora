package com.trevora.app.ui.hospitals;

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
import com.trevora.app.hospitals.HospitalPlace;
import com.trevora.app.hospitals.OverpassHospitalFinder;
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
 * Activity presenting Emergency Hospitals using OpenStreetMap with custom vector marker icons.
 * Features zero numeric labels, zero titles on markers, and full Dark Mode support.
 */
public class NearbyHospitalsActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LON = "extra_lon";

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;

    private MapView mapView;
    private MaterialCardView cardDetailsOverlay;
    private HospitalPlace selectedHospital;

    private TextView tvName, tvEmergency, tvDistance, tvAddress, tvPhone, tvHours;
    private Button btnNavigate, btnCall, btnFavorite, btnShare;

    private final List<Marker> hospitalMarkers = new ArrayList<>();
    private Marker userMarkerOverlay;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_nearby_hospitals);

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
        Toolbar toolbar = findViewById(R.id.toolbar_hospitals);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_nearby_hospitals);
        cardDetailsOverlay = findViewById(R.id.card_hospital_details_overlay);

        tvName = findViewById(R.id.tv_hosp_dialog_name);
        tvEmergency = findViewById(R.id.tv_hosp_dialog_emergency);
        tvDistance = findViewById(R.id.tv_hosp_dialog_distance);
        tvAddress = findViewById(R.id.tv_hosp_dialog_address);
        tvPhone = findViewById(R.id.tv_hosp_dialog_phone);
        tvHours = findViewById(R.id.tv_hosp_dialog_hours);

        btnNavigate = findViewById(R.id.btn_hosp_navigate);
        btnCall = findViewById(R.id.btn_hosp_call);
        btnFavorite = findViewById(R.id.btn_hosp_favorite);
        btnShare = findViewById(R.id.btn_hosp_share);

        ImageButton btnClose = findViewById(R.id.btn_hosp_dialog_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> cardDetailsOverlay.setVisibility(View.GONE));
        }

        FloatingActionButton fabRefresh = findViewById(R.id.fab_refresh_hospitals);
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
            loadNearbyHospitals();
            return;
        }

        if (!com.trevora.app.location.GpsManager.hasLocationPermission(this)) {
            com.trevora.app.location.GpsManager.requestLocationPermissions(this, 1001);
            Toast.makeText(this, "Location permission required to find nearby hospitals", Toast.LENGTH_LONG).show();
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
                            loadNearbyHospitals();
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

    private void loadNearbyHospitals() {
        loadNearbyHospitals(5000);
    }

    private void loadNearbyHospitals(int radiusMeters) {
        Toast.makeText(this, "Searching nearby hospitals (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        OverpassHospitalFinder.fetchNearbyHospitals(userLat, userLon, radiusMeters, new OverpassHospitalFinder.HospitalCallback() {
            @Override
            public void onSuccess(List<HospitalPlace> hospitals) {
                renderHospitalMarkers(hospitals);
                if (hospitals == null || hospitals.size() < 3) {
                    showExpandSearchFallback(radiusMeters);
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyHospitalsActivity.this, "Error fetching hospitals", Toast.LENGTH_SHORT).show();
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
            loadNearbyHospitals(10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#1E293B"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#38BDF8"));
        snackbar.show();
    }

    private void renderHospitalMarkers(List<HospitalPlace> hospitals) {
        for (Marker m : hospitalMarkers) {
            mapView.getOverlays().remove(m);
        }
        hospitalMarkers.clear();

        if (hospitals == null || hospitals.isEmpty()) {
            Toast.makeText(this, "No hospitals found nearby", Toast.LENGTH_SHORT).show();
            return;
        }

        for (HospitalPlace hospital : hospitals) {
            GeoPoint point = new GeoPoint(hospital.latitude, hospital.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.HOSPITAL, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showHospitalDetails(hospital);
                return true;
            });

            hospitalMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
        Toast.makeText(this, "Found " + hospitals.size() + " nearby hospitals", Toast.LENGTH_SHORT).show();
    }

    private void showHospitalDetails(HospitalPlace hospital) {
        this.selectedHospital = hospital;
        cardDetailsOverlay.setVisibility(View.VISIBLE);

        tvName.setText(hospital.name);
        tvEmergency.setText("🚨 Emergency: " + (hospital.emergency != null ? hospital.emergency : "Available 24/7"));
        tvDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", hospital.distanceKm > 0 ? hospital.distanceKm : 1.0));
        tvAddress.setText(hospital.address != null && !hospital.address.isEmpty() ? hospital.address : "Nearby Medical Center");
        tvPhone.setText("📞 Phone: " + (hospital.phone != null && !hospital.phone.isEmpty() ? hospital.phone : "108 / 102 Emergency"));
        tvHours.setText("⏰ Opening Hours: " + (hospital.openingHours != null ? hospital.openingHours : "24/7 Emergency Care"));

        btnNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, hospital.latitude, hospital.longitude, hospital.name);
            startActivity(intent);
        });

        btnCall.setOnClickListener(v -> {
            String phone = hospital.phone != null && !hospital.phone.isEmpty() ? hospital.phone : "108";
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone)));
        });

        btnFavorite.setOnClickListener(v -> saveHospitalToFavorites(hospital));

        btnShare.setOnClickListener(v -> {
            String text = "Emergency Location: " + hospital.name + "\n" + hospital.address;
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(shareIntent, "Share Hospital"));
        });
    }

    private void saveHospitalToFavorites(HospitalPlace hospital) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        FavoriteEntity fav = new FavoriteEntity(userId, hospital.name, hospital.latitude, hospital.longitude,
                FavoriteEntity.CATEGORY_HOSPITAL, hospital.address, "Emergency Care");

        FavoriteRepository.getInstance(this).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(NearbyHospitalsActivity.this, "⭐ Saved to Favorites", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyHospitalsActivity.this, "Error saving favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
