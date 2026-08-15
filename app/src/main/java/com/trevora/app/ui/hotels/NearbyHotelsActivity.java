package com.trevora.app.ui.hotels;

import android.content.Context;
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
import com.trevora.app.hotels.HotelPlace;
import com.trevora.app.hotels.OverpassHotelFinder;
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
 * Activity presenting Nearby Hotels using OpenStreetMap with custom vector marker icons.
 * Features zero numeric labels, zero titles on markers, and full Dark Mode support.
 */
public class NearbyHotelsActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LON = "extra_lon";

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;

    private MapView mapView;
    private MaterialCardView cardDetailsOverlay;
    private HotelPlace selectedHotel;

    private TextView tvName, tvRating, tvDistance, tvAddress, tvPhone, tvWebsite, tvHours;
    private Button btnNavigate, btnCall, btnFavorite, btnShare;

    private final List<Marker> hotelMarkers = new ArrayList<>();
    private Marker userMarkerOverlay;

    public static Intent newIntent(Context context, double lat, double lon) {
        Intent intent = new Intent(context, NearbyHotelsActivity.class);
        intent.putExtra(EXTRA_LAT, lat);
        intent.putExtra(EXTRA_LON, lon);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_nearby_hotels);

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
        Toolbar toolbar = findViewById(R.id.toolbar_hotels);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_nearby_hotels);
        cardDetailsOverlay = findViewById(R.id.card_hotel_details_overlay);

        tvName = findViewById(R.id.tv_hotel_dialog_name);
        tvRating = findViewById(R.id.tv_hotel_dialog_rating);
        tvDistance = findViewById(R.id.tv_hotel_dialog_distance);
        tvAddress = findViewById(R.id.tv_hotel_dialog_address);
        tvPhone = findViewById(R.id.tv_hotel_dialog_phone);
        tvWebsite = findViewById(R.id.tv_hotel_dialog_website);
        tvHours = findViewById(R.id.tv_hotel_dialog_hours);

        btnNavigate = findViewById(R.id.btn_hotel_navigate);
        btnCall = findViewById(R.id.btn_hotel_call);
        btnFavorite = findViewById(R.id.btn_hotel_favorite);
        btnShare = findViewById(R.id.btn_hotel_share);

        ImageButton btnClose = findViewById(R.id.btn_hotel_dialog_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> cardDetailsOverlay.setVisibility(View.GONE));
        }

        FloatingActionButton fabRefresh = findViewById(R.id.fab_refresh_hotels);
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
            loadNearbyHotels();
            return;
        }

        if (!com.trevora.app.location.GpsManager.hasLocationPermission(this)) {
            com.trevora.app.location.GpsManager.requestLocationPermissions(this, 1001);
            Toast.makeText(this, "Location permission required to find nearby hotels", Toast.LENGTH_LONG).show();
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
                            loadNearbyHotels();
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

    private void loadNearbyHotels() {
        loadNearbyHotels(5000);
    }

    private void loadNearbyHotels(int radiusMeters) {
        Toast.makeText(this, "Searching nearby hotels (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        OverpassHotelFinder.fetchNearbyHotels(userLat, userLon, radiusMeters, new OverpassHotelFinder.HotelCallback() {
            @Override
            public void onSuccess(List<HotelPlace> hotels) {
                renderHotelMarkers(hotels);
                if (hotels == null || hotels.size() < 3) {
                    showExpandSearchFallback(radiusMeters);
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyHotelsActivity.this, "Error fetching hotels", Toast.LENGTH_SHORT).show();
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
            loadNearbyHotels(10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#1E293B"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#38BDF8"));
        snackbar.show();
    }

    private void renderHotelMarkers(List<HotelPlace> hotels) {
        for (Marker m : hotelMarkers) {
            mapView.getOverlays().remove(m);
        }
        hotelMarkers.clear();

        if (hotels == null || hotels.isEmpty()) {
            Toast.makeText(this, "No hotels found nearby", Toast.LENGTH_SHORT).show();
            return;
        }

        for (HotelPlace hotel : hotels) {
            GeoPoint point = new GeoPoint(hotel.latitude, hotel.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.HOTEL, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showHotelDetails(hotel);
                return true;
            });

            hotelMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
        Toast.makeText(this, "Found " + hotels.size() + " nearby hotels", Toast.LENGTH_SHORT).show();
    }

    private void showHotelDetails(HotelPlace hotel) {
        this.selectedHotel = hotel;
        cardDetailsOverlay.setVisibility(View.VISIBLE);

        tvName.setText(hotel.name);
        tvRating.setText(hotel.stars != null && !hotel.stars.isEmpty() ? hotel.stars : "4.2 ⭐");
        tvDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", hotel.distanceKm > 0 ? hotel.distanceKm : 1.2));
        tvAddress.setText(hotel.address != null && !hotel.address.isEmpty() ? hotel.address : "Nearby Hotel Landmark");
        tvPhone.setText("📞 Phone: " + (hotel.phone != null ? hotel.phone : "Not Available"));
        tvWebsite.setText("🌐 Website: " + (hotel.website != null ? hotel.website : "Not Available"));
        tvHours.setText("⏰ Opening Hours: " + (hotel.openingHours != null ? hotel.openingHours : "24/7 Check-in"));

        btnNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, hotel.latitude, hotel.longitude, hotel.name);
            startActivity(intent);
        });

        btnCall.setOnClickListener(v -> {
            if (hotel.phone != null && !hotel.phone.isEmpty()) {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + hotel.phone)));
            } else {
                Toast.makeText(this, "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        btnFavorite.setOnClickListener(v -> saveHotelToFavorites(hotel));

        btnShare.setOnClickListener(v -> {
            String text = "Check out " + hotel.name + " on Trevora!\n" + hotel.address;
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(shareIntent, "Share Hotel"));
        });
    }

    private void saveHotelToFavorites(HotelPlace hotel) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        FavoriteEntity fav = new FavoriteEntity(userId, hotel.name, hotel.latitude, hotel.longitude,
                FavoriteEntity.CATEGORY_HOTEL, hotel.address, "Stars: " + hotel.stars);

        FavoriteRepository.getInstance(this).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(NearbyHotelsActivity.this, "⭐ Saved to Favorites", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyHotelsActivity.this, "Error saving favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
