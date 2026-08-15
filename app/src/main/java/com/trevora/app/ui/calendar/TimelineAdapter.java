package com.trevora.app.ui.calendar;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.TimelineEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Modern vertical Material RecyclerView Adapter for rendering Smart Trip Timeline items.
 * Displays Time, Icon, Title, Description, Location Address, Speed, and Weather info.
 */
public class TimelineAdapter extends RecyclerView.Adapter<TimelineAdapter.TimelineViewHolder> {

    private final Context context;
    private final List<TimelineEntity> items = new ArrayList<>();

    public TimelineAdapter(Context context) {
        this.context = context;
    }

    public void setTimelineEntities(List<TimelineEntity> newEntities) {
        this.items.clear();
        if (newEntities != null) {
            this.items.addAll(newEntities);
        }
        notifyDataSetChanged();
    }

    public void setItems(List<TimelineItem> fallbackItems) {
        this.items.clear();
        if (fallbackItems != null) {
            for (TimelineItem oldItem : fallbackItems) {
                TimelineEntity entity = new TimelineEntity();
                entity.title = oldItem.getTitle();
                entity.description = oldItem.getDescription();
                entity.timeString = oldItem.getTime();
                entity.eventType = mapOldTypeToEventType(oldItem.getType());
                entity.address = "Location check-in";
                this.items.add(entity);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TimelineViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_timeline, parent, false);
        return new TimelineViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TimelineViewHolder holder, int position) {
        TimelineEntity item = items.get(position);

        holder.tvTitle.setText(item.title != null ? item.title : "Timeline Milestone");
        holder.tvTime.setText(item.timeString != null ? item.timeString : TimelineEntity.formatTimeString(item.timestampMs));
        holder.tvDescription.setText(item.description != null && !item.description.isEmpty()
                ? item.description
                : "Milestone recorded during travel.");

        // Location Address display
        String locStr = item.address != null && !item.address.isEmpty()
                ? "📍 " + item.address
                : String.format(Locale.US, "📍 %.4f, %.4f", item.latitude, item.longitude);
        holder.tvLocation.setText(locStr);

        // Speed display
        if (item.speed > 0) {
            holder.tvSpeed.setVisibility(View.VISIBLE);
            holder.tvSpeed.setText(String.format(Locale.US, "⚡ %.1f km/h", item.speed));
        } else {
            holder.tvSpeed.setVisibility(View.GONE);
        }

        // Weather display
        if (item.weather != null && !item.weather.isEmpty()) {
            holder.tvWeather.setVisibility(View.VISIBLE);
            holder.tvWeather.setText("☀️ " + item.weather);
        } else {
            holder.tvWeather.setVisibility(View.GONE);
        }

        // Event type icon dot mapping
        String eventType = item.eventType != null ? item.eventType.toUpperCase(Locale.US) : "";
        if (TimelineEntity.TYPE_TRIP_STARTED.equals(eventType) || "START".equals(eventType)) {
            holder.tvDot.setText("🚀");
        } else if (TimelineEntity.TYPE_TRIP_PAUSED.equals(eventType) || "PAUSE".equals(eventType)) {
            holder.tvDot.setText("⏸️");
        } else if (TimelineEntity.TYPE_TRIP_RESUMED.equals(eventType) || "RESUME".equals(eventType)) {
            holder.tvDot.setText("▶️");
        } else if (TimelineEntity.TYPE_TRIP_ENDED.equals(eventType) || "END".equals(eventType)) {
            holder.tvDot.setText("🏁");
        } else if (TimelineEntity.TYPE_ARRIVAL_PLACE.equals(eventType) || "CHECKPOINT".equals(eventType)) {
            holder.tvDot.setText("🏰");
        } else if (TimelineEntity.TYPE_PHOTO_CAPTURED.equals(eventType) || "PHOTO".equals(eventType)) {
            holder.tvDot.setText("📸");
        } else if (TimelineEntity.TYPE_NOTE_ADDED.equals(eventType) || "NOTE".equals(eventType)) {
            holder.tvDot.setText("📝");
        } else if (TimelineEntity.TYPE_EXPENSE_ADDED.equals(eventType) || "EXPENSE".equals(eventType)) {
            holder.tvDot.setText("💰");
        } else {
            holder.tvDot.setText("📌");
        }

        // Connective timeline vertical lines
        holder.lineTop.setVisibility(position == 0 ? View.INVISIBLE : View.VISIBLE);
        holder.lineBottom.setVisibility(position == getItemCount() - 1 ? View.INVISIBLE : View.VISIBLE);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String mapOldTypeToEventType(String type) {
        if (type == null) return TimelineEntity.TYPE_NOTE_ADDED;
        switch (type.toUpperCase(Locale.US)) {
            case "START": return TimelineEntity.TYPE_TRIP_STARTED;
            case "PAUSE": return TimelineEntity.TYPE_TRIP_PAUSED;
            case "RESUME": return TimelineEntity.TYPE_TRIP_RESUMED;
            case "END": return TimelineEntity.TYPE_TRIP_ENDED;
            case "PHOTO": return TimelineEntity.TYPE_PHOTO_CAPTURED;
            case "NOTE": return TimelineEntity.TYPE_NOTE_ADDED;
            case "EXPENSE": return TimelineEntity.TYPE_EXPENSE_ADDED;
            case "CHECKPOINT":
            default: return TimelineEntity.TYPE_ARRIVAL_PLACE;
        }
    }

    static class TimelineViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvTime, tvDescription, tvDot, tvLocation, tvSpeed, tvWeather;
        View lineTop, lineBottom;

        TimelineViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_timeline_title);
            tvTime = itemView.findViewById(R.id.tv_timeline_time);
            tvDescription = itemView.findViewById(R.id.tv_timeline_description);
            tvDot = itemView.findViewById(R.id.tv_timeline_dot);
            tvLocation = itemView.findViewById(R.id.tv_timeline_location);
            tvSpeed = itemView.findViewById(R.id.tv_timeline_speed);
            tvWeather = itemView.findViewById(R.id.tv_timeline_weather);
            lineTop = itemView.findViewById(R.id.line_top);
            lineBottom = itemView.findViewById(R.id.line_bottom);
        }
    }
}
