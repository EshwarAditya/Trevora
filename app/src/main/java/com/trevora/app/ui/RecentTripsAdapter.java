package com.trevora.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RecentTripsAdapter extends RecyclerView.Adapter<RecentTripsAdapter.TripViewHolder> {

    public interface OnTripCardClickListener {
        void onTripClick(TripEntity trip);
    }

    private final Context context;
    private final List<TripEntity> trips = new ArrayList<>();
    private final OnTripCardClickListener listener;

    public RecentTripsAdapter(Context context, OnTripCardClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setTrips(List<TripEntity> newTrips) {
        this.trips.clear();
        if (newTrips != null) {
            this.trips.addAll(newTrips);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TripViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_recent_trip_card, parent, false);
        return new TripViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TripViewHolder holder, int position) {
        TripEntity trip = trips.get(position);
        holder.tvTitle.setText(trip.title != null ? trip.title : "Recorded Trip");
        holder.tvDate.setText(trip.dateString != null ? trip.dateString : "Today");

        long seconds = trip.durationMs / 1000;
        long mins = seconds / 60;
        holder.tvStats.setText(String.format(Locale.US, "%.1f km • %d mins", trip.distanceKm, mins));

        String photoUrl = getFirstPhotoUrl(trip.photosJson);
        if (photoUrl != null && !photoUrl.isEmpty()) {
            Glide.with(context)
                    .load(photoUrl)
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .skipMemoryCache(false)
                    .placeholder(R.drawable.ic_calendar)
                    .error(R.drawable.ic_calendar)
                    .centerCrop()
                    .into(holder.ivThumb);
        } else {
            holder.ivThumb.setImageResource(R.drawable.ic_calendar);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onTripClick(trip);
        });
    }

    @Override
    public int getItemCount() {
        return trips.size();
    }

    private String getFirstPhotoUrl(String photosJson) {
        if (photosJson == null || photosJson.isEmpty()) return null;
        try {
            JSONArray arr = new JSONArray(photosJson);
            if (arr.length() > 0) return arr.getString(0);
        } catch (Exception ignored) {}
        return null;
    }

    static class TripViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvTitle, tvDate, tvStats;

        TripViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.iv_trip_thumb);
            tvTitle = itemView.findViewById(R.id.tv_trip_title);
            tvDate = itemView.findViewById(R.id.tv_trip_date_badge);
            tvStats = itemView.findViewById(R.id.tv_trip_stats);
        }
    }
}
