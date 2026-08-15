package com.trevora.app.ui.map;

import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.data.repository.VehicleRepository;
import com.trevora.app.location.energy.EnergyStation;
import com.trevora.app.location.energy.EnergyStationFinder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class VehicleSelectionBottomSheetDialog extends BottomSheetDialogFragment {

    public interface OnVehicleSelectedListener {
        void onVehicleConfirmed(VehicleEntity vehicle);
    }

    private OnVehicleSelectedListener listener;
    private Location currentLocation;

    private VehicleRepository vehicleRepository;
    private List<VehicleEntity> vehicleList = new ArrayList<>();
    private VehicleEntity selectedVehicle;

    private ChipGroup chipGroupVehicles;
    private TextView tvSpecName, tvSpecFuelBadge, tvSpecDetails, tvStationSectionTitle;
    private RecyclerView rvEnergyStations;
    private EnergyStationAdapter stationAdapter;
    private MaterialSwitch switchRememberPreferred;
    private Button btnConfirmStart;

    public static VehicleSelectionBottomSheetDialog newInstance(Location currentLocation, OnVehicleSelectedListener listener) {
        VehicleSelectionBottomSheetDialog dialog = new VehicleSelectionBottomSheetDialog();
        dialog.currentLocation = currentLocation;
        dialog.listener = listener;
        return dialog;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.dialog_vehicle_selection, container, false);

        vehicleRepository = VehicleRepository.getInstance(requireContext());

        bindViews(view);
        observeVehicles();

        return view;
    }

    private void bindViews(View view) {
        chipGroupVehicles = view.findViewById(R.id.chip_group_saved_vehicles);
        tvSpecName = view.findViewById(R.id.tv_spec_name);
        tvSpecFuelBadge = view.findViewById(R.id.tv_spec_fuel_badge);
        tvSpecDetails = view.findViewById(R.id.tv_spec_details);
        tvStationSectionTitle = view.findViewById(R.id.tv_station_section_title);

        rvEnergyStations = view.findViewById(R.id.rv_energy_stations);
        rvEnergyStations.setLayoutManager(new LinearLayoutManager(requireContext()));
        stationAdapter = new EnergyStationAdapter(requireContext());
        rvEnergyStations.setAdapter(stationAdapter);

        switchRememberPreferred = view.findViewById(R.id.switch_remember_preferred);
        btnConfirmStart = view.findViewById(R.id.btn_confirm_start_navigation);

        Button btnAddCustom = view.findViewById(R.id.btn_add_custom_vehicle);
        btnAddCustom.setOnClickListener(v -> {
            AddVehicleDialogFragment fragment = AddVehicleDialogFragment.newInstance();
            fragment.show(getChildFragmentManager(), "add_custom_vehicle");
        });

        btnConfirmStart.setOnClickListener(v -> {
            if (selectedVehicle == null) {
                Toast.makeText(requireContext(), "Please select a vehicle", Toast.LENGTH_SHORT).show();
                return;
            }

            if (switchRememberPreferred.isChecked()) {
                vehicleRepository.setPreferredVehicle(selectedVehicle.id, null);
            }

            if (listener != null) {
                listener.onVehicleConfirmed(selectedVehicle);
            }
            dismiss();
        });
    }

    private void observeVehicles() {
        vehicleRepository.getAllVehiclesLiveData().observe(getViewLifecycleOwner(), vehicles -> {
            if (vehicles != null && !vehicles.isEmpty()) {
                vehicleList = vehicles;
                populateVehicleChips();
            } else {
                vehicleRepository.ensureDefaultVehiclesExist(new VehicleRepository.VehicleCallback() {
                    @Override
                    public void onSuccess(List<VehicleEntity> list) {
                        vehicleList = list;
                        populateVehicleChips();
                    }

                    @Override
                    public void onError(Exception e) {}
                });
            }
        });
    }

    private void populateVehicleChips() {
        chipGroupVehicles.removeAllViews();
        if (vehicleList.isEmpty()) return;

        VehicleEntity preferred = null;
        for (int i = 0; i < vehicleList.size(); i++) {
            VehicleEntity v = vehicleList.get(i);
            Chip chip = new Chip(requireContext());
            chip.setId(View.generateViewId());

            String emoji = getVehicleEmoji(v.vehicleType);
            chip.setText(emoji + " " + (v.name != null ? v.name : v.vehicleType));

            chip.setCheckable(true);
            chip.setClickable(true);

            final VehicleEntity currentVehicle = v;
            chip.setOnClickListener(view -> selectVehicle(currentVehicle));

            chipGroupVehicles.addView(chip);

            if (v.isPreferred && preferred == null) {
                preferred = v;
                chip.setChecked(true);
            }
        }

        if (preferred == null && !vehicleList.isEmpty()) {
            preferred = vehicleList.get(0);
            if (chipGroupVehicles.getChildCount() > 0) {
                ((Chip) chipGroupVehicles.getChildAt(0)).setChecked(true);
            }
        }

        selectVehicle(preferred);
    }

    private void selectVehicle(VehicleEntity vehicle) {
        if (vehicle == null) return;
        selectedVehicle = vehicle;

        tvSpecName.setText(vehicle.name != null ? vehicle.name : vehicle.vehicleType);

        if (vehicle.isElectric()) {
            tvSpecFuelBadge.setText("⚡ Electric");
            tvSpecFuelBadge.setTextColor(requireContext().getColor(android.R.color.holo_green_dark));
            tvSpecDetails.setText(String.format(Locale.US,
                    "Battery: %.1f kWh • Mileage: %.1f km/kWh • Plug: %s",
                    vehicle.batteryCapacityKwh, vehicle.mileage,
                    vehicle.chargingConnector != null ? vehicle.chargingConnector : "CCS2"));

            tvStationSectionTitle.setText("⚡ Nearby EV Charging Stations");
        } else {
            tvSpecFuelBadge.setText("⛽ " + (vehicle.fuelType != null ? vehicle.fuelType : "Fuel"));
            tvSpecFuelBadge.setTextColor(requireContext().getColor(android.R.color.holo_orange_dark));
            tvSpecDetails.setText(String.format(Locale.US,
                    "Tank: %.1f L • Mileage: %.1f km/L • Fuel: %s",
                    vehicle.fuelTankCapacityLiters, vehicle.mileage,
                    vehicle.fuelType != null ? vehicle.fuelType : "Petrol"));

            tvStationSectionTitle.setText("⛽ Nearby Petrol Pumps");
        }

        btnConfirmStart.setText("🚀 Start Navigation with " + (vehicle.name != null ? vehicle.name : "Vehicle"));

        // Fetch nearby stations via EnergyStationFinder
        List<EnergyStation> stations = EnergyStationFinder.findNearbyStations(currentLocation, vehicle);
        stationAdapter.setStations(stations);
    }

    private String getVehicleEmoji(String type) {
        if (type == null) return "🚗";
        switch (type) {
            case VehicleEntity.TYPE_EV_CAR: return "⚡🚗";
            case VehicleEntity.TYPE_MOTORCYCLE: return "🏍️";
            case VehicleEntity.TYPE_EV_BIKE: return "⚡🛵";
            case VehicleEntity.TYPE_BUS: return "🚌";
            case VehicleEntity.TYPE_TRAIN: return "🚆";
            case VehicleEntity.TYPE_BICYCLE: return "🚲";
            case VehicleEntity.TYPE_WALKING: return "🚶";
            default: return "🚗";
        }
    }
}
