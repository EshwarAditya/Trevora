package com.trevora.app.ui.proximity;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.NearbyAlertEntity;
import com.trevora.app.data.repository.NotificationHistoryRepository;
import com.trevora.app.ui.tourist.TouristPlaceDetailsActivity;

import java.util.Locale;

/**
 * Material Design 3 Fragment for displaying active Nearby Tourist Alerts detected during travel.
 */
public class NearbyAlertFragment extends Fragment {

    private NearbyAlertViewModel viewModel;
    private NearbyAlertAdapter adapter;

    private TextView tvActiveRadiusLabel;
    private ChipGroup chipGroupRadius;
    private RecyclerView rvAlerts;
    private LinearLayout layoutEmptyState;
    private MaterialButton btnSettings;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nearby_alerts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvActiveRadiusLabel = view.findViewById(R.id.tv_active_radius_label);
        chipGroupRadius = view.findViewById(R.id.chip_group_radius);
        rvAlerts = view.findViewById(R.id.rv_nearby_alerts);
        layoutEmptyState = view.findViewById(R.id.layout_empty_state);
        btnSettings = view.findViewById(R.id.btn_open_settings);

        viewModel = new ViewModelProvider(this).get(NearbyAlertViewModel.class);

        setupRecyclerView();
        setupRadiusFilterChips();
        setupSettingsButton();
        observeViewModel();
    }

    private void setupRecyclerView() {
        adapter = new NearbyAlertAdapter(alert -> {
            if (alert != null) {
                // Track viewed in app in Notification History
                NotificationHistoryRepository.getInstance(requireContext())
                        .markViewedInApp(alert.id);

                Intent intent = new Intent(requireContext(), TouristPlaceDetailsActivity.class);
                intent.putExtra("EXTRA_PLACE_ID", alert.placeId);
                intent.putExtra("EXTRA_PLACE_NAME", alert.placeName);
                startActivity(intent);
            }
        });

        rvAlerts.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvAlerts.setAdapter(adapter);
    }

    private void setupRadiusFilterChips() {
        double currentRadius = viewModel.getProximityRadiusKm();
        updateRadiusLabel(currentRadius);

        if (currentRadius <= 1.5) {
            chipGroupRadius.check(R.id.chip_1km);
        } else if (currentRadius <= 2.5) {
            chipGroupRadius.check(R.id.chip_2km);
        } else if (currentRadius <= 3.5) {
            chipGroupRadius.check(R.id.chip_3km);
        } else {
            chipGroupRadius.check(R.id.chip_5km);
        }

        chipGroupRadius.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;

            int checkedId = checkedIds.get(0);
            double newRadius = 3.0;

            if (checkedId == R.id.chip_1km) {
                newRadius = 1.0;
            } else if (checkedId == R.id.chip_2km) {
                newRadius = 2.0;
            } else if (checkedId == R.id.chip_3km) {
                newRadius = 3.0;
            } else if (checkedId == R.id.chip_5km) {
                newRadius = 5.0;
            }

            viewModel.setProximityRadiusKm(newRadius);
            updateRadiusLabel(newRadius);
        });
    }

    private void updateRadiusLabel(double radiusKm) {
        if (tvActiveRadiusLabel != null) {
            tvActiveRadiusLabel.setText(String.format(Locale.US, "Real-time proximity alerts within %.1f km", radiusKm));
        }
    }

    private void setupSettingsButton() {
        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), TouristAlertSettingsActivity.class);
            startActivity(intent);
        });
    }

    private void observeViewModel() {
        viewModel.getActiveAlerts().observe(getViewLifecycleOwner(), alerts -> {
            if (alerts == null || alerts.isEmpty()) {
                adapter.submitList(null);
                rvAlerts.setVisibility(View.GONE);
                layoutEmptyState.setVisibility(View.VISIBLE);
            } else {
                adapter.submitList(alerts);
                rvAlerts.setVisibility(View.VISIBLE);
                layoutEmptyState.setVisibility(View.GONE);
            }
        });
    }
}
