package com.trevora.app.ui.map;

import android.animation.ValueAnimator;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.location.TrackingSession;
import com.trevora.app.trip.TripRepository;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * Activity presenting Completed Trip route previews with custom circular travel markers,
 * smooth drop animations, bounce-on-click effects, and full Material Design 3 aesthetics.
 */
public class RoutePreviewActivity extends AppCompatActivity {

    private MapView map;
    private TrackingSession session;
    private Marker replayMarker;
    private ValueAnimator replayAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        Configuration.getInstance().getAdditionalHttpRequestProperties().put("Referer", "https://com.trevora.app");

        setContentView(R.layout.activity_route_preview);

        session = LocationRepository.getInstance().getLastCompletedSession();

        if (session == null || session.getPoints().size() < 2) {
            String tripId = getIntent().getStringExtra("trip_id");
            if (tripId != null && !tripId.isEmpty()) {
                TripRepository.getInstance(this).getTripById(tripId, new TripRepository.GetSingleTripCallback() {
                    @Override
                    public void onSuccess(TripEntity trip) {
                        if (trip != null && trip.coordinatesJson != null && !trip.coordinatesJson.isEmpty()) {
                            session = TrackingSession.fromTripEntity(trip);
                            runOnUiThread(() -> {
                                setupViews();
                                setupMap();
                                drawRoute();
                            });
                        } else {
                            Toast.makeText(RoutePreviewActivity.this, "Not enough data to display route.", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }

                    @Override
                    public void onError(Exception e) {
                        Toast.makeText(RoutePreviewActivity.this, "Not enough data to display route.", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
                return;
            }
            Toast.makeText(this, "Not enough data to display route.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupViews();
        setupMap();
        drawRoute();
        showTitlePrompt();
    }

    private void setupViews() {
        TextView textDistance = findViewById(R.id.text_preview_distance);
        TextView textDuration = findViewById(R.id.text_preview_duration);
        FloatingActionButton btnClose = findViewById(R.id.btn_close_preview);
        Button btnReplay = findViewById(R.id.btn_replay_route);

        textDistance.setText(String.format("%.2f km", session.getDistanceKm()));
        textDuration.setText(session.getFormattedDuration());

        btnClose.setOnClickListener(v -> finish());
        btnReplay.setOnClickListener(v -> startReplay());
    }

    private void setupMap() {
        map = findViewById(R.id.preview_map_view);
        MapTilerConfig.applyMapTiler(map);
        map.setMultiTouchControls(true);
    }

    private void drawRoute() {
        List<Location> points = session.getPoints();
        List<GeoPoint> geoPoints = new ArrayList<>();

        double minLat = Double.MAX_VALUE, maxLat = -Double.MAX_VALUE;
        double minLon = Double.MAX_VALUE, maxLon = -Double.MAX_VALUE;

        for (Location loc : points) {
            GeoPoint gp = new GeoPoint(loc.getLatitude(), loc.getLongitude());
            geoPoints.add(gp);

            if (loc.getLatitude() < minLat) minLat = loc.getLatitude();
            if (loc.getLatitude() > maxLat) maxLat = loc.getLatitude();
            if (loc.getLongitude() < minLon) minLon = loc.getLongitude();
            if (loc.getLongitude() > maxLon) maxLon = loc.getLongitude();
        }

        // Draw Polyline
        Polyline trackPolyline = new Polyline(map);
        trackPolyline.setColor(0xFF4F46E5); // Indigo
        trackPolyline.setWidth(10f);
        trackPolyline.setPoints(geoPoints);
        map.getOverlays().add(trackPolyline);

        // Start Marker (Current / Trip Origin Pin)
        Marker startMarker = new Marker(map);
        startMarker.setPosition(geoPoints.get(0));
        startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        startMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
        startMarker.setInfoWindow(null);
        startMarker.setOnMarkerClickListener((m, mapView) -> {
            MarkerAnimator.animateMarkerBounce(m, mapView);
            return true;
        });
        map.getOverlays().add(startMarker);
        MarkerAnimator.animateMarkerDrop(startMarker, map);

        // End Marker (Completed Trip Pin)
        Marker endMarker = new Marker(map);
        endMarker.setPosition(geoPoints.get(geoPoints.size() - 1));
        endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        endMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.COMPLETED_TRIP, false));
        endMarker.setInfoWindow(null);
        endMarker.setOnMarkerClickListener((m, mapView) -> {
            MarkerAnimator.animateMarkerBounce(m, mapView);
            return true;
        });
        map.getOverlays().add(endMarker);
        MarkerAnimator.animateMarkerDrop(endMarker, map);

        // Zoom to fit Bounding Box
        BoundingBox boundingBox = new BoundingBox(maxLat, maxLon, minLat, minLon);

        map.post(() -> {
            map.zoomToBoundingBox(boundingBox, true, 100);
        });
    }

    private void startReplay() {
        if (replayAnimator != null && replayAnimator.isRunning()) {
            return;
        }

        List<Location> points = session.getPoints();
        if (points.size() < 2) return;

        if (replayMarker == null) {
            replayMarker = new Marker(map);
            replayMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            replayMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_LOCATION, false));
            replayMarker.setInfoWindow(null);
            map.getOverlays().add(replayMarker);
        }

        replayMarker.setPosition(new GeoPoint(points.get(0).getLatitude(), points.get(0).getLongitude()));
        map.invalidate();

        int numPoints = points.size();
        replayAnimator = ValueAnimator.ofFloat(0, numPoints - 1);
        replayAnimator.setDuration(Math.min(10000, numPoints * 100));
        replayAnimator.setInterpolator(new LinearInterpolator());

        replayAnimator.addUpdateListener(animation -> {
            float value = (float) animation.getAnimatedValue();
            int index = (int) Math.floor(value);
            float fraction = value - index;

            if (index >= numPoints - 1) {
                replayMarker.setPosition(new GeoPoint(points.get(numPoints - 1).getLatitude(), points.get(numPoints - 1).getLongitude()));
            } else {
                Location p1 = points.get(index);
                Location p2 = points.get(index + 1);

                double lat = p1.getLatitude() + (p2.getLatitude() - p1.getLatitude()) * fraction;
                double lon = p1.getLongitude() + (p2.getLongitude() - p1.getLongitude()) * fraction;

                replayMarker.setPosition(new GeoPoint(lat, lon));
            }
            map.invalidate();
        });

        replayAnimator.start();
    }

    private void showTitlePrompt() {
        if (isFinishing() || isDestroyed()) return;

        String existingTitle = getIntent() != null ? getIntent().getStringExtra("EXTRA_TRIP_TITLE") : null;
        if (existingTitle != null && !existingTitle.trim().isEmpty()) {
            Toast.makeText(this, "✈️ Trip saved: " + existingTitle, Toast.LENGTH_SHORT).show();
            return;
        }

        final android.widget.EditText input = new android.widget.EditText(this);
        input.setHint("e.g. Hyderabad Coastal Drive");
        input.setSingleLine();

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Save Completed Trip")
                .setMessage("Enter a title for this travel log:")
                .setView(input)
                .setPositiveButton("Save Trip", (dialog, which) -> {
                    String title = input.getText().toString().trim();
                    if (title.isEmpty()) title = "Completed Travel Log";

                    saveTripToRepository(title);
                })
                .setNegativeButton("Skip", null)
                .show();
    }

    private void saveTripToRepository(String title) {
        if (session == null) return;

        TripRepository.getInstance(this).saveTrackingSession(session, title, "Completed Destination", new TripRepository.SaveCallback() {
            @Override
            public void onSuccess(TripEntity trip, com.trevora.app.data.local.entity.RouteEntity route) {
                Toast.makeText(RoutePreviewActivity.this, "✈️ Saved Completed Trip to Travel Log!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(RoutePreviewActivity.this, "Failed to save trip", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (replayAnimator != null) {
            replayAnimator.cancel();
        }
    }
}
