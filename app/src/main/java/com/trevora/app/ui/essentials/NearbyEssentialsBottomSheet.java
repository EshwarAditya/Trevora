package com.trevora.app.ui.essentials;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.chip.Chip;
import com.trevora.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Bottom Sheet DialogFragment providing 12 essential travel categories
 * (Hotels, Restaurants, Hospitals, Medical Shops, Fuel, EV Stations, ATMs, Police,
 * Bus Stops, Railway Stations, Parking, Public Toilets) and distance radius filters.
 */
public class NearbyEssentialsBottomSheet extends BottomSheetDialogFragment {

    public interface OnCategorySelectedListener {
        void onCategorySelected(String categoryKey, String displayName, int radiusMeters);
    }

    private OnCategorySelectedListener listener;
    private int selectedRadiusMeters = 5000;

    public static NearbyEssentialsBottomSheet newInstance() {
        return new NearbyEssentialsBottomSheet();
    }

    public void setListener(OnCategorySelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.dialog_nearby_essentials, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvDistanceLabel = view.findViewById(R.id.tv_distance_label);
        Chip chip1k = view.findViewById(R.id.chip_dist_1km);
        Chip chip3k = view.findViewById(R.id.chip_dist_3km);
        Chip chip5k = view.findViewById(R.id.chip_dist_5km);
        Chip chip10k = view.findViewById(R.id.chip_dist_10km);

        if (chip1k != null) chip1k.setOnClickListener(v -> { selectedRadiusMeters = 1000; tvDistanceLabel.setText("Within 1 km"); });
        if (chip3k != null) chip3k.setOnClickListener(v -> { selectedRadiusMeters = 3000; tvDistanceLabel.setText("Within 3 km"); });
        if (chip5k != null) chip5k.setOnClickListener(v -> { selectedRadiusMeters = 5000; tvDistanceLabel.setText("Within 5 km"); });
        if (chip10k != null) chip10k.setOnClickListener(v -> { selectedRadiusMeters = 10000; tvDistanceLabel.setText("Within 10 km"); });

        RecyclerView rvCategories = view.findViewById(R.id.rv_essential_categories);
        rvCategories.setLayoutManager(new GridLayoutManager(getContext(), 3));

        List<CategoryItem> categories = get12EssentialCategories();
        CategoryAdapter adapter = new CategoryAdapter(categories, item -> {
            if (listener != null) {
                listener.onCategorySelected(item.key, item.displayName, selectedRadiusMeters);
            }
            dismiss();
        });
        rvCategories.setAdapter(adapter);
    }

    private List<CategoryItem> get12EssentialCategories() {
        List<CategoryItem> list = new ArrayList<>();
        list.add(new CategoryItem("hotel", "Hotels", "🏨"));
        list.add(new CategoryItem("restaurant", "Restaurants", "🍽️"));
        list.add(new CategoryItem("hospital", "Hospitals", "🏥"));
        list.add(new CategoryItem("pharmacy", "Medical Shops", "💊"));
        list.add(new CategoryItem("fuel", "Fuel Stations", "⛽"));
        list.add(new CategoryItem("ev", "EV Stations", "⚡"));
        list.add(new CategoryItem("atm", "ATMs", "🏧"));
        list.add(new CategoryItem("police", "Police Stations", "🚓"));
        list.add(new CategoryItem("bus_stop", "Bus Stops", "🚌"));
        list.add(new CategoryItem("railway", "Railway", "🚆"));
        list.add(new CategoryItem("parking", "Parking", "🅿️"));
        list.add(new CategoryItem("toilets", "Public Toilets", "🚻"));
        return list;
    }

    private static class CategoryItem {
        String key;
        String displayName;
        String icon;

        CategoryItem(String key, String displayName, String icon) {
            this.key = key;
            this.displayName = displayName;
            this.icon = icon;
        }
    }

    private static class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {

        interface OnItemClick {
            void onClick(CategoryItem item);
        }

        private final List<CategoryItem> items;
        private final OnItemClick clickListener;

        CategoryAdapter(List<CategoryItem> items, OnItemClick clickListener) {
            this.items = items;
            this.clickListener = clickListener;
        }

        @NonNull
        @Override
        public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_essential_category, parent, false);
            return new CategoryViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
            CategoryItem item = items.get(position);
            holder.tvIcon.setText(item.icon);
            holder.tvTitle.setText(item.displayName);

            holder.itemView.setOnClickListener(v -> {
                if (clickListener != null) clickListener.onClick(item);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class CategoryViewHolder extends RecyclerView.ViewHolder {
            TextView tvIcon, tvTitle;
            CategoryViewHolder(@NonNull View itemView) {
                super(itemView);
                tvIcon = itemView.findViewById(R.id.tv_cat_icon);
                tvTitle = itemView.findViewById(R.id.tv_cat_title);
            }
        }
    }
}
