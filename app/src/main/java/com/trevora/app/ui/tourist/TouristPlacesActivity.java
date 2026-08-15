package com.trevora.app.ui.tourist;

import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.TransitionManager;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.location.TrackingSession;
import com.trevora.app.ui.map.AnimatedLocationOverlay;
import com.trevora.app.ui.map.MarkerAnimator;
import com.trevora.app.ui.map.MarkerIconHelper;
import com.trevora.app.ui.navigation.EnhancedNavigationActivity;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.FolderOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity presenting Telangana tourist destinations featuring 3 View Modes (List, Grid, Map),
 * sorting menu, filter chips, OpenStreetMap integration, user position tracking,
 * route preview polylines, detail navigation, and in-app turn-by-turn navigation.
 */
public class TouristPlacesActivity extends AppCompatActivity implements TouristPlaceAdapter.OnPlaceClickListener {

    private static final int VIEW_MODE_LIST = 0;
    private static final int VIEW_MODE_GRID = 1;
    private static final int VIEW_MODE_MAP = 2;

    private RecyclerView rvTouristPlaces;
    private TouristPlaceAdapter adapter;
    private RelativeLayout layoutMapContainer;
    private MapView mapView;
    private IMapController mapController;
    private FolderOverlay markerFolderOverlay;

    private EditText etSearch;
    private ImageButton btnClearSearch;
    private MaterialButton btnSortOptions;
    private MaterialButton btnToggleView;
    private ChipGroup chipGroupCategories;
    private TextView tvResultsCount;
    private View layoutEmptySearch;
    private ViewGroup mainContentContainer;

    // Selected Place Map Card
    private MaterialCardView cardPlaceInfo;
    private TextView tvPlaceName, tvPlaceDistrict, tvPlaceDistanceEta;
    private ImageButton btnClosePlaceCard;
    private MaterialButton btnPlaceExplore, btnPlaceNavigate;

    private Polyline routePreviewPolyline;
    private AnimatedLocationOverlay userLocationOverlay;

    private TelanganaTouristRepository repository;
    private List<TouristPlace> currentFilteredPlaces = new ArrayList<>();
    private List<Marker> mapMarkers = new ArrayList<>();

    private String currentCategory = TelanganaTouristRepository.CATEGORY_ALL;
    private String currentQuery = "";
    private String currentSortBy = "alphabetical";
    private boolean isFavoritesOnly = false;
    private int currentViewMode = VIEW_MODE_LIST;
    private TouristPlace selectedPlace = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        Configuration.getInstance().getAdditionalHttpRequestProperties().put("Referer", "https://com.trevora.app");

        setContentView(R.layout.activity_tourist_places);

        repository = TelanganaTouristRepository.getInstance();
        repository.restoreFavorites(this);

        initViews();
        setupToolbar();
        setupSearchAndFilters();
        setupMapView();

