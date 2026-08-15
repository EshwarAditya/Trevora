package com.trevora.app.ui.map;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.location.energy.EnergyStation;

import java.util.ArrayList;
import java.util.List;

public class EnergyStationAdapter extends RecyclerView.Adapter<EnergyStationAdapter.StationViewHolder> {

    private final Context context;
    private final List<EnergyStation> stations = new ArrayList<>();

    public EnergyStationAdapter(Context context) {
        this.context = context;
    }

    public void setStations(List<EnergyStation> newStations) {
        this.stations.clear();
        if (newStations != null) {
            this.stations.addAll(newStations);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_energy_station, parent, false);
        return new StationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull StationViewHolder holder, int position) {
        EnergyStation station = stations.get(position);

        holder.tvName.setText(station.name != null ? station.name : "Station");
        holder.tvDistance.setText("📍 " + station.distanceKm + " km away");
        holder.tvEta.setText("⏱️ ETA " + station.travelTimeMins + " mins");
        holder.tvAvailability.setText(station.availability != null ? station.availability : "Operational");

        if (station.isEVStation()) {
            holder.tvBadge.setText("⚡ EV Station");
            holder.tvBadge.setBackgroundColor(Color.parseColor("#ECFDF5"));
            holder.tvBadge.setTextColor(Color.parseColor("#059669"));
            holder.tvConnector.setText("🔌 Plug: " + (station.connectorType != null ? station.connectorType : "CCS2") + " • " + (station.address != null ? station.address : ""));
        } else {
            holder.tvBadge.setText("⛽ Fuel");
            holder.tvBadge.setBackgroundColor(Color.parseColor("#FEF3C7"));
            holder.tvBadge.setTextColor(Color.parseColor("#D97706"));
            holder.tvConnector.setText("⛽ Fuel: " + (station.connectorType != null ? station.connectorType : "Petrol/Diesel") + " • " + (station.address != null ? station.address : ""));
        }
    }

    @Override
    public int getItemCount() {
        return stations.size();
    }

    static class StationViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvBadge, tvDistance, tvEta, tvAvailability, tvConnector;

        StationViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_station_name);
            tvBadge = itemView.findViewById(R.id.tv_station_badge);
            tvDistance = itemView.findViewById(R.id.tv_station_distance);
            tvEta = itemView.findViewById(R.id.tv_station_eta);
            tvAvailability = itemView.findViewById(R.id.tv_station_availability);
            tvConnector = itemView.findViewById(R.id.tv_station_connector);
        }
    }
}
