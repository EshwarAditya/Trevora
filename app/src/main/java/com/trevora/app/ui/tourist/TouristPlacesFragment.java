package com.trevora.app.ui.tourist;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.trevora.app.R;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;

import java.util.List;

public class TouristPlacesFragment extends Fragment implements TouristPlaceAdapter.OnPlaceClickListener {

    private EditText searchEditText;
    private ChipGroup categoryChipGroup;
    private RecyclerView recyclerView;
    private TouristPlaceAdapter adapter;

    private TelanganaTouristRepository repository;
    private String currentCategoryFilter = TelanganaTouristRepository.CATEGORY_ALL;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.activity_tourist_places, container, false);

        repository = TelanganaTouristRepository.getInstance();

        // Hide standalone activity toolbar if present in inflated layout
        View toolbar = view.findViewById(R.id.toolbar);
        if (toolbar != null) {
            toolbar.setVisibility(View.GONE);
        }

        searchEditText = view.findViewById(R.id.et_search);
        categoryChipGroup = view.findViewById(R.id.chip_group_categories);

        recyclerView = view.findViewById(R.id.rv_tourist_places);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TouristPlaceAdapter(requireContext(), this);
        recyclerView.setAdapter(adapter);

        setupSearchAndFilters();
        setupExploreAndCreateButtons(view);
        loadPlaces();

        return view;
    }

    private void setupExploreAndCreateButtons(View view) {
        // EXPLORE Category Cards
        View btnCatDestinations = view.findViewById(R.id.btn_cat_destinations);
        if (btnCatDestinations != null) {
            btnCatDestinations.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_ALL));
        }

        View btnCatNature = view.findViewById(R.id.btn_cat_nature);
        if (btnCatNature != null) {
            btnCatNature.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_NATURE));
        }

        View btnCatWaterfalls = view.findViewById(R.id.btn_cat_waterfalls);
        if (btnCatWaterfalls != null) {
            btnCatWaterfalls.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_WATERFALLS));
        }

        View btnCatLakes = view.findViewById(R.id.btn_cat_lakes);
        if (btnCatLakes != null) {
            btnCatLakes.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_LAKES));
        }

        View btnCatSunsets = view.findViewById(R.id.btn_cat_sunsets);
        if (btnCatSunsets != null) {
            btnCatSunsets.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_SUNSETS));
        }

        View btnCatHeritage = view.findViewById(R.id.btn_cat_heritage);
        if (btnCatHeritage != null) {
            btnCatHeritage.setOnClickListener(v -> selectCategoryFilter(TelanganaTouristRepository.CATEGORY_HISTORICAL));
        }

        View btnCatFood = view.findViewById(R.id.btn_cat_food);
        if (btnCatFood != null) {
            btnCatFood.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.trevora.app.ui.restaurants.NearbyRestaurantsActivity.class)));
        }

        View btnCatShopping = view.findViewById(R.id.btn_cat_shopping);
        if (btnCatShopping != null) {
            btnCatShopping.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.trevora.app.ui.essentials.NearbyEssentialsActivity.class)));
        }

        View btnCatNearby = view.findViewById(R.id.btn_cat_nearby);
        if (btnCatNearby != null) {
            btnCatNearby.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), com.trevora.app.ui.nearby.NearbyAllActivity.class)));
        }

        // CREATE Action Cards (Requires authentication for guest mode)
        View btnCreatePlanTrip = view.findViewById(R.id.btn_create_plan_trip);
        if (btnCreatePlanTrip != null) {
            btnCreatePlanTrip.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireContext(), com.trevora.app.ui.map.TripPreparationActivity.class));
            });
        }

        View btnCreateStartTrip = view.findViewById(R.id.btn_create_start_trip);
        if (btnCreateStartTrip != null) {
            btnCreateStartTrip.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireContext(), com.trevora.app.ui.map.TripPreparationActivity.class));
            });
        }

        View btnCreateTravelDiary = view.findViewById(R.id.btn_create_travel_diary);
        if (btnCreateTravelDiary != null) {
            btnCreateTravelDiary.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireContext(), com.trevora.app.ui.analytics.AnalyticsActivity.class));
            });
        }

        View btnCreatePacking = view.findViewById(R.id.btn_create_packing);
        if (btnCreatePacking != null) {
            btnCreatePacking.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireContext(), com.trevora.app.ui.packing.TripPackingActivity.class));
            });
        }

        View btnCreateExpenses = view.findViewById(R.id.btn_create_expenses);
        if (btnCreateExpenses != null) {
            btnCreateExpenses.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                startActivity(new Intent(requireContext(), com.trevora.app.ui.expense.TripExpensesActivity.class));
            });
        }

        View btnCreateShareTrip = view.findViewById(R.id.btn_create_share_trip);
        if (btnCreateShareTrip != null) {
            btnCreateShareTrip.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Trevora Travel Adventure");
                shareIntent.putExtra(Intent.EXTRA_TEXT, "Check out my Telangana travel route on Trevora!");
                startActivity(Intent.createChooser(shareIntent, "Share Trip"));
            });
        }
    }

    private void selectCategoryFilter(String category) {
        currentCategoryFilter = category;
        filterPlaces(searchEditText != null ? searchEditText.getText().toString() : "");
    }

    private void setupSearchAndFilters() {
        if (searchEditText != null) {
            searchEditText.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    filterPlaces(s.toString());
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        if (categoryChipGroup != null) {
            categoryChipGroup.setOnCheckedChangeListener((group, checkedId) -> {
                Chip chip = group.findViewById(checkedId);
                if (chip != null) {
                    String raw = chip.getText().toString().toLowerCase();
                    if (raw.contains("waterfall")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_WATERFALLS;
                    } else if (raw.contains("lake")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_LAKES;
                    } else if (raw.contains("sunset")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_SUNSETS;
                    } else if (raw.contains("nature")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_NATURE;
                    } else if (raw.contains("fort")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_FORTS;
                    } else if (raw.contains("heritage") || raw.contains("historical")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_HISTORICAL;
                    } else if (raw.contains("temple")) {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_TEMPLES;
                    } else {
                        currentCategoryFilter = TelanganaTouristRepository.CATEGORY_ALL;
                    }
                } else {
                    currentCategoryFilter = TelanganaTouristRepository.CATEGORY_ALL;
                }
                filterPlaces(searchEditText != null ? searchEditText.getText().toString() : "");
            });
        }
    }

    private void loadPlaces() {
        List<TouristPlace> allPlaces = repository.getAllPlaces();
        adapter.setPlaces(allPlaces);

        repository.downloadTouristImages(requireContext(), new TelanganaTouristRepository.OnImagesDownloadedListener() {
            @Override
            public void onSuccess(List<TouristPlace> places) {
                if (isAdded()) {
                    requireActivity().runOnUiThread(() -> filterPlaces(searchEditText != null ? searchEditText.getText().toString() : ""));
                }
            }

            @Override
            public void onFailure(Exception e) {}
        });
    }

    private void filterPlaces(String query) {
        List<TouristPlace> filtered = repository.searchPlaces(query, currentCategoryFilter);
        adapter.setPlaces(filtered);

        View layoutEmptySearch = getView() != null ? getView().findViewById(R.id.layout_empty_search) : null;
        if (layoutEmptySearch != null) {
            if (filtered == null || filtered.isEmpty()) {
                if (recyclerView != null) recyclerView.setVisibility(View.GONE);
                layoutEmptySearch.setVisibility(View.VISIBLE);
                android.widget.TextView tvEmptyTitle = layoutEmptySearch.findViewById(R.id.tv_empty_title);
                if (tvEmptyTitle != null) {
                    tvEmptyTitle.setText("No " + currentCategoryFilter + " Destinations Found");
                }
            } else {
                layoutEmptySearch.setVisibility(View.GONE);
                if (recyclerView != null) recyclerView.setVisibility(View.VISIBLE);
            }
        }
    }

    @Override
    public void onPlaceClick(TouristPlace place, View sharedImageView) {
        if (place != null && isAdded()) {
            Intent intent = new Intent(requireContext(), TouristPlaceDetailsActivity.class);
            intent.putExtra("tourist_place", place);
            if (sharedImageView != null && getActivity() != null) {
                androidx.core.app.ActivityOptionsCompat options =
                        androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(
                                getActivity(), sharedImageView, "hero_image");
                startActivity(intent, options.toBundle());
            } else {
                startActivity(intent);
            }
        }
    }
}
