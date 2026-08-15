package com.trevora.app.ui.calendar;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView Adapter for 7-column Material Calendar grid cells.
 */
public class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.DayViewHolder> {

    private final Context context;
    private final List<CalendarDayModel> dayList;
    private OnDayClickListener listener;

    public interface OnDayClickListener {
        void onDayClick(CalendarDayModel dayModel);
    }

    public CalendarDayAdapter(Context context, OnDayClickListener listener) {
        this.context = context;
        this.dayList = new ArrayList<>();
        this.listener = listener;
    }

    public void setDays(List<CalendarDayModel> newDays) {
        this.dayList.clear();
        if (newDays != null) {
            this.dayList.addAll(newDays);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public DayViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_calendar_day, parent, false);
        return new DayViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull DayViewHolder holder, int position) {
        CalendarDayModel model = dayList.get(position);
        holder.bind(model);
    }

    @Override
    public int getItemCount() {
        return dayList.size();
    }

    public class DayViewHolder extends RecyclerView.ViewHolder {

        private final TextView tvDayNumber;
        private final View viewBackground;
        private final View viewTripIndicator;

        public DayViewHolder(@NonNull View itemView) {
            super(itemView);
            tvDayNumber = itemView.findViewById(R.id.tv_day_number);
            viewBackground = itemView.findViewById(R.id.view_day_background);
            viewTripIndicator = itemView.findViewById(R.id.view_trip_indicator);
        }

        public void bind(CalendarDayModel model) {
            if (model.getDayNumber() <= 0) {
                tvDayNumber.setText("");
                viewBackground.setVisibility(View.GONE);
                viewTripIndicator.setVisibility(View.INVISIBLE);
                itemView.setOnClickListener(null);
                return;
            }

            tvDayNumber.setText(String.valueOf(model.getDayNumber()));

            // Current Month vs Adjacent Month styling
            if (!model.isCurrentMonth()) {
                tvDayNumber.setTextColor(Color.parseColor("#BDBDBD"));
            } else {
                tvDayNumber.setTextColor(Color.parseColor("#212121"));
            }

            // Today's date has a highlighted circle
            if (model.isToday()) {
                viewBackground.setVisibility(View.VISIBLE);
                viewBackground.setBackground(ContextCompat.getDrawable(context, R.drawable.bg_today_circle));
                tvDayNumber.setTextColor(Color.WHITE);
                tvDayNumber.setTypeface(null, android.graphics.Typeface.BOLD);
            } else if (model.isSelected()) {
                // Selected day outline circle
                viewBackground.setVisibility(View.VISIBLE);
                viewBackground.setBackground(ContextCompat.getDrawable(context, R.drawable.bg_selected_day_circle));
                tvDayNumber.setTypeface(null, android.graphics.Typeface.BOLD);
            } else {
                viewBackground.setVisibility(View.GONE);
                tvDayNumber.setTypeface(null, android.graphics.Typeface.NORMAL);
            }

            // Green indicator below date for days containing trips
            if (model.hasTrip()) {
                viewTripIndicator.setVisibility(View.VISIBLE);
            } else {
                viewTripIndicator.setVisibility(View.INVISIBLE);
            }

            itemView.setOnClickListener(v -> {
                if (model.getDayNumber() > 0 && listener != null) {
                    // Update selection state
                    for (CalendarDayModel d : dayList) {
                        d.setSelected(d == model);
                    }
                    notifyDataSetChanged();
                    listener.onDayClick(model);
                }
            });
        }
    }
}
