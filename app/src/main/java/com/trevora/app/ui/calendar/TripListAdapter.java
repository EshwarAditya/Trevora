package com.trevora.app.ui.calendar;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying trips for a selected day in Travel Calendar.
 */
public class TripListAdapter extends RecyclerView.Adapter<TripListAdapter.TripViewHolder> {

    private final Context context;
    private final List<TripEntity> tripList;
    private final OnTripClickListener listener;

    public interface OnTripClickListener {
        void onTripClick(TripEntity trip);
        void onFavoriteToggle(TripEntity trip, boolean newFavoriteState);
    }

    public TripListAdapter(Context context, OnTripClickListener listener) {
        this.context = context;
        this.tripList = new ArrayList<>();
        this.listener = listener;
    }

    public void setTrips(List<TripEntity> newTrips) {
        this.tripList.clear();
        if (newTrips != null) {
            this.tripList.addAll(newTrips);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TripViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_calendar_trip, parent, false);
        return new TripViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TripViewHolder holder, int position) {
        TripEntity trip = tripList.get(position);
        holder.bind(trip);
    }

    @Override
    public int getItemCount() {
        return tripList.size();
    }

    public class TripViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvTitle;
        private final TextView tvDate;
        private final TextView tvDestination;
        private final TextView tvTimes;
        private final TextView tvDescription;
        private final TextView tvDistance;
        private final TextView tvDuration;
        private final TextView tvWeather;
        private final com.google.android.material.imageview.ShapeableImageView ivPhoto;
        private final ImageButton btnFavoriteToggle;

        public TripViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_trip_title);
            tvDate = itemView.findViewById(R.id.tv_trip_date);
            tvDestination = itemView.findViewById(R.id.tv_trip_destination);
            tvTimes = itemView.findViewById(R.id.tv_trip_times);
            tvDescription = itemView.findViewById(R.id.tv_trip_description);
            tvDistance = itemView.findViewById(R.id.tv_trip_distance);
            tvDuration = itemView.findViewById(R.id.tv_trip_duration);
            tvWeather = itemView.findViewById(R.id.tv_trip_weather);
            ivPhoto = itemView.findViewById(R.id.iv_trip_photo);
            btnFavoriteToggle = itemView.findViewById(R.id.btn_favorite_toggle);
        }

        public void bind(TripEntity trip) {
            String name = (trip.title != null && !trip.title.trim().isEmpty()) ? trip.title : (trip.destination != null ? trip.destination : "Trip Record");
            tvTitle.setText(name);

            if (tvDate != null) {
                tvDate.setText(trip.dateString != null ? trip.dateString : "");
            }

            String dest = trip.destination != null ? trip.destination : "Custom Route";
            tvDestination.setText("Destination: " + dest);

            // Format start time & end time
            java.text.SimpleDateFormat timeFormat = new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US);
            String startTime = trip.startDateMs > 0 ? timeFormat.format(new java.util.Date(trip.startDateMs)) : "10:00 AM";
            String endTime = trip.endDateMs > 0 ? timeFormat.format(new java.util.Date(trip.endDateMs)) : "11:30 AM";
            tvTimes.setText("🕒 " + startTime + " - " + endTime);

            // Format short description
            String desc = (trip.description != null && !trip.description.trim().isEmpty())
                    ? trip.description : ((trip.notes != null && !trip.notes.trim().isEmpty()) ? trip.notes : "Recorded travel entry");
            tvDescription.setText(desc);

            tvDistance.setText(String.format(java.util.Locale.US, "📏 %.2f km", trip.distanceKm));

            // Format duration
            long totalMins = (trip.durationMs / 1000) / 60;
            if (totalMins >= 60) {
                long hrs = totalMins / 60;
                long rMins = totalMins % 60;
                tvDuration.setText(String.format(java.util.Locale.US, "⏱️ %dh %dm", hrs, rMins));
            } else {
                tvDuration.setText(String.format(java.util.Locale.US, "⏱️ %dm", Math.max(1, totalMins)));
            }

            tvWeather.setText(trip.weather != null ? "☀️ " + trip.weather : "☀️ 26°C");

            // Load trip photo if available
            String photoUrl = null;
            if (trip.photosJson != null && !trip.photosJson.isEmpty() && !trip.photosJson.equals("[]")) {
                try {
                    org.json.JSONArray arr = new org.json.JSONArray(trip.photosJson);
                    if (arr.length() > 0) photoUrl = arr.getString(0);
                } catch (Exception ignored) {}
            }

            if (photoUrl != null && !photoUrl.isEmpty() && ivPhoto != null) {
                ivPhoto.setVisibility(View.VISIBLE);
                com.bumptech.glide.Glide.with(context)
                        .load(photoUrl)
                        .centerCrop()
                        .placeholder(R.drawable.ic_place)
                        .into(ivPhoto);
            } else if (ivPhoto != null) {
                ivPhoto.setVisibility(View.GONE);
            }

            if (trip.isFavorite) {
                btnFavoriteToggle.setImageResource(R.drawable.ic_star_filled);
            } else {
                btnFavoriteToggle.setImageResource(R.drawable.ic_star_outline);
            }

            btnFavoriteToggle.setOnClickListener(v -> {
                boolean newState = !trip.isFavorite;
                trip.isFavorite = newState;
                notifyItemChanged(getAdapterPosition());
                if (listener != null) {
                    listener.onFavoriteToggle(trip, newState);
                }
            });

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onTripClick(trip);
                }
            });
        }
    }
}
