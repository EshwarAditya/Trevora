package com.trevora.app.ui.proximity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.NearbyAlertEntity;
import com.trevora.app.ui.tourist.TouristPlaceDetailsActivity;

import java.util.Locale;

/**
 * RecyclerView Adapter for displaying active Nearby Tourist Alerts with Material Design 3 UI.
 */
public class NearbyAlertAdapter extends ListAdapter<NearbyAlertEntity, NearbyAlertAdapter.AlertViewHolder> {

    public interface OnExploreClickListener {
        void onExplore(NearbyAlertEntity alert);
    }

    private final OnExploreClickListener exploreListener;

    public NearbyAlertAdapter(OnExploreClickListener listener) {
        super(DIFF_CALLBACK);
        this.exploreListener = listener;
    }

    private static final DiffUtil.ItemCallback<NearbyAlertEntity> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<NearbyAlertEntity>() {
                @Override
                public boolean areItemsTheSame(@NonNull NearbyAlertEntity oldItem, @NonNull NearbyAlertEntity newItem) {
                    return oldItem.id.equals(newItem.id);
                }

                @Override
                public boolean areContentsTheSame(@NonNull NearbyAlertEntity oldItem, @NonNull NearbyAlertEntity newItem) {
                    return oldItem.distanceKm == newItem.distanceKm
                            && oldItem.isActive == newItem.isActive
                            && (oldItem.placeName != null && oldItem.placeName.equals(newItem.placeName));
                }
            };

    @NonNull
    @Override
    public AlertViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_nearby_alert, parent, false);
        return new AlertViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AlertViewHolder holder, int position) {
        holder.bind(getItem(position), exploreListener);
    }

    static class AlertViewHolder extends RecyclerView.ViewHolder {

        private final ImageView ivImage;
        private final TextView tvName;
        private final TextView tvCategory;
        private final TextView tvRating;
        private final TextView tvDistance;
        private final TextView tvTravelTime;
        private final TextView tvHours;
        private final MaterialButton btnExplore;

        public AlertViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_place_image);
            tvName = itemView.findViewById(R.id.tv_place_name);
            tvCategory = itemView.findViewById(R.id.tv_place_category);
            tvRating = itemView.findViewById(R.id.tv_place_rating);
            tvDistance = itemView.findViewById(R.id.tv_place_distance);
            tvTravelTime = itemView.findViewById(R.id.tv_place_travel_time);
            tvHours = itemView.findViewById(R.id.tv_place_hours);
            btnExplore = itemView.findViewById(R.id.btn_explore);
        }

        public void bind(final NearbyAlertEntity alert, final OnExploreClickListener listener) {
            if (alert == null) return;

            Context context = itemView.getContext();
            tvName.setText(alert.placeName != null ? alert.placeName : "Tourist Destination");
            tvCategory.setText(alert.category != null ? alert.category.toUpperCase(Locale.US) : "ATTRACTION");

            tvDistance.setText(String.format(Locale.US, "📍 %.1f km away", alert.distanceKm));
            int mins = (int) Math.max(1, alert.estimatedTimeMins);
            tvTravelTime.setText(String.format(Locale.US, "⏱️ %d min drive", mins));

            if (alert.rating > 0.0) {
                tvRating.setText(String.format(Locale.US, "%.1f ⭐", alert.rating));
                tvRating.setVisibility(View.VISIBLE);
            } else {
                tvRating.setVisibility(View.GONE);
            }

            if (alert.openingHours != null && !alert.openingHours.isEmpty()) {
                tvHours.setText("🕒 Open: " + alert.openingHours);
                tvHours.setVisibility(View.VISIBLE);
            } else {
                tvHours.setVisibility(View.GONE);
            }

            String imgUrl = alert.imageUrl;
            if (imgUrl != null && !imgUrl.isEmpty()) {
                Glide.with(context)
                        .load(imgUrl)
                        .centerCrop()
                        .placeholder(android.R.drawable.ic_menu_gallery)
                        .into(ivImage);
            } else {
                ivImage.setImageResource(android.R.drawable.ic_menu_gallery);
            }

            View.OnClickListener clickListener = v -> {
                if (listener != null) {
                    listener.onExplore(alert);
                } else {
                    Intent intent = new Intent(context, TouristPlaceDetailsActivity.class);
                    intent.putExtra("EXTRA_PLACE_ID", alert.placeId);
                    intent.putExtra("EXTRA_PLACE_NAME", alert.placeName);
                    context.startActivity(intent);
                }
            };

            btnExplore.setOnClickListener(clickListener);
            itemView.setOnClickListener(clickListener);
        }
    }
}
