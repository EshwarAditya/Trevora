package com.trevora.app.ui.packing;

import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.repository.PackingRepository;

public class AddPackingItemDialogFragment extends DialogFragment {

    private static final String ARG_TRIP_ID = "arg_trip_id";

    private String tripId;
    private String selectedCategory = PackingItemEntity.CAT_ESSENTIALS;
    private String selectedPriority = PackingItemEntity.PRIORITY_MEDIUM;

    private TextInputEditText etTitle;
    private ChipGroup chipGroupCategory, chipGroupPriority;

    public static AddPackingItemDialogFragment newInstance(String tripId) {
        AddPackingItemDialogFragment fragment = new AddPackingItemDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TRIP_ID, tripId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            tripId = getArguments().getString(ARG_TRIP_ID);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_packing_item, null);

        etTitle = view.findViewById(R.id.et_packing_title);
        chipGroupCategory = view.findViewById(R.id.chip_group_packing_category);
        chipGroupPriority = view.findViewById(R.id.chip_group_packing_priority);

        chipGroupCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_pack_clothing) selectedCategory = PackingItemEntity.CAT_CLOTHING;
                else if (id == R.id.chip_pack_electronics) selectedCategory = PackingItemEntity.CAT_ELECTRONICS;
                else if (id == R.id.chip_pack_medical) selectedCategory = PackingItemEntity.CAT_MEDICAL;
                else if (id == R.id.chip_pack_documents) selectedCategory = PackingItemEntity.CAT_DOCUMENTS;
                else if (id == R.id.chip_pack_gear) selectedCategory = PackingItemEntity.CAT_GEAR;
                else selectedCategory = PackingItemEntity.CAT_ESSENTIALS;
            }
        });

        chipGroupPriority.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_priority_high) selectedPriority = PackingItemEntity.PRIORITY_HIGH;
                else if (id == R.id.chip_priority_low) selectedPriority = PackingItemEntity.PRIORITY_LOW;
                else selectedPriority = PackingItemEntity.PRIORITY_MEDIUM;
            }
        });

        builder.setView(view);
        builder.setPositiveButton("Add Item", (dialog, which) -> saveItem());
        builder.setNegativeButton("Cancel", null);

        return builder.create();
    }

    private void saveItem() {
        if (etTitle == null || etTitle.getText() == null) return;
        String title = etTitle.getText().toString().trim();

        if (title.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter item name", Toast.LENGTH_SHORT).show();
            return;
        }

        PackingRepository.getInstance(requireContext()).addCustomItem(
                tripId, title, selectedCategory, selectedPriority, 0L, () -> {
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Item added to checklist!", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
