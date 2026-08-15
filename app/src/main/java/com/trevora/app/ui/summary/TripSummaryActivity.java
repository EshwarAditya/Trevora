package com.trevora.app.ui.summary;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.widget.Button;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.local.entity.RouteEntity;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.ui.calendar.TimelineAdapter;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity generating a complete Trip Summary displaying metrics, route map, vertical timeline,
 * photos, expenses, vehicle, weather, interactive 5-star rating bar, and multi-format exporter
 * (Image PNG, PDF Report, Text Summary, Android Share Sheet) with Firebase sync.
 */
public class TripSummaryActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";

    private String tripId;
    private TripEntity currentTrip;
    private VehicleEntity currentVehicle;
    private List<TimelineEntity> timelineList = new ArrayList<>();
    private List<ExpenseEntity> expenseList = new ArrayList<>();

    private TextView tvTitle, tvDate, tvRatingScore;
    private TextView tvDistance, tvDuration, tvAvgSpeed, tvMaxSpeed;
    private TextView tvVehicle, tvWeather, tvTotalExpense;
    private RatingBar ratingBar;
    private MapView mapView;
    private RecyclerView rvTimeline;
    private TimelineAdapter timelineAdapter;

    public static Intent newIntent(Context context, String tripId) {
        Intent intent = new Intent(context, TripSummaryActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_trip_summary);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        if (tripId == null || tripId.isEmpty()) {
            Toast.makeText(this, "Trip details unavailable", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bindViews();
        loadTripSummaryData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_summary);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvTitle = findViewById(R.id.tv_summary_title);
        tvDate = findViewById(R.id.tv_summary_date);
        tvRatingScore = findViewById(R.id.tv_summary_rating_score);
        ratingBar = findViewById(R.id.rating_bar_summary);

        tvDistance = findViewById(R.id.tv_summary_distance);
        tvDuration = findViewById(R.id.tv_summary_duration);
        tvAvgSpeed = findViewById(R.id.tv_summary_avg_speed);
        tvMaxSpeed = findViewById(R.id.tv_summary_max_speed);

        tvVehicle = findViewById(R.id.tv_summary_vehicle);
        tvWeather = findViewById(R.id.tv_summary_weather);
        tvTotalExpense = findViewById(R.id.tv_summary_total_expense);

        mapView = findViewById(R.id.map_summary_preview);
        if (mapView != null) {
            mapView.setTileSource(TileSourceFactory.MAPNIK);
            mapView.setMultiTouchControls(false);
        }

        rvTimeline = findViewById(R.id.rv_summary_timeline);
        rvTimeline.setLayoutManager(new LinearLayoutManager(this));
        timelineAdapter = new TimelineAdapter(this);
        rvTimeline.setAdapter(timelineAdapter);

        // Rating bar interactive listener
        ratingBar.setOnRatingBarChangeListener((bar, rating, fromUser) -> {
            if (fromUser && currentTrip != null) {
                currentTrip.rating = rating;
                tvRatingScore.setText(String.format(Locale.US, "%.1f / 5.0 ⭐", rating));
                saveRatingToDbAndFirestore(rating);
            }
        });

        // Share Buttons
        Button btnImage = findViewById(R.id.btn_share_image);
        Button btnPdf = findViewById(R.id.btn_share_pdf);
        Button btnText = findViewById(R.id.btn_share_text);

        btnImage.setOnClickListener(v -> TripExporter.shareAsImage(this, findViewById(R.id.scroll_summary_content), currentTrip != null ? currentTrip.title : "Trip"));
        btnPdf.setOnClickListener(v -> TripExporter.shareAsPdf(this, currentTrip, timelineList, expenseList, currentVehicle));
        btnText.setOnClickListener(v -> TripExporter.shareAsText(this, currentTrip, timelineList, expenseList, currentVehicle));
    }

    private void loadTripSummaryData() {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            currentTrip = db.tripDao().getById(tripId);
            timelineList = db.timelineDao().getTimelineForTrip(tripId);
            expenseList = db.expenseDao().getExpensesForTrip(tripId);

            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            String userId = currentUser != null ? currentUser.getUid() : "anonymous";
            currentVehicle = db.vehicleDao().getPreferredVehicle(userId);

            List<RouteEntity> routes = db.routeDao().getAllByTrip(tripId);
            RouteEntity route = (routes != null && !routes.isEmpty()) ? routes.get(0) : null;

            runOnUiThread(() -> renderSummaryUi(route));
        });
    }

    private void renderSummaryUi(RouteEntity route) {
        if (currentTrip == null) return;

        tvTitle.setText(currentTrip.title != null ? currentTrip.title : "Recorded Trip");
        tvDate.setText("📅 " + (currentTrip.dateString != null ? currentTrip.dateString : "Completed"));
        tvRatingScore.setText(String.format(Locale.US, "%.1f / 5.0 ⭐", currentTrip.rating));
        ratingBar.setRating((float) currentTrip.rating);

        tvDistance.setText(String.format(Locale.US, "%.2f km", currentTrip.distanceKm));
        tvDuration.setText(formatDuration(currentTrip.durationMs));
        tvAvgSpeed.setText(String.format(Locale.US, "%.1f km/h", currentTrip.avgSpeed));
        tvMaxSpeed.setText(String.format(Locale.US, "%.1f km/h", currentTrip.maxSpeed));

        if (currentVehicle != null && currentVehicle.name != null && !currentVehicle.name.isEmpty()) {
            tvVehicle.setText("🚘 Vehicle: " + currentVehicle.name + (currentVehicle.fuelType != null ? " (" + currentVehicle.fuelType + ")" : ""));
        } else {
            tvVehicle.setText("🚘 Vehicle: Not recorded");
        }

        if (currentTrip != null && currentTrip.weather != null && !currentTrip.weather.trim().isEmpty()) {
            tvWeather.setText("☀️ Weather: " + currentTrip.weather);
        } else {
            tvWeather.setText("☀️ Weather: Not recorded");
        }

        // Calculate Expenses
        double totalExp = 0;
        if (expenseList != null) {
            for (ExpenseEntity e : expenseList) totalExp += e.amount;
        }
        tvTotalExpense.setText(String.format(Locale.US, "₹ %.2f", totalExp));

        // Set Timeline Adapter
        timelineAdapter.setTimelineEntities(timelineList);

        // Render Map Polyline
        if (mapView != null && route != null && route.coordinatesJson != null && !route.coordinatesJson.isEmpty()) {
            try {
                JSONArray array = new JSONArray(route.coordinatesJson);
                List<GeoPoint> geoPoints = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.getJSONObject(i);
                    double lat = obj.has("latitude") ? obj.getDouble("latitude") : obj.getDouble("lat");
                    double lon = obj.has("longitude") ? obj.getDouble("longitude") : obj.getDouble("lon");
                    geoPoints.add(new GeoPoint(lat, lon));
                }
                if (!geoPoints.isEmpty()) {
                    Polyline polyline = new Polyline(mapView);
                    polyline.setColor(0xFF10B981); // Emerald
                    polyline.setWidth(8f);
                    polyline.setPoints(geoPoints);
                    mapView.getOverlays().add(polyline);

                    mapView.getController().setZoom(13.0);
                    mapView.getController().setCenter(geoPoints.get(0));
                    mapView.invalidate();
                }
            } catch (Exception ignored) {}
        }
    }

    private String formatDuration(long durationMs) {
        long mins = Math.max(1, durationMs / 60000L);
        long hrs = mins / 60;
        long rMins = mins % 60;
        return hrs > 0 ? String.format(Locale.US, "%dh %dm", hrs, rMins) : String.format(Locale.US, "%dm", rMins);
    }

    private void saveRatingToDbAndFirestore(float rating) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            db.tripDao().updateTripRating(tripId, rating, System.currentTimeMillis());
            com.trevora.app.trip.TripRepository.getInstance(getApplicationContext()).saveTripToFirestore(currentTrip);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }
}
