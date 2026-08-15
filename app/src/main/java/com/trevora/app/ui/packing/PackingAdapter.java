package com.trevora.app.ui.packing;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.PackingItemEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView Adapter for displaying Packing Checklist items with completion checkboxes,
 * strikethrough titles, category badges, priority tags, and reminder badges.
 */
public class PackingAdapter extends RecyclerView.Adapter<PackingAdapter.PackingViewHolder> {

    public interface OnPackingItemListener {
        void onItemToggle(PackingItemEntity item, boolean isCompleted);
        void onItemDelete(PackingItemEntity item);
    }

    private final Context context;
    private final List<PackingItemEntity> items = new ArrayList<>();
    private final OnPackingItemListener listener;

    public PackingAdapter(Context context, OnPackingItemListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setItems(List<PackingItemEntity> newItems) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PackingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_packing_item, parent, false);
        return new PackingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PackingViewHolder holder, int position) {
        PackingItemEntity item = items.get(position);

        holder.tvTitle.setText(item.title != null ? item.title : "Packing Item");
        holder.cbCompleted.setOnCheckedChangeListener(null);
        holder.cbCompleted.setChecked(item.isCompleted);

        // Apply Strikethrough effect when completed
        if (item.isCompleted) {
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            holder.tvTitle.setTextColor(Color.parseColor("#94A3B8"));
        } else {
            holder.tvTitle.setPaintFlags(holder.tvTitle.getPaintFlags() & (~Paint.STRIKE_THRU_TEXT_FLAG));
            holder.tvTitle.setTextColor(Color.parseColor("#0F172A"));
        }

        holder.tvCategory.setText(item.category != null ? item.category : PackingItemEntity.CAT_ESSENTIALS);

        // Priority tag styling
        String priority = item.priority != null ? item.priority.toUpperCase() : PackingItemEntity.PRIORITY_MEDIUM;
        holder.tvPriority.setText(priority);
        if (PackingItemEntity.PRIORITY_HIGH.equalsIgnoreCase(priority)) {
            holder.tvPriority.setBackgroundColor(Color.parseColor("#FEE2E2"));
            holder.tvPriority.setTextColor(Color.parseColor("#DC2626"));
        } else if (PackingItemEntity.PRIORITY_LOW.equalsIgnoreCase(priority)) {
            holder.tvPriority.setBackgroundColor(Color.parseColor("#EFF6FF"));
            holder.tvPriority.setTextColor(Color.parseColor("#2563EB"));
        } else { // MEDIUM
            holder.tvPriority.setBackgroundColor(Color.parseColor("#FEF3C7"));
            holder.tvPriority.setTextColor(Color.parseColor("#D97706"));
        }

        // Auto-suggested badge
        if (item.isAutoSuggested) {
            holder.tvAutoBadge.setVisibility(View.VISIBLE);
        } else {
            holder.tvAutoBadge.setVisibility(View.GONE);
        }

        // Reminder text
        if (item.reminderString != null && !item.reminderString.isEmpty()) {
            holder.tvReminder.setVisibility(View.VISIBLE);
            holder.tvReminder.setText("⏰ Reminder: " + item.reminderString);
        } else {
            holder.tvReminder.setVisibility(View.GONE);
        }

        // Checkbox listener
        holder.cbCompleted.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (listener != null) listener.onItemToggle(item, isChecked);
        });

        // Delete button listener
        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onItemDelete(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class PackingViewHolder extends RecyclerView.ViewHolder {
        CheckBox cbCompleted;
        TextView tvTitle, tvCategory, tvPriority, tvAutoBadge, tvReminder;
        ImageView btnDelete;

        PackingViewHolder(@NonNull View itemView) {
            super(itemView);
            cbCompleted = itemView.findViewById(R.id.cb_packing_item);
            tvTitle = itemView.findViewById(R.id.tv_packing_title);
            tvCategory = itemView.findViewById(R.id.tv_packing_category);
            tvPriority = itemView.findViewById(R.id.tv_packing_priority);
            tvAutoBadge = itemView.findViewById(R.id.tv_packing_autosuggest_badge);
            tvReminder = itemView.findViewById(R.id.tv_packing_reminder);
            btnDelete = itemView.findViewById(R.id.btn_delete_packing_item);
        }
    }
}