        filterPlaces();
        // Background refresh only when needed (data loads instantly from local seeded dataset)
        repository.downloadTouristImages(this, new TelanganaTouristRepository.OnImagesDownloadedListener() {
            @Override
            public void onSuccess(List<TouristPlace> places) {
                runOnUiThread(() -> filterPlaces());
            }

            @Override
            public void onFailure(Exception e) {
                // Keep local seeded data active seamlessly
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) {
            mapView.onPause();
        }
    }

    private void initViews() {
        mainContentContainer = findViewById(android.R.id.content);
        rvTouristPlaces = findViewById(R.id.rv_tourist_places);
        layoutMapContainer = findViewById(R.id.layout_map_container);
        mapView = findViewById(R.id.tourist_map_view);
        etSearch = findViewById(R.id.et_search);
        btnClearSearch = findViewById(R.id.btn_clear_search);
        btnSortOptions = findViewById(R.id.btn_sort_options);
        btnToggleView = findViewById(R.id.btn_toggle_view);
        chipGroupCategories = findViewById(R.id.chip_group_categories);
        tvResultsCount = findViewById(R.id.tv_results_count);
        layoutEmptySearch = findViewById(R.id.layout_empty_search);

        // Map Place Card Views
        cardPlaceInfo = findViewById(R.id.card_tourist_map_place_info);
        tvPlaceName = findViewById(R.id.tv_tourist_map_place_name);
        tvPlaceDistrict = findViewById(R.id.tv_tourist_map_district);
        tvPlaceDistanceEta = findViewById(R.id.tv_tourist_map_distance_eta);
        btnClosePlaceCard = findViewById(R.id.btn_close_tourist_map_card);
        btnPlaceExplore = findViewById(R.id.btn_tourist_map_explore);
        btnPlaceNavigate = findViewById(R.id.btn_tourist_map_navigate);

        FloatingActionButton fabRecenterMap = findViewById(R.id.fab_recenter_map);

        rvTouristPlaces.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TouristPlaceAdapter(this, this);
        rvTouristPlaces.setAdapter(adapter);

        if (btnSortOptions != null) {
            btnSortOptions.setOnClickListener(v -> showSortPopupMenu(v));
        }

        btnToggleView.setOnClickListener(v -> cycleViewMode());
        fabRecenterMap.setOnClickListener(v -> centerMapOnUserOrTelangana());

        if (btnClosePlaceCard != null) {
            btnClosePlaceCard.setOnClickListener(v -> hidePlaceCard());
        }

        if (btnPlaceExplore != null) {
            btnPlaceExplore.setOnClickListener(v -> {
                if (selectedPlace != null) {
                    onPlaceClick(selectedPlace, null);
                }
            });
        }

        if (btnPlaceNavigate != null) {
            btnPlaceNavigate.setOnClickListener(v -> {
                if (selectedPlace != null) {
                    Intent intent = EnhancedNavigationActivity.newIntent(
                            this,
                            selectedPlace.getLatitude(),
                            selectedPlace.getLongitude(),
                            selectedPlace.getName()
                    );
                    startActivity(intent);
                }
            });
        }
    }

    private void setupToolbar() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar_tourist);
        toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupSearchAndFilters() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString();
                btnClearSearch.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                filterPlaces();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClearSearch.setOnClickListener(v -> {
            etSearch.setText("");
            currentQuery = "";
            filterPlaces();
        });

