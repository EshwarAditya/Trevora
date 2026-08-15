package com.trevora.app.ui.proximity;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.repository.FavoriteRepository;
import com.trevora.app.proximity.ProximityPoi;

import java.util.Locale;

/**
 * Interactive 500-meter proximity suggestion dialog presented while travelling:
 * Provides 🚀 Navigate (detour), ⭐ Save (Favorites), 📤 Share, and ❌ Ignore actions.
 */
public class ProximitySuggestionDialog {

    public interface OnProximityActionListener {
        void onNavigateToPoi(ProximityPoi poi);
        void onIgnorePoi(ProximityPoi poi);
    }

    private final Context context;
    private final ProximityPoi poi;
    private final double distanceMeters;
    private final OnProximityActionListener listener;
    private AlertDialog dialog;

    public ProximitySuggestionDialog(@NonNull Context context, ProximityPoi poi, double distanceMeters, OnProximityActionListener listener) {
        this.context = context;
        this.poi = poi;
        this.distanceMeters = distanceMeters;
        this.listener = listener;
    }

    public void show() {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_proximity_suggestion, null);

        TextView tvDistanceBadge = view.findViewById(R.id.tv_prox_distance_badge);
        TextView tvEmoji = view.findViewById(R.id.tv_prox_emoji);
        TextView tvName = view.findViewById(R.id.tv_prox_name);
        TextView tvCategory = view.findViewById(R.id.tv_prox_category);
        TextView tvAddress = view.findViewById(R.id.tv_prox_address);

        Button btnNavigate = view.findViewById(R.id.btn_prox_navigate);
        Button btnSave = view.findViewById(R.id.btn_prox_save);
        Button btnShare = view.findViewById(R.id.btn_prox_share);
        Button btnIgnore = view.findViewById(R.id.btn_prox_ignore);

        tvDistanceBadge.setText(String.format(Locale.US, "📍 %d METERS AWAY!", (int) Math.round(distanceMeters)));
        tvEmoji.setText(poi.iconEmoji);
        tvName.setText(poi.name);
        tvCategory.setText(poi.category);
        tvAddress.setText("🏠 " + poi.address);

        dialog = new AlertDialog.Builder(context)
                .setView(view)
                .setCancelable(true)
                .create();

        btnNavigate.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) listener.onNavigateToPoi(poi);
        });

        btnSave.setOnClickListener(v -> {
            saveToFavorites();
            dialog.dismiss();
        });

        btnShare.setOnClickListener(v -> {
            shareLocation();
            dialog.dismiss();
        });

        btnIgnore.setOnClickListener(v -> {
            dialog.dismiss();
            if (listener != null) listener.onIgnorePoi(poi);
        });

        dialog.show();
    }

    private void saveToFavorites() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";

        FavoriteEntity fav = new FavoriteEntity(uid, poi.name, poi.latitude, poi.longitude,
                poi.category, poi.address, "Proximity suggestion saved");

        FavoriteRepository.getInstance(context).addFavorite(fav, new FavoriteRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                Toast.makeText(context, "⭐ Saved " + poi.name + " to Favorites!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(context, "Failed to save favorite", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void shareLocation() {
        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f",
                poi.latitude, poi.longitude, poi.latitude, poi.longitude);

        String text = String.format(Locale.US, "📍 NEARBY %s: %s\n🏠 Address: %s\n🗺️ OpenStreetMap: %s",
                poi.category.toUpperCase(), poi.name, poi.address, osmUrl);

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, poi.name);
        shareIntent.putExtra(Intent.EXTRA_TEXT, text);
        context.startActivity(Intent.createChooser(shareIntent, "Share Tourist Place"));
    }
}
