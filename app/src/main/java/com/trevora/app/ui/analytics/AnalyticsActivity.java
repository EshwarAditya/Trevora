package com.trevora.app.ui.analytics;

import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.repository.AnalyticsRepository;

import java.util.Locale;

/**
 * AnalyticsActivity displaying live travel statistics, monthly/yearly distance,
 * average speed, max speed, travel days, completed & cancelled trips, favorite district,
 * favorite place, photos, notes, total expenses, and Firebase Firestore sync status.
 */
public class AnalyticsActivity extends AppCompatActivity implements AnalyticsRepository.AnalyticsChangeListener {

    private TextView tvSyncBadge;
    private TextView tvMonthlyDistance, tvMonthlyTrips;
    private TextView tvYearlyDistance, tvYearlyTrips;
    private TextView tvAvgSpeed, tvLongestTrip, tvFastestTrip;
    private TextView tvFavPlace, tvMostVisitedDistrict;
    private ProgressBar progressMonthly, progressDistricts;

    private TextView tvNotifTotal, tvNotifOpened, tvNotifVisited, tvNotifMostSuggested, tvNotifMostVisitedCategory, tvNotifAvgDistance;

    private AnalyticsRepository analyticsRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        MaterialToolbar toolbar = findViewById(R.id.analytics_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        analyticsRepository = AnalyticsRepository.getInstance(this);
        analyticsRepository.addListener(this);

        initViews();
        loadAnalyticsData();
    }

    private void initViews() {
        tvSyncBadge = findViewById(R.id.tv_analytics_sync_badge);
        tvMonthlyDistance = findViewById(R.id.tv_analytics_monthly_distance);
        tvMonthlyTrips = findViewById(R.id.tv_analytics_monthly_trips);
        tvYearlyDistance = findViewById(R.id.tv_analytics_yearly_distance);
        tvYearlyTrips = findViewById(R.id.tv_analytics_yearly_trips);

        tvAvgSpeed = findViewById(R.id.tv_analytics_avg_speed);
        tvLongestTrip = findViewById(R.id.tv_analytics_longest_trip);
        tvFastestTrip = findViewById(R.id.tv_analytics_fastest_trip);

        tvFavPlace = findViewById(R.id.tv_analytics_fav_place);
        tvMostVisitedDistrict = findViewById(R.id.tv_analytics_most_visited_district);

        tvNotifTotal = findViewById(R.id.tv_notif_total);
        tvNotifOpened = findViewById(R.id.tv_notif_opened);
        tvNotifVisited = findViewById(R.id.tv_notif_visited);
        tvNotifMostSuggested = findViewById(R.id.tv_notif_most_suggested);
        tvNotifMostVisitedCategory = findViewById(R.id.tv_notif_most_visited_category);
        tvNotifAvgDistance = findViewById(R.id.tv_notif_avg_distance);

        progressMonthly = findViewById(R.id.progress_monthly_travel);
        progressDistricts = findViewById(R.id.progress_districts_explored);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String uidStr = user.getUid().length() >= 6 ? user.getUid().substring(0, 6) : user.getUid();
            tvSyncBadge.setText("🟢 Live Synced with Firestore users/" + uidStr + ".../analytics");
        }
    }

    private void loadAnalyticsData() {
        analyticsRepository.calculateAndSyncAnalytics(new AnalyticsRepository.Callback<AnalyticsRepository.TravelStats>() {
            @Override
            public void onSuccess(AnalyticsRepository.TravelStats stats) {
                if (isFinishing()) return;
                updateUi(stats);
            }

            @Override
            public void onError(Exception e) {
                // Keep default state on error
            }
        });
    }

    private void updateUi(AnalyticsRepository.TravelStats stats) {
        if (stats == null) return;

        if (stats.totalTrips > 0 || stats.totalDistanceKm > 0) {
            tvMonthlyDistance.setText(String.format(Locale.US, "%.1f km", stats.monthlyDistanceKm));
            tvMonthlyTrips.setText(String.format(Locale.US, "Monthly Distance (%d Trips)", stats.monthlyTrips));

            tvYearlyDistance.setText(String.format(Locale.US, "%.1f km", stats.totalDistanceKm));
            tvYearlyTrips.setText(String.format(Locale.US, "Total Distance (%d Completed • %d Cancelled)", stats.completedTrips, stats.cancelledTrips));

            tvAvgSpeed.setText(String.format(Locale.US, "%.1f km/h", stats.avgSpeedKmH));
            tvLongestTrip.setText(String.format(Locale.US, "%.1f km", stats.longestTripKm));
            tvFastestTrip.setText(String.format(Locale.US, "Max Speed: %.1f km/h • %d Days", stats.maxSpeedKmH, stats.travelDays));

            tvFavPlace.setText(stats.favoritePlace != null && !"None".equalsIgnoreCase(stats.favoritePlace) ? stats.favoritePlace : "Not available");
            tvMostVisitedDistrict.setText((stats.favoriteDistrict != null && !"None".equalsIgnoreCase(stats.favoriteDistrict) ? stats.favoriteDistrict : "Not available") + String.format(Locale.US, " (%d Trips • ₹ %,d)", stats.totalTrips, (int) stats.totalExpensesInr));
        } else {
            tvMonthlyDistance.setText("--");
            tvMonthlyTrips.setText("Monthly Distance (0 Trips)");

            tvYearlyDistance.setText("--");
            tvYearlyTrips.setText("Total Distance (0 Completed • 0 Cancelled)");

            tvAvgSpeed.setText("--");
            tvLongestTrip.setText("--");
            tvFastestTrip.setText("Max Speed: -- • 0 Days");

            tvFavPlace.setText("Not available");
            tvMostVisitedDistrict.setText("Not available (0 Trips • ₹ 0)");
        }

        if (tvNotifTotal != null) {
            tvNotifTotal.setText(String.format(Locale.US, "Total Notifications Sent: %d", stats.totalNotifications));
        }
        if (tvNotifOpened != null) {
            tvNotifOpened.setText(String.format(Locale.US, "Opened: %d • Dismissed: %d • Ignored: %d",
                    stats.openedNotifications, stats.dismissedNotifications, stats.ignoredNotifications));
        }
        if (tvNotifVisited != null) {
            tvNotifVisited.setText(String.format(Locale.US, "Visited Tourist Places: %d", stats.visitedPlaces));
        }
        if (tvNotifMostSuggested != null) {
            tvNotifMostSuggested.setText(String.format(Locale.US, "Most Suggested: %s", stats.mostSuggestedPlace));
        }
        if (tvNotifMostVisitedCategory != null) {
            tvNotifMostVisitedCategory.setText(String.format(Locale.US, "Most Visited Category: %s", stats.mostVisitedCategory));
        }
        if (tvNotifAvgDistance != null) {
            tvNotifAvgDistance.setText(String.format(Locale.US, "Avg Distance Before Visit: %.1f km", stats.avgDistanceBeforeVisit));
        }

        if (progressMonthly != null) progressMonthly.setProgress((int) Math.min(100, stats.monthlyDistanceKm));
        if (progressDistricts != null) progressDistricts.setProgress(Math.min(33, Math.max(1, stats.totalTrips)));
    }

    @Override
    public void onAnalyticsUpdated(AnalyticsRepository.TravelStats stats) {
        runOnUiThread(() -> updateUi(stats));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (analyticsRepository != null) {
            analyticsRepository.removeListener(this);
        }
    }
}
