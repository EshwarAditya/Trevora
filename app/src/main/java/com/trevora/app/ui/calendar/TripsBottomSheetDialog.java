package com.trevora.app.ui.calendar;

import android.content.Context;
import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TripsBottomSheetDialog extends BottomSheetDialog implements TripListAdapter.OnTripClickListener {

    private final Context context;
    private final String dateString;
    private final List<TripEntity> tripList;
    private final OnTripSelectedListener listener;

    public interface OnTripSelectedListener {
        void onTripSelected(TripEntity trip);
    }

    public TripsBottomSheetDialog(@NonNull Context context, String dateString, List<TripEntity> trips, OnTripSelectedListener listener) {
        super(context);
        this.context = context;
        this.dateString = dateString;
        this.tripList = trips;
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_trips_bottom_sheet);

        TextView tvTitle = findViewById(R.id.tv_sheet_date_title);
        RecyclerView rvTrips = findViewById(R.id.rv_bottom_sheet_trips);

        if (tvTitle != null) {
            try {
                SimpleDateFormat parseFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                Date date = parseFormat.parse(dateString);
                SimpleDateFormat displayFormat = new SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.US);
                if (date != null) {
                    tvTitle.setText("Trips on " + displayFormat.format(date));
                } else {
                    tvTitle.setText("Trips on " + dateString);
                }
            } catch (Exception e) {
                tvTitle.setText("Trips on " + dateString);
            }
        }

        if (rvTrips != null) {
            rvTrips.setLayoutManager(new LinearLayoutManager(context));
            TripListAdapter adapter = new TripListAdapter(context, this);
            adapter.setTrips(tripList);
            rvTrips.setAdapter(adapter);
        }
    }

    @Override
    public void onTripClick(TripEntity trip) {
        dismiss();
        if (listener != null) {
            listener.onTripSelected(trip);
        }
    }

    @Override
    public void onFavoriteToggle(TripEntity trip, boolean newFavoriteState) {
        // Toggle handled via adapter / repository
    }
}
