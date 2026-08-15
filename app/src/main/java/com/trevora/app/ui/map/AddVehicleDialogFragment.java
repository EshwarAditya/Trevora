package com.trevora.app.ui.map;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.data.repository.VehicleRepository;

public class AddVehicleDialogFragment extends DialogFragment {

    private TextInputEditText etName, etMileage, etCapacity;
    private ChipGroup chipGroupCategory, chipGroupFuel;
    private CheckBox cbSetPreferred;

    private String selectedType = VehicleEntity.TYPE_CAR;
    private String selectedFuel = VehicleEntity.FUEL_PETROL;

    public static AddVehicleDialogFragment newInstance() {
        return new AddVehicleDialogFragment();
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_vehicle, null);

        etName = view.findViewById(R.id.et_vehicle_name);
        etMileage = view.findViewById(R.id.et_vehicle_mileage);
        etCapacity = view.findViewById(R.id.et_vehicle_capacity);

        chipGroupCategory = view.findViewById(R.id.chip_group_vehicle_type);
        chipGroupFuel = view.findViewById(R.id.chip_group_fuel_type);
        cbSetPreferred = view.findViewById(R.id.cb_set_preferred);

        chipGroupCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_type_ev_car) {
                    selectedType = VehicleEntity.TYPE_EV_CAR;
                    selectedFuel = VehicleEntity.FUEL_ELECTRIC;
                } else if (id == R.id.chip_type_motorcycle) {
                    selectedType = VehicleEntity.TYPE_MOTORCYCLE;
                } else if (id == R.id.chip_type_ev_bike) {
                    selectedType = VehicleEntity.TYPE_EV_BIKE;
                    selectedFuel = VehicleEntity.FUEL_ELECTRIC;
                } else if (id == R.id.chip_type_bus) {
                    selectedType = VehicleEntity.TYPE_BUS;
                } else if (id == R.id.chip_type_train) {
                    selectedType = VehicleEntity.TYPE_TRAIN;
                    selectedFuel = VehicleEntity.FUEL_NONE;
                } else if (id == R.id.chip_type_bicycle) {
                    selectedType = VehicleEntity.TYPE_BICYCLE;
                    selectedFuel = VehicleEntity.FUEL_NONE;
                } else if (id == R.id.chip_type_walking) {
                    selectedType = VehicleEntity.TYPE_WALKING;
                    selectedFuel = VehicleEntity.FUEL_NONE;
                } else {
                    selectedType = VehicleEntity.TYPE_CAR;
                }
            }
        });

        chipGroupFuel.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_fuel_diesel) selectedFuel = VehicleEntity.FUEL_DIESEL;
                else if (id == R.id.chip_fuel_electric) selectedFuel = VehicleEntity.FUEL_ELECTRIC;
                else if (id == R.id.chip_fuel_hybrid) selectedFuel = VehicleEntity.FUEL_HYBRID;
                else selectedFuel = VehicleEntity.FUEL_PETROL;
            }
        });

        builder.setView(view);
        builder.setPositiveButton("Save Vehicle", (dialog, which) -> saveVehicle());
        builder.setNegativeButton("Cancel", null);

        return builder.create();
    }

    private void saveVehicle() {
        if (etName == null || etName.getText() == null) return;
        String name = etName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter vehicle name", Toast.LENGTH_SHORT).show();
            return;
        }

        double mileage = 15.0;
        try {
            if (etMileage != null && etMileage.getText() != null) {
                mileage = Double.parseDouble(etMileage.getText().toString().trim());
            }
        } catch (Exception ignored) {}

        double cap = 45.0;
        try {
            if (etCapacity != null && etCapacity.getText() != null) {
                cap = Double.parseDouble(etCapacity.getText().toString().trim());
            }
        } catch (Exception ignored) {}

        double bat = VehicleEntity.FUEL_ELECTRIC.equalsIgnoreCase(selectedFuel) ? cap : 0.0;
        double tank = VehicleEntity.FUEL_ELECTRIC.equalsIgnoreCase(selectedFuel) ? 0.0 : cap;
        String connector = VehicleEntity.FUEL_ELECTRIC.equalsIgnoreCase(selectedFuel) ? VehicleEntity.CONNECTOR_CCS2 : "";

        boolean isPref = cbSetPreferred != null && cbSetPreferred.isChecked();

        VehicleRepository.getInstance(requireContext()).addCustomVehicle(
                name, selectedType, selectedFuel, mileage, bat, tank, connector, isPref, () -> {
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Vehicle saved successfully!", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
