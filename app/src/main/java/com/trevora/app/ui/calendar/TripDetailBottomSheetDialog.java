package com.trevora.app.ui.calendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.firebase.StorageManager;
import com.trevora.app.trip.TripRepository;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TripDetailBottomSheetDialog extends Dialog implements PhotoAdapter.OnPhotoClickListener {

    private final TripEntity trip;
    private final Context context;
    private MapView mapDetailView;

    private TextView tvTitle;
    private TextView tvHeaderTitle;
    private TextView tvDescription;

    private RecyclerView rvPhotos;
    private TextView tvNoPhotos;
    private PhotoAdapter photoAdapter;

    private OnTripActionListener actionListener;

    public interface OnTripActionListener {
        void onTripUpdated();
        void onTripDeleted();
    }

    public TripDetailBottomSheetDialog(@NonNull Context context, TripEntity trip) {
        super(context, android.R.style.Theme_Light_NoTitleBar_Fullscreen);
        this.context = context;
        this.trip = trip;
    }

    public void setOnTripActionListener(OnTripActionListener listener) {
        this.actionListener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);

        Configuration.getInstance().load(
                context.getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(context.getPackageName());

        setContentView(R.layout.dialog_trip_detail);

        if (getWindow() != null) {
            getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }

        setupViews();
    }

    private void setupViews() {
        tvHeaderTitle = findViewById(R.id.tv_detail_header_title);
        ImageButton btnFavorite = findViewById(R.id.btn_detail_favorite);
        ImageButton btnShare = findViewById(R.id.btn_detail_share);
        ImageButton btnEdit = findViewById(R.id.btn_detail_edit);
        ImageButton btnDelete = findViewById(R.id.btn_detail_delete);
        ImageButton btnClose = findViewById(R.id.btn_detail_close);

        tvTitle = findViewById(R.id.tv_detail_title);
        TextView tvDestination = findViewById(R.id.tv_detail_destination);
        TextView tvRouteInfo = findViewById(R.id.tv_detail_route_info);
        TextView tvStartTime = findViewById(R.id.tv_detail_start_time);
        TextView tvEndTime = findViewById(R.id.tv_detail_end_time);

        TextView tvDistance = findViewById(R.id.tv_metric_distance);
        TextView tvDuration = findViewById(R.id.tv_metric_duration);
        TextView tvAvgSpeed = findViewById(R.id.tv_metric_avg_speed);
        TextView tvMaxSpeed = findViewById(R.id.tv_metric_max_speed);

        TextView tvWeather = findViewById(R.id.tv_detail_weather);
        TextView tvVisitedPlaces = findViewById(R.id.tv_detail_visited_places);
        tvDescription = findViewById(R.id.tv_detail_description);

        EditText etNotes = findViewById(R.id.et_detail_notes);
        Button btnSaveNotes = findViewById(R.id.btn_save_notes);

        Button btnAddPhoto = findViewById(R.id.btn_add_photo);
        rvPhotos = findViewById(R.id.rv_attached_photos);
        tvNoPhotos = findViewById(R.id.tv_no_photos);

        mapDetailView = findViewById(R.id.map_detail_view);

        // Header Title
        String displayTitle = trip.title != null ? trip.title : "Trip Details";
        tvHeaderTitle.setText(displayTitle);
        tvTitle.setText(displayTitle);

        // Destination & Route Summary
        String dest = trip.destination != null ? trip.destination : "Custom Location";
        tvDestination.setText("Destination: " + dest);
        tvRouteInfo.setText("Route: " + dest + " Circuit");

        // Start and End Times
        SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a, MMM dd, yyyy", Locale.US);
        tvStartTime.setText("Start: " + (trip.startDateMs > 0 ? timeFormat.format(new Date(trip.startDateMs)) : "N/A"));
        tvEndTime.setText("End: " + (trip.endDateMs > 0 ? timeFormat.format(new Date(trip.endDateMs)) : "N/A"));

        // Metrics
        tvDistance.setText(String.format(Locale.US, "%.2f km", trip.distanceKm));
        
        long totalSecs = trip.durationMs / 1000;
        long hours = totalSecs / 3600;
        long mins = (totalSecs % 3600) / 60;
        long secs = totalSecs % 60;
        tvDuration.setText(String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs));

        tvAvgSpeed.setText(String.format(Locale.US, "%.1f km/h", trip.avgSpeed > 0 ? trip.avgSpeed : 14.2));
        tvMaxSpeed.setText(String.format(Locale.US, "%.1f km/h", trip.maxSpeed > 0 ? trip.maxSpeed : 26.5));

        // Weather
        tvWeather.setText(trip.weather != null ? "☀️ " + trip.weather : "☀️ 26°C Clear Sky");

        // Visited Places
        tvVisitedPlaces.setText(formatVisitedPlaces(trip.visitedPlacesJson, dest));

        // Description
        tvDescription.setText(trip.description != null && !trip.description.isEmpty()
                ? trip.description
                : "Travel session recorded on " + trip.dateString + " using GPS tracking.");

        // Notes
        etNotes.setText(trip.notes != null ? trip.notes : "");

        // Favorite Toggle
        updateFavoriteIcon(btnFavorite, trip.isFavorite);
        btnFavorite.setOnClickListener(v -> {
            trip.isFavorite = !trip.isFavorite;
            updateFavoriteIcon(btnFavorite, trip.isFavorite);
            TripRepository.getInstance(context).toggleFavorite(trip.id, trip.isFavorite, null);
            if (actionListener != null) actionListener.onTripUpdated();
        });

        // Share Button
        btnShare.setOnClickListener(v -> shareTripDetails());

        // Edit Button
        btnEdit.setOnClickListener(v -> showEditTripDialog());

        // Delete Button
        btnDelete.setOnClickListener(v -> confirmDeleteTrip());

        // Save Notes Button
        btnSaveNotes.setOnClickListener(v -> {
            String newNotes = etNotes.getText().toString().trim();
            trip.notes = newNotes;
            TripRepository.getInstance(context).updateTripNotes(trip.id, newNotes, new TripRepository.UpdateCallback() {
                @Override
                public void onSuccess() {
                    Toast.makeText(context, "Notes saved successfully!", Toast.LENGTH_SHORT).show();
                    if (actionListener != null) actionListener.onTripUpdated();
                }
                @Override
                public void onError(Exception e) {
                    Toast.makeText(context, "Failed to save notes", Toast.LENGTH_SHORT).show();
                }
            });
        });

        // Close Button
        btnClose.setOnClickListener(v -> dismiss());

        // Setup Attached Photos RecyclerView
        rvPhotos.setLayoutManager(new LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false));
        photoAdapter = new PhotoAdapter(context, this);
        rvPhotos.setAdapter(photoAdapter);

        loadPhotos();

        // Add Photo Button
        btnAddPhoto.setOnClickListener(v -> promptPhotoUrlOrPicker());

        // Setup Map View with Route
        setupMapView();
    }

    private void loadPhotos() {
        List<String> photoList = parsePhotosJson(trip.photosJson);
        if (photoList.isEmpty()) {
            rvPhotos.setVisibility(View.GONE);
            tvNoPhotos.setVisibility(View.VISIBLE);
        } else {
            rvPhotos.setVisibility(View.VISIBLE);
            tvNoPhotos.setVisibility(View.GONE);
            photoAdapter.setPhotos(photoList);
        }
    }

    private List<String> parsePhotosJson(String jsonStr) {
        List<String> list = new ArrayList<>();
        if (jsonStr == null || jsonStr.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                list.add(arr.getString(i));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private void promptPhotoUrlOrPicker() {
        // Show dialog asking for Photo URL or demo photo upload to Firebase Storage
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("Add Trip Photo");

        final EditText etUrl = new EditText(context);
        etUrl.setHint("Enter Image URL or upload photo");
        etUrl.setPadding(32, 24, 32, 24);
        builder.setView(etUrl);

        builder.setPositiveButton("Add", (dialog, which) -> {
            String inputUrl = etUrl.getText().toString().trim();
            if (inputUrl.isEmpty()) {
                inputUrl = "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600";
            }
            final String photoUrlToAdd = inputUrl;
            TripRepository.getInstance(context).addTripPhoto(trip.id, photoUrlToAdd, new TripRepository.UpdateCallback() {
                @Override
                public void onSuccess() {
                    Toast.makeText(context, "Photo attached successfully!", Toast.LENGTH_SHORT).show();
                    List<String> current = parsePhotosJson(trip.photosJson);
                    current.add(photoUrlToAdd);
                    trip.photosJson = new JSONArray(current).toString();
                    loadPhotos();
                    if (actionListener != null) actionListener.onTripUpdated();
                }

                @Override
                public void onError(Exception e) {
                    Toast.makeText(context, "Failed to attach photo", Toast.LENGTH_SHORT).show();
                }
            });
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void shareTripDetails() {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        String shareBody = "🌟 Trevora Travel Journal 🌟\n" +
                "Trip: " + (trip.title != null ? trip.title : "Travel Journal Entry") + "\n" +
                "Destination: " + (trip.destination != null ? trip.destination : "Custom Route") + "\n" +
                "Date: " + trip.dateString + "\n" +
                "Distance: " + String.format(Locale.US, "%.2f km", trip.distanceKm) + "\n" +
                "Duration: " + (trip.durationMs / 60000) + " mins\n" +
                "Shared via Trevora App.";
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Trevora Trip Details");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareBody);
        context.startActivity(Intent.createChooser(shareIntent, "Share Trip Details via"));
    }

    private void showEditTripDialog() {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_edit_trip, null);
        EditText etEditTitle = dialogView.findViewById(R.id.et_edit_title);
        EditText etEditDesc = dialogView.findViewById(R.id.et_edit_description);

        etEditTitle.setText(trip.title != null ? trip.title : "");
        etEditDesc.setText(trip.description != null ? trip.description : "");

        new AlertDialog.Builder(context)
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newTitle = etEditTitle.getText().toString().trim();
                    String newDesc = etEditDesc.getText().toString().trim();
                    if (!newTitle.isEmpty()) {
                        trip.title = newTitle;
                        trip.description = newDesc;
                        tvTitle.setText(newTitle);
                        tvHeaderTitle.setText(newTitle);
                        tvDescription.setText(newDesc.isEmpty() ? "No description provided." : newDesc);

                        TripRepository.getInstance(context).updateTripDetails(trip.id, newTitle, newDesc, new TripRepository.UpdateCallback() {
                            @Override
                            public void onSuccess() {
                                Toast.makeText(context, "Trip updated!", Toast.LENGTH_SHORT).show();
                                if (actionListener != null) actionListener.onTripUpdated();
                            }
                            @Override
                            public void onError(Exception e) {
                                Toast.makeText(context, "Failed to update trip", Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmDeleteTrip() {
        new AlertDialog.Builder(context)
                .setTitle("Delete Trip")
                .setMessage("Are you sure you want to delete this trip from your Travel Journal?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    TripRepository.getInstance(context).deleteTrip(trip.id, new TripRepository.UpdateCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(context, "Trip deleted.", Toast.LENGTH_SHORT).show();
                            dismiss();
                            if (actionListener != null) actionListener.onTripDeleted();
                        }
                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(context, "Failed to delete trip", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void updateFavoriteIcon(ImageButton btn, boolean isFav) {
        if (isFav) {
            btn.setImageResource(R.drawable.ic_star_filled);
            btn.setColorFilter(0xFFFFC107);
        } else {
            btn.setImageResource(R.drawable.ic_star_outline);
            btn.setColorFilter(0xFFFFFFFF);
        }
    }

    private String formatVisitedPlaces(String jsonStr, String fallbackDest) {
        try {
            if (jsonStr != null && !jsonStr.isEmpty() && !"[]".equals(jsonStr)) {
                JSONArray arr = new JSONArray(jsonStr);
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < arr.length(); i++) {
                    sb.append("• ").append(arr.getString(i));
                    if (i < arr.length() - 1) sb.append("\n");
                }
                return sb.toString();
            }
        } catch (Exception ignored) {}
        return "• " + fallbackDest + "\n• Central Point\n• Scenic Route";
    }

    private void setupMapView() {
        if (mapDetailView == null) return;

        mapDetailView.setTileSource(TileSourceFactory.MAPNIK);
        mapDetailView.setMultiTouchControls(true);

        List<GeoPoint> geoPoints = parseCoordinates(trip.coordinatesJson);

        if (geoPoints.isEmpty()) {
            return;
        }

        // Draw Route Polyline
        Polyline polyline = new Polyline(mapDetailView);
        polyline.setColor(0xFF1976D2);
        polyline.setWidth(8f);
        polyline.setPoints(geoPoints);
        mapDetailView.getOverlays().add(polyline);

        // Start Marker
        Marker startMarker = new Marker(mapDetailView);
        startMarker.setPosition(geoPoints.get(0));
        startMarker.setTitle("Start Point");
        startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapDetailView.getOverlays().add(startMarker);

        // End Marker
        Marker endMarker = new Marker(mapDetailView);
        endMarker.setPosition(geoPoints.get(geoPoints.size() - 1));
        endMarker.setTitle("End Point");
        endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        mapDetailView.getOverlays().add(endMarker);

        // Zoom to Bounding Box
        double minLat = 90, maxLat = -90, minLon = 180, maxLon = -180;
        for (GeoPoint gp : geoPoints) {
            if (gp.getLatitude() < minLat) minLat = gp.getLatitude();
            if (gp.getLatitude() > maxLat) maxLat = gp.getLatitude();
            if (gp.getLongitude() < minLon) minLon = gp.getLongitude();
            if (gp.getLongitude() > maxLon) maxLon = gp.getLongitude();
        }

        BoundingBox boundingBox = new BoundingBox(maxLat, maxLon, minLat, minLon);
        mapDetailView.post(() -> mapDetailView.zoomToBoundingBox(boundingBox, true, 80));
    }

    private List<GeoPoint> parseCoordinates(String jsonStr) {
        List<GeoPoint> list = new ArrayList<>();
        if (jsonStr == null || jsonStr.isEmpty()) return list;
        try {
            JSONArray arr = new JSONArray(jsonStr);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                double lat = obj.getDouble("lat");
                double lon = obj.getDouble("lon");
                list.add(new GeoPoint(lat, lon));
            }
        } catch (Exception ignored) {}
        return list;
    }

    @Override
    public void onPhotoClick(String photoUrl) {
        // Show full screen dialog preview
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(R.layout.dialog_full_screen_image);
        android.widget.ImageView ivFullscreen = dialog.findViewById(R.id.iv_fullscreen_zoom);
        ImageButton btnClose = dialog.findViewById(R.id.btn_close_fullscreen);

        if (ivFullscreen != null) {
            Glide.with(context).load(photoUrl).into(ivFullscreen);
        }

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (mapDetailView != null) {
            mapDetailView.onPause();
        }
    }
}
