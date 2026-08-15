package com.trevora.app.ui.favorite;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.FavoriteEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Adapter for rendering Favorite Places in RecyclerView with search, filtering, and sorting.
 */
public class FavoriteAdapter extends RecyclerView.Adapter<FavoriteAdapter.FavoriteViewHolder> {

    public interface OnFavoriteActionListener {
        void onMapClick(FavoriteEntity favorite);
        void onNavigateClick(FavoriteEntity favorite);
        void onShareClick(FavoriteEntity favorite);
        void onDeleteClick(FavoriteEntity favorite);
    }

    private final Context context;
    private final List<FavoriteEntity> allItems = new ArrayList<>();
    private final List<FavoriteEntity> displayedItems = new ArrayList<>();
    private OnFavoriteActionListener listener;

    public FavoriteAdapter(Context context) {
        this.context = context;
    }

    public void setListener(OnFavoriteActionListener listener) {
        this.listener = listener;
    }

    public void setFavorites(List<FavoriteEntity> newFavorites) {
        this.allItems.clear();
        if (newFavorites != null) {
            this.allItems.addAll(newFavorites);
        }
        applyFilterAndSort("", "All", "Date Added");
    }

    public void applyFilterAndSort(String query, String categoryFilter, String sortBy) {
        displayedItems.clear();
        String q = query != null ? query.trim().toLowerCase() : "";

        for (FavoriteEntity item : allItems) {
            boolean matchesSearch = q.isEmpty() ||
                    (item.name != null && item.name.toLowerCase().contains(q)) ||
                    (item.address != null && item.address.toLowerCase().contains(q));

            boolean matchesCategory = "All".equalsIgnoreCase(categoryFilter) ||
                    (item.category != null && item.category.equalsIgnoreCase(categoryFilter));

            if (matchesSearch && matchesCategory) {
                displayedItems.add(item);
            }
        }

        if ("Name A-Z".equalsIgnoreCase(sortBy)) {
            Collections.sort(displayedItems, (o1, o2) ->
                    (o1.name != null ? o1.name : "").compareToIgnoreCase(o2.name != null ? o2.name : ""));
        } else {
            // Default: Date Added (Newest first)
            Collections.sort(displayedItems, (o1, o2) -> Long.compare(o2.dateAddedMs, o1.dateAddedMs));
        }

        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public FavoriteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_favorite_place, parent, false);
        return new FavoriteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull FavoriteViewHolder holder, int position) {
        FavoriteEntity item = displayedItems.get(position);

        holder.tvName.setText(item.name != null ? item.name : "Favorite Place");
        holder.tvCategory.setText(getCategoryBadge(item.category));
        holder.tvAddress.setText(item.address != null && !item.address.isEmpty() ? item.address : "Location details saved");

        if (item.notes != null && !item.notes.isEmpty()) {
            holder.tvNotes.setVisibility(View.VISIBLE);
            holder.tvNotes.setText("Notes: " + item.notes);
        } else {
            holder.tvNotes.setVisibility(View.GONE);
        }

        holder.tvDate.setText("Added: " + (item.dateAddedString != null ? item.dateAddedString : "Saved"));

        holder.btnMap.setOnClickListener(v -> {
            if (listener != null) listener.onMapClick(item);
        });

        holder.btnNavigate.setOnClickListener(v -> {
            if (listener != null) listener.onNavigateClick(item);
        });

        holder.btnShare.setOnClickListener(v -> {
            if (listener != null) listener.onShareClick(item);
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onDeleteClick(item);
        });
    }

    private String getCategoryBadge(String category) {
        if (category == null) return "📍 Custom Locations";
        switch (category) {
            case FavoriteEntity.CATEGORY_TOURIST: return "🏛️ Tourist Places";
            case FavoriteEntity.CATEGORY_HOTEL: return "🏨 Hotels";
            case FavoriteEntity.CATEGORY_RESTAURANT: return "🍽️ Restaurants";
            case FavoriteEntity.CATEGORY_HOSPITAL: return "🏥 Hospitals";
            case FavoriteEntity.CATEGORY_MEDICAL: return "💊 Medical Shops";
            case FavoriteEntity.CATEGORY_FUEL: return "⛽ Fuel Stations";
            case FavoriteEntity.CATEGORY_EV: return "⚡ EV Charging Stations";
            default: return "📍 " + category;
        }
    }

    @Override
    public int getItemCount() {
        return displayedItems.size();
    }

    static class FavoriteViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvCategory, tvAddress, tvNotes, tvDate;
        Button btnMap, btnNavigate, btnShare;
        ImageButton btnDelete;

        public FavoriteViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_fav_name);
            tvCategory = itemView.findViewById(R.id.tv_fav_category);
            tvAddress = itemView.findViewById(R.id.tv_fav_address);
            tvNotes = itemView.findViewById(R.id.tv_fav_notes);
            tvDate = itemView.findViewById(R.id.tv_fav_date);
            btnMap = itemView.findViewById(R.id.btn_fav_map);
            btnNavigate = itemView.findViewById(R.id.btn_fav_navigate);
            btnShare = itemView.findViewById(R.id.btn_fav_share);
            btnDelete = itemView.findViewById(R.id.btn_fav_delete);
        }
    }
}
