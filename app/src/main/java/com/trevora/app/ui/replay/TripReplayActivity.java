package com.trevora.app.ui.replay;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.replay.RouteReplayEngine;
import com.trevora.app.ui.map.MarkerAnimator;
import com.trevora.app.ui.map.MarkerIconHelper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity presenting interactive Trip Replay along route paths using
 * custom circular travel markers, smooth drop-in animations, bounce-on-tap effects,
 * and Material Design 3 playback controls.
 */
public class TripReplayActivity extends AppCompatActivity implements RouteReplayEngine.ReplayListener {

    public static final String EXTRA_TRIP_ID = "trip_id";

    private MapView mapView;
    private Polyline baseRoutePolyline;
    private Polyline coveredPathPolyline;
    private Marker vehicleMarker;
    private Marker startMarker;
    private Marker endMarker;

    private TextView tvTime, tvDistance, tvSpeed;
    private SeekBar seekBarReplay;
    private FloatingActionButton fabPlayPause;
    private Chip chip1x, chip2x, chip4x, chip8x;

    private RouteReplayEngine replayEngine;
    private String tripId;
    private boolean isUserSeeking = false;

    public static Intent newIntent(Context context, String tripId) {
        Intent intent = new Intent(context, TripReplayActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_trip_replay);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        if (tripId == null || tripId.isEmpty()) {
            Toast.makeText(this, "Trip ID missing", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        replayEngine = new RouteReplayEngine();
        bindViews();
        setupMap();
        loadTripData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_replay);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        mapView = findViewById(R.id.map_replay);
        tvTime = findViewById(R.id.tv_replay_time);
        tvDistance = findViewById(R.id.tv_replay_distance);
        tvSpeed = findViewById(R.id.tv_replay_speed);

        seekBarReplay = findViewById(R.id.seekbar_replay);
        fabPlayPause = findViewById(R.id.fab_replay_play_pause);

        chip1x = findViewById(R.id.chip_speed_1x);
        chip2x = findViewById(R.id.chip_speed_2x);
        chip4x = findViewById(R.id.chip_speed_4x);
        chip8x = findViewById(R.id.chip_speed_8x);

        setupPolylinesAndMarker();
        setupPlaybackControls();
        replayEngine.setListener(this);
    }

    private void setupPolylinesAndMarker() {
        baseRoutePolyline = new Polyline(mapView);
        baseRoutePolyline.setColor(Color.parseColor("#94A3B8"));
        baseRoutePolyline.setWidth(6f);
        mapView.getOverlays().add(baseRoutePolyline);

        coveredPathPolyline = new Polyline(mapView);
        coveredPathPolyline.setColor(Color.parseColor("#4F46E5"));
        coveredPathPolyline.setWidth(10f);
        mapView.getOverlays().add(coveredPathPolyline);

        vehicleMarker = new Marker(mapView);
        vehicleMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        vehicleMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
        vehicleMarker.setInfoWindow(null);
        vehicleMarker.setOnMarkerClickListener((m, map) -> {
            MarkerAnimator.animateMarkerBounce(m, map);
            return true;
        });
        mapView.getOverlays().add(vehicleMarker);
    }

    private void setupPlaybackControls() {
        fabPlayPause.setOnClickListener(v -> {
            if (replayEngine.isPlaying()) {
                replayEngine.pause();
            } else {
                replayEngine.start();
            }
        });

        seekBarReplay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    replayEngine.seekToPercent(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                isUserSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                isUserSeeking = false;
            }
        });

        chip1x.setOnClickListener(v -> replayEngine.setSpeedMultiplier(1.0f));
        chip2x.setOnClickListener(v -> replayEngine.setSpeedMultiplier(2.0f));
        chip4x.setOnClickListener(v -> replayEngine.setSpeedMultiplier(4.0f));
        chip8x.setOnClickListener(v -> replayEngine.setSpeedMultiplier(8.0f));
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.0);
    }

    private void loadTripData() {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            TripEntity trip = AppDatabase.getInstance(getApplicationContext()).tripDao().getById(tripId);
            if (trip == null) {
                runOnUiThread(() -> {
                    Toast.makeText(this, "Trip details not found", Toast.LENGTH_SHORT).show();
                    finish();
                });
                return;
            }

            String coordsJson = trip.coordinatesJson;

            runOnUiThread(() -> {
                renderBasePolyline(coordsJson);
                replayEngine.loadRouteData(coordsJson, null);
            });
        });
    }

    private void renderBasePolyline(String coordsJson) {
        if (coordsJson == null || coordsJson.isEmpty()) return;
        try {
            JSONArray array = new JSONArray(coordsJson);
            List<GeoPoint> points = new ArrayList<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                double lat = obj.has("latitude") ? obj.getDouble("latitude") : obj.getDouble("lat");
                double lon = obj.has("longitude") ? obj.getDouble("longitude") : obj.getDouble("lon");
                points.add(new GeoPoint(lat, lon));
            }
            if (!points.isEmpty()) {
                baseRoutePolyline.setPoints(points);
                mapView.getController().setZoom(14.5);
                mapView.getController().setCenter(points.get(0));

                // Add Start Pin
                startMarker = new Marker(mapView);
                startMarker.setPosition(points.get(0));
                startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                startMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
                startMarker.setInfoWindow(null);
                startMarker.setOnMarkerClickListener((m, map) -> {
                    MarkerAnimator.animateMarkerBounce(m, map);
                    return true;
                });
                mapView.getOverlays().add(startMarker);
                MarkerAnimator.animateMarkerDrop(startMarker, mapView);

                // Add End Pin (Completed Trip Pin)
                endMarker = new Marker(mapView);
                endMarker.setPosition(points.get(points.size() - 1));
                endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                endMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.COMPLETED_TRIP, false));
                endMarker.setInfoWindow(null);
                endMarker.setOnMarkerClickListener((m, map) -> {
                    MarkerAnimator.animateMarkerBounce(m, map);
                    return true;
                });
                mapView.getOverlays().add(endMarker);
                MarkerAnimator.animateMarkerDrop(endMarker, mapView);

                vehicleMarker.setPosition(points.get(0));
                mapView.invalidate();
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onReplayFrame(RouteReplayEngine.ReplayFrame frame, List<GeoPoint> coveredPath) {
        if (frame == null) return;

        vehicleMarker.setPosition(frame.geoPoint);
        coveredPathPolyline.setPoints(coveredPath);
        mapView.getController().animateTo(frame.geoPoint);
        mapView.invalidate();

        tvTime.setText(frame.formattedTime);
        tvDistance.setText(String.format(Locale.US, "%.2f km", frame.distanceKm));
        tvSpeed.setText(String.format(Locale.US, "%.1f km/h", frame.speedKmh));

        if (!isUserSeeking && replayEngine.TotalFrames() > 0) {
            int progressPercent = (frame.index * 100) / replayEngine.TotalFrames();
            seekBarReplay.setProgress(progressPercent);
        }
    }

    @Override
    public void onTimelineEvent(TimelineEntity event) {
        // Event overlay update if needed
    }

    @Override
    public void onReplayStateChanged(boolean isPlaying) {
        fabPlayPause.setImageResource(isPlaying ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    }

    @Override
    public void onReplayFinished() {
        fabPlayPause.setImageResource(android.R.drawable.ic_media_play);
        Toast.makeText(this, "🏁 Trip Replay Complete!", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (replayEngine != null) {
            replayEngine.pause();
        }
        if (mapView != null) {
            mapView.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) {
            mapView.onResume();
        }
    }
}
