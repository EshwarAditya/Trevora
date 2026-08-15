package com.trevora.app.ui.restaurants;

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
import com.trevora.app.restaurants.OverpassRestaurantFinder;
import com.trevora.app.restaurants.RestaurantPlace;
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
 * Activity presenting Nearby Restaurants using OpenStreetMap with custom vector marker icons.
 * Features zero numeric labels, zero titles on markers, and full Dark Mode support.
 */
public class NearbyRestaurantsActivity extends AppCompatActivity {

    public static final String EXTRA_LAT = "extra_lat";
    public static final String EXTRA_LON = "extra_lon";

    private double userLat = Double.NaN;
    private double userLon = Double.NaN;

    private MapView mapView;
    private MaterialCardView cardDetailsOverlay;
    private RestaurantPlace selectedRestaurant;

    private TextView tvName, tvCuisine, tvRating, tvDistance, tvAddress, tvPhone, tvWebsite, tvHours;
    private Button btnNavigate, btnCall, btnFavorite, btnShare;

    private final List<Marker> restaurantMarkers = new ArrayList<>();
    private Marker userMarkerOverlay;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_nearby_restaurants);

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
        Toolbar toolbar = findViewById(R.id.toolbar_restaurants);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_nearby_restaurants);
        cardDetailsOverlay = findViewById(R.id.card_restaurant_details_overlay);

        tvName = findViewById(R.id.tv_rest_dialog_name);
        tvCuisine = findViewById(R.id.tv_rest_dialog_cuisine);
        tvRating = findViewById(R.id.tv_rest_dialog_rating);
        tvDistance = findViewById(R.id.tv_rest_dialog_distance);
        tvAddress = findViewById(R.id.tv_rest_dialog_address);
        tvPhone = findViewById(R.id.tv_rest_dialog_phone);
        tvWebsite = findViewById(R.id.tv_rest_dialog_website);
        tvHours = findViewById(R.id.tv_rest_dialog_hours);

        btnNavigate = findViewById(R.id.btn_rest_navigate);
        btnCall = findViewById(R.id.btn_rest_call);
        btnFavorite = findViewById(R.id.btn_rest_favorite);
        btnShare = findViewById(R.id.btn_rest_share);

        ImageButton btnClose = findViewById(R.id.btn_rest_dialog_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> cardDetailsOverlay.setVisibility(View.GONE));
        }

        FloatingActionButton fabRefresh = findViewById(R.id.fab_refresh_restaurants);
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
            loadNearbyRestaurants();
            return;
        }

        if (!com.trevora.app.location.GpsManager.hasLocationPermission(this)) {
            com.trevora.app.location.GpsManager.requestLocationPermissions(this, 1001);
            Toast.makeText(this, "Location permission required to find nearby restaurants", Toast.LENGTH_LONG).show();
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
                            loadNearbyRestaurants();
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

    private void loadNearbyRestaurants() {
        loadNearbyRestaurants(5000);
    }

    private void loadNearbyRestaurants(int radiusMeters) {
        Toast.makeText(this, "Searching nearby restaurants (" + (radiusMeters / 1000) + " km)...", Toast.LENGTH_SHORT).show();

        OverpassRestaurantFinder.fetchNearbyRestaurants(userLat, userLon, radiusMeters, new OverpassRestaurantFinder.RestaurantCallback() {
            @Override
            public void onSuccess(List<RestaurantPlace> restaurants) {
                renderRestaurantMarkers(restaurants);
                if (restaurants == null || restaurants.size() < 3) {
                    showExpandSearchFallback(radiusMeters);
                }
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyRestaurantsActivity.this, "Error fetching restaurants", Toast.LENGTH_SHORT).show();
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
            loadNearbyRestaurants(10000);
        });
        snackbar.setBackgroundTint(android.graphics.Color.parseColor("#1E293B"));
        snackbar.setTextColor(android.graphics.Color.WHITE);
        snackbar.setActionTextColor(android.graphics.Color.parseColor("#38BDF8"));
        snackbar.show();
    }

    private void renderRestaurantMarkers(List<RestaurantPlace> restaurants) {
        for (Marker m : restaurantMarkers) {
            mapView.getOverlays().remove(m);
        }
        restaurantMarkers.clear();

        if (restaurants == null || restaurants.isEmpty()) {
            Toast.makeText(this, "No restaurants found nearby", Toast.LENGTH_SHORT).show();
            return;
        }

        for (RestaurantPlace restaurant : restaurants) {
            GeoPoint point = new GeoPoint(restaurant.latitude, restaurant.longitude);
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.RESTAURANT, false));
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, map) -> {
                showRestaurantDetails(restaurant);
                return true;
            });

            restaurantMarkers.add(marker);
            mapView.getOverlays().add(marker);
        }

        mapView.invalidate();
        Toast.makeText(this, "Found " + restaurants.size() + " nearby restaurants", Toast.LENGTH_SHORT).show();
    }

    private void showRestaurantDetails(RestaurantPlace restaurant) {
        this.selectedRestaurant = restaurant;
        cardDetailsOverlay.setVisibility(View.VISIBLE);

        tvName.setText(restaurant.name);
        tvCuisine.setText(restaurant.cuisine != null && !restaurant.cuisine.isEmpty() ? "🍽️ Cuisine: " + restaurant.cuisine : "🍽️ Multi-Cuisine Dining");
        if (tvRating != null) tvRating.setText(restaurant.rating != null ? restaurant.rating : "4.2 ⭐");
        tvDistance.setText(String.format(Locale.ROOT, "📍 %.2f km away", restaurant.distanceKm > 0 ? restaurant.distanceKm : 0.8));
        tvAddress.setText(restaurant.address != null && !restaurant.address.isEmpty() ? restaurant.address : "Nearby Dining Spot");
        tvPhone.setText("📞 Phone: " + (restaurant.phone != null ? restaurant.phone : "Not Available"));
        tvWebsite.setText("🌐 Website: " + (restaurant.website != null ? restaurant.website : "Not Available"));
        tvHours.setText("⏰ Opening Hours: " + (restaurant.openingHours != null ? restaurant.openingHours : "11:00 AM - 11:00 PM"));

        btnNavigate.setOnClickListener(v -> {
            Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, restaurant.latitude, restaurant.longitude, restaurant.name);
            startActivity(intent);
        });

        btnCall.setOnClickListener(v -> {
            if (restaurant.phone != null && !restaurant.phone.isEmpty()) {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + restaurant.phone)));
            } else {
                Toast.makeText(this, "Phone number not available", Toast.LENGTH_SHORT).show();
            }
        });

        btnFavorite.setOnClickListener(v -> saveRestaurantToFavorites(restaurant));

        btnShare.setOnClickListener(v -> {
            String text = "Check out " + restaurant.name + " on Trevora!\n" + restaurant.address;
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(shareIntent, "Share Restaurant"));
        });
    }

    private void saveRestaurantToFavorites(RestaurantPlace restaurant) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        FavoriteEntity fav = new FavoriteEntity(userId, restaurant.name, restaurant.latitude, restaurant.longitude,
                FavoriteEntity.CATEGORY_RESTAURANT, restaurant.address, "Cuisine: " + restaurant.cuisine);

        FavoriteRepository.getInstance(this).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(NearbyRestaurantsActivity.this, "⭐ Saved to Favorites", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(NearbyRestaurantsActivity.this, "Error saving favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
