package com.trevora.app.ui.favorite;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.repository.FavoriteRepository;
import com.trevora.app.ui.map.MapActivity;

import java.util.List;
import java.util.Locale;

/**
 * Primary Activity presenting the unified Favourite Destinations module:
 * Search, Category Filtering (Tourist, Hotels, Restaurants, Hospitals, Fuel, EV, Custom),
 * Sorting (Date Added, Name A-Z), View Map, Navigation start, Share Location, and Delete.
 */
public class FavoriteDestinationsActivity extends AppCompatActivity implements FavoriteAdapter.OnFavoriteActionListener {

    private EditText etSearch;
    private Spinner spinnerSort;
    private RecyclerView rvFavorites;
    private FavoriteAdapter adapter;
    private LinearLayout layoutEmpty;

    private String currentQuery = "";
    private String currentCategory = "All";
    private String currentSort = "Date Added";

    public static Intent newIntent(Context context) {
        return new Intent(context, FavoriteDestinationsActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!com.trevora.app.auth.GuestAccessGuard.check(this)) {
            finish();
            return;
        }
        setContentView(R.layout.activity_favorite_destinations);

        bindViews();
        setupCategoryChips();
        setupSortSpinner();
        loadFavoritesData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_favorites);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Favourite Destinations");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etSearch = findViewById(R.id.et_search_favorites);
        spinnerSort = findViewById(R.id.spinner_sort_favorites);
        layoutEmpty = findViewById(R.id.layout_empty_favorites);

        rvFavorites = findViewById(R.id.rv_favorite_places);
        rvFavorites.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FavoriteAdapter(this);
        adapter.setListener(this);
        rvFavorites.setAdapter(adapter);

        FloatingActionButton fabAdd = findViewById(R.id.fab_add_favorite);
        if (fabAdd != null) {
            fabAdd.setOnClickListener(v -> showAddCustomFavoriteDialog());
        }