        chipGroupCategories.setOnCheckedChangeListener((group, checkedId) -> {
            isFavoritesOnly = false;
            if (checkedId == R.id.chip_waterfalls) {
                currentCategory = TelanganaTouristRepository.CATEGORY_WATERFALLS;
            } else if (checkedId == R.id.chip_lakes) {
                currentCategory = TelanganaTouristRepository.CATEGORY_LAKES;
            } else if (checkedId == R.id.chip_sunsets) {
                currentCategory = TelanganaTouristRepository.CATEGORY_SUNSETS;
            } else if (checkedId == R.id.chip_nature) {
                currentCategory = TelanganaTouristRepository.CATEGORY_NATURE;
            } else if (checkedId == R.id.chip_forts) {
                currentCategory = TelanganaTouristRepository.CATEGORY_FORTS;
            } else if (checkedId == R.id.chip_historical) {
                currentCategory = TelanganaTouristRepository.CATEGORY_HISTORICAL;
            } else if (checkedId == R.id.chip_temples) {
                currentCategory = TelanganaTouristRepository.CATEGORY_TEMPLES;
            } else if (checkedId == R.id.chip_favorites) {
                currentCategory = TelanganaTouristRepository.CATEGORY_ALL;
                isFavoritesOnly = true;
            } else {
                currentCategory = TelanganaTouristRepository.CATEGORY_ALL;
            }
            filterPlaces();
        });
    }

    private void showSortPopupMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Rating (High to Low ⭐)");
        popup.getMenu().add(0, 2, 1, "Alphabetical (A - Z 🔤)");
        popup.getMenu().add(0, 3, 2, "District Name (📍)");
        popup.getMenu().add(0, 4, 3, "Favorites Only (⭐)");

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    currentSortBy = "rating";
                    isFavoritesOnly = false;
                    Toast.makeText(this, "Sorted by Rating", Toast.LENGTH_SHORT).show();
                    break;
                case 2:
                    currentSortBy = "alphabetical";
                    isFavoritesOnly = false;
                    Toast.makeText(this, "Sorted Alphabetically", Toast.LENGTH_SHORT).show();
                    break;
                case 3:
                    currentSortBy = "district";
                    isFavoritesOnly = false;
                    Toast.makeText(this, "Sorted by District", Toast.LENGTH_SHORT).show();
                    break;
                case 4:
                    currentSortBy = "favorites";
                    isFavoritesOnly = true;
                    Toast.makeText(this, "Showing Favorites", Toast.LENGTH_SHORT).show();
                    break;
            }
            filterPlaces();
            return true;
        });
        popup.show();
    }

    private void setupMapView() {
        com.trevora.app.ui.map.MapTilerConfig.applyMapTiler(mapView);
        mapView.setMultiTouchControls(true);

        mapController = mapView.getController();
        mapController.setZoom(8.5);

        // User Location Animated Overlay
        userLocationOverlay = new AnimatedLocationOverlay(this, mapView);
        mapView.getOverlays().add(userLocationOverlay);

        // Route Preview Polyline
        routePreviewPolyline = new Polyline(mapView);
        routePreviewPolyline.setColor(0xFF4F46E5);
        routePreviewPolyline.setWidth(10f);
        mapView.getOverlays().add(routePreviewPolyline);

        // Marker Folder Overlay setup
        markerFolderOverlay = new FolderOverlay();
        mapView.getOverlays().add(markerFolderOverlay);

        centerMapOnUserOrTelangana();
    }

    private Location getUserLocation() {
        TrackingSession session = LocationRepository.getInstance().getSession();
        if (session != null && !session.isEmpty()) {
            List<Location> points = session.getPoints();
            if (points != null && !points.isEmpty()) {
                return points.get(points.size() - 1);
            }
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (lm != null) {
                Location loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (loc == null) loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                return loc;
            }
        } catch (SecurityException ignored) {}
        return null;
    }

    private void centerMapOnUserOrTelangana() {
        Location userLoc = getUserLocation();
        if (userLoc != null) {
            GeoPoint userPoint = new GeoPoint(userLoc.getLatitude(), userLoc.getLongitude());
            mapController.animateTo(userPoint, 13.0, 600L);
        } else {
            GeoPoint telanganaCenter = new GeoPoint(17.874, 78.100);
            mapController.animateTo(telanganaCenter, 8.5, 600L);
        }
    }

    private void filterPlaces() {
        currentFilteredPlaces = repository.searchAndFilterPlaces(currentQuery, currentCategory, currentSortBy, isFavoritesOnly);
        adapter.setPlaces(currentFilteredPlaces);

        int count = currentFilteredPlaces.size();
        tvResultsCount.setText("Showing " + count + " destination" + (count != 1 ? "s" : ""));

        if (count == 0) {
            rvTouristPlaces.setVisibility(View.GONE);
            layoutEmptySearch.setVisibility(View.VISIBLE);
            TextView tvEmptyTitle = layoutEmptySearch.findViewById(R.id.tv_empty_title);
            if (tvEmptyTitle != null) {
                tvEmptyTitle.setText("No " + currentCategory + " Destinations Found");
            }
        } else {
            layoutEmptySearch.setVisibility(View.GONE);
            if (currentViewMode != VIEW_MODE_MAP) {
                rvTouristPlaces.setVisibility(View.VISIBLE);
            }
        }

        updateMapMarkers();
    }

    private void updateMapMarkers() {
        if (mapView == null || markerFolderOverlay == null) return;

        markerFolderOverlay.getItems().clear();
        mapMarkers.clear();

        for (TouristPlace place : currentFilteredPlaces) {
            GeoPoint point = new GeoPoint(place.getLatitude(), place.getLongitude());
            Marker marker = new Marker(mapView);
            marker.setPosition(point);
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            marker.setIcon(MarkerIconHelper.getMarkerIconForCategory(this, place.getCategory(), false));
            marker.setTitle(place.getName());
            marker.setInfoWindow(null);

            marker.setOnMarkerClickListener((m, mv) -> {
                onMarkerSelected(place, m);
                return true;
            });

            markerFolderOverlay.add(marker);
            mapMarkers.add(marker);
        }

        mapView.invalidate();
    }

    private void onMarkerSelected(TouristPlace place, Marker marker) {
        if (place == null || marker == null) return;
        this.selectedPlace = place;

        // Bounce Animation
        MarkerAnimator.animateMarkerBounce(marker, mapView);

        // Smooth Camera Pan
        GeoPoint placePoint = new GeoPoint(place.getLatitude(), place.getLongitude());
        mapController.animateTo(placePoint, 14.5, 600L);

        // Calculate Distance and ETA from User Location
        Location userLoc = getUserLocation();
        double distanceKm = 0.0;
        int etaMins = 0;
        if (userLoc != null) {
            float[] results = new float[1];
            Location.distanceBetween(userLoc.getLatitude(), userLoc.getLongitude(), place.getLatitude(), place.getLongitude(), results);
            distanceKm = results[0] / 1000.0;
            etaMins = Math.max(5, (int) ((distanceKm / 40.0) * 60));

            // Draw Route Preview Polyline
            List<GeoPoint> routePoints = new ArrayList<>();
            routePoints.add(new GeoPoint(userLoc.getLatitude(), userLoc.getLongitude()));
            routePoints.add(placePoint);
            routePreviewPolyline.setPoints(routePoints);
            routePreviewPolyline.setVisible(true);
        } else {
            routePreviewPolyline.setVisible(false);
        }

        // Show Details Card
        if (tvPlaceName != null) tvPlaceName.setText(place.getName());
        if (tvPlaceDistrict != null) tvPlaceDistrict.setText(place.getDistrict() + " • " + place.getRating() + " ⭐");
        if (tvPlaceDistanceEta != null) {
            if (distanceKm > 0.0) {
                tvPlaceDistanceEta.setText(String.format(Locale.US, "📍 %.1f km away • Est. %d mins travel time", distanceKm, etaMins));
            } else {
                tvPlaceDistanceEta.setText("📍 Destination in " + place.getDistrict());
            }
        }

        if (cardPlaceInfo != null) {
            cardPlaceInfo.setVisibility(View.VISIBLE);
        }
        mapView.invalidate();
    }

    private void hidePlaceCard() {
        if (cardPlaceInfo != null) {
            cardPlaceInfo.setVisibility(View.GONE);
        }
        if (routePreviewPolyline != null) {
            routePreviewPolyline.setVisible(false);
        }
        this.selectedPlace = null;
        mapView.invalidate();
    }

    private void cycleViewMode() {
        if (mainContentContainer != null) {
            TransitionManager.beginDelayedTransition(mainContentContainer);
        }

        currentViewMode = (currentViewMode + 1) % 3;

        switch (currentViewMode) {
            case VIEW_MODE_LIST:
                layoutMapContainer.setVisibility(View.GONE);
                hidePlaceCard();
                rvTouristPlaces.setLayoutManager(new LinearLayoutManager(this));
                rvTouristPlaces.setVisibility(currentFilteredPlaces.isEmpty() ? View.GONE : View.VISIBLE);
                btnToggleView.setText("List");
                btnToggleView.setIconResource(R.drawable.ic_dashboard);
                break;

            case VIEW_MODE_GRID:
                layoutMapContainer.setVisibility(View.GONE);
                hidePlaceCard();
                rvTouristPlaces.setLayoutManager(new GridLayoutManager(this, 2));
                rvTouristPlaces.setVisibility(currentFilteredPlaces.isEmpty() ? View.GONE : View.VISIBLE);
                btnToggleView.setText("Grid");
                btnToggleView.setIconResource(R.drawable.ic_explore);
                break;

            case VIEW_MODE_MAP:
                rvTouristPlaces.setVisibility(View.GONE);
                layoutMapContainer.setVisibility(View.VISIBLE);
                btnToggleView.setText("Map");
                btnToggleView.setIconResource(R.drawable.ic_map);
                centerMapOnUserOrTelangana();
                break;
        }
    }

    @Override
    public void onPlaceClick(TouristPlace place, View sharedImageView) {
        if (place != null) {
            Intent intent = new Intent(this, TouristPlaceDetailsActivity.class);
            intent.putExtra("tourist_place", place);
            if (sharedImageView != null) {
                androidx.core.app.ActivityOptionsCompat options =
                        androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(
                                this, sharedImageView, "hero_image");
                startActivity(intent, options.toBundle());
            } else {
                startActivity(intent);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (userLocationOverlay != null) {
            userLocationOverlay.onDestroy();
        }
        if (mapView != null) {
            try {
                mapView.onDetach();
            } catch (Exception ignored) {}
            mapView = null;
        }
    }
}