        if (etSearch != null) {
            etSearch.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentQuery = s.toString();
                    adapter.applyFilterAndSort(currentQuery, currentCategory, currentSort);
                    updateEmptyState();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void setupCategoryChips() {
        Chip chipAll = findViewById(R.id.chip_fav_all);
        Chip chipTourist = findViewById(R.id.chip_fav_tourist);
        Chip chipHotels = findViewById(R.id.chip_fav_hotels);
        Chip chipRestaurants = findViewById(R.id.chip_fav_restaurants);
        Chip chipHospitals = findViewById(R.id.chip_fav_hospitals);
        Chip chipMedical = findViewById(R.id.chip_fav_medical);
        Chip chipFuel = findViewById(R.id.chip_fav_fuel);
        Chip chipEv = findViewById(R.id.chip_fav_ev);
        Chip chipCustom = findViewById(R.id.chip_fav_custom);

        if (chipAll != null) chipAll.setOnClickListener(v -> setCategoryFilter("All"));
        if (chipTourist != null) chipTourist.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_TOURIST));
        if (chipHotels != null) chipHotels.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_HOTEL));
        if (chipRestaurants != null) chipRestaurants.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_RESTAURANT));
        if (chipHospitals != null) chipHospitals.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_HOSPITAL));
        if (chipMedical != null) chipMedical.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_MEDICAL));
        if (chipFuel != null) chipFuel.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_FUEL));
        if (chipEv != null) chipEv.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_EV));
        if (chipCustom != null) chipCustom.setOnClickListener(v -> setCategoryFilter(FavoriteEntity.CATEGORY_CUSTOM));
    }

    private void setCategoryFilter(String category) {
        currentCategory = category;
        adapter.applyFilterAndSort(currentQuery, currentCategory, currentSort);
        updateEmptyState();
    }

    private void setupSortSpinner() {
        if (spinnerSort == null) return;
        String[] sortOptions = {"Date Added", "Name A-Z"};
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, sortOptions);
        spinnerSort.setAdapter(sortAdapter);

        spinnerSort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                currentSort = sortOptions[position];
                adapter.applyFilterAndSort(currentQuery, currentCategory, currentSort);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void loadFavoritesData() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        FavoriteRepository.getInstance(this).getFavorites(userId, new FavoriteRepository.Callback<List<FavoriteEntity>>() {
            @Override
            public void onSuccess(List<FavoriteEntity> result) {
                adapter.setFavorites(result);
                adapter.applyFilterAndSort(currentQuery, currentCategory, currentSort);
                updateEmptyState();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(FavoriteDestinationsActivity.this, "Failed to load favourite destinations", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateEmptyState() {
        if (layoutEmpty == null || rvFavorites == null) return;
        if (adapter.getItemCount() == 0) {
            layoutEmpty.setVisibility(View.VISIBLE);
            rvFavorites.setVisibility(View.GONE);
        } else {
            layoutEmpty.setVisibility(View.GONE);
            rvFavorites.setVisibility(View.VISIBLE);
        }
    }

    private void showAddCustomFavoriteDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_favorite, null);
        EditText etName = dialogView.findViewById(R.id.et_dialog_fav_name);
        Spinner spinnerCategory = dialogView.findViewById(R.id.spinner_dialog_fav_category);
        EditText etAddress = dialogView.findViewById(R.id.et_dialog_fav_address);
        EditText etNotes = dialogView.findViewById(R.id.et_dialog_fav_notes);

        String[] categories = {
                FavoriteEntity.CATEGORY_TOURIST,
                FavoriteEntity.CATEGORY_HOTEL,
                FavoriteEntity.CATEGORY_RESTAURANT,
                FavoriteEntity.CATEGORY_HOSPITAL,
                FavoriteEntity.CATEGORY_MEDICAL,
                FavoriteEntity.CATEGORY_FUEL,
                FavoriteEntity.CATEGORY_EV,
                FavoriteEntity.CATEGORY_CUSTOM
        };

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(catAdapter);

        new AlertDialog.Builder(this)
                .setView(dialogView)
                .setPositiveButton("Save Destination", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(this, "Destination name is required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String category = categories[spinnerCategory.getSelectedItemPosition()];
                    String address = etAddress.getText().toString().trim();
                    String notes = etNotes.getText().toString().trim();

                    com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                    String uid = user != null ? user.getUid() : "guest";

                    double lat = Double.NaN;
                    double lon = Double.NaN;
                    if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        try {
                            android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
                            if (lm != null) {
                                android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                                if (loc == null) loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                                if (loc != null) {
                                    lat = loc.getLatitude();
                                    lon = loc.getLongitude();
                                }
                            }
                        } catch (SecurityException ignored) {}
                    }
                    if (Double.isNaN(lat) || Double.isNaN(lon)) {
                        lat = 0.0;
                        lon = 0.0;
                    }

                    FavoriteEntity favorite = new FavoriteEntity(uid, name, lat, lon, category, address, notes);
                    FavoriteRepository.getInstance(this).addFavorite(favorite, new FavoriteRepository.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(FavoriteDestinationsActivity.this, "⭐ Saved " + name + " to Favourite Destinations!", Toast.LENGTH_SHORT).show();
                            loadFavoritesData();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(FavoriteDestinationsActivity.this, "Failed to save favourite destination", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- OnFavoriteActionListener Callbacks -------------------------

    @Override
    public void onMapClick(FavoriteEntity favorite) {
        Intent intent = new Intent(this, MapActivity.class);
        startActivity(intent);
    }

    @Override
    public void onNavigateClick(FavoriteEntity favorite) {
        Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(this, favorite.latitude, favorite.longitude, favorite.name);
        startActivity(intent);
    }

    @Override
    public void onShareClick(FavoriteEntity favorite) {
        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f",
                favorite.latitude, favorite.longitude, favorite.latitude, favorite.longitude);
        String text = String.format(Locale.US, "📍 Favourite Destination: %s\n🏷️ Category: %s\n🏠 Address: %s\n🗺️ OpenStreetMap: %s",
                favorite.name, favorite.category, favorite.address, osmUrl);

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Favourite Destination: " + favorite.name);
        shareIntent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(shareIntent, "Share Favourite Destination"));
    }

    @Override
    public void onDeleteClick(FavoriteEntity favorite) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Favourite Destination")
                .setMessage("Remove " + favorite.name + " from your favourite destinations?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    FavoriteRepository.getInstance(this).deleteFavorite(favorite, new FavoriteRepository.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(FavoriteDestinationsActivity.this, "Removed from favourite destinations", Toast.LENGTH_SHORT).show();
                            loadFavoritesData();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(FavoriteDestinationsActivity.this, "Error deleting favourite destination", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
