package com.trevora.app.ui.packing;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.repository.PackingRepository;

import java.util.List;
import java.util.Locale;

/**
 * Activity presenting the Packing Checklist module for a trip with template application,
 * smart duration auto-suggestions, progress badges (0%, 25%, 50%, 75%, 100%), and real-time Room & Firestore sync.
 */
public class TripPackingActivity extends AppCompatActivity implements PackingAdapter.OnPackingItemListener {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";

    private String tripId;
    private long tripDurationMs = 0L;
    private PackingRepository packingRepository;

    private LinearProgressIndicator progressBar;
    private TextView tvPercent, tvCounter;
    private TextView badgeP0, badgeP25, badgeP50, badgeP75, badgeP100;
    private RecyclerView rvPackingItems;
    private PackingAdapter packingAdapter;
    private ExtendedFloatingActionButton fabAddPackingItem;

    public static Intent newIntent(Context context, String tripId) {
        Intent intent = new Intent(context, TripPackingActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_packing);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        if (tripId == null || tripId.isEmpty()) {
            Toast.makeText(this, "Trip not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        packingRepository = PackingRepository.getInstance(this);

        bindViews();
        loadTripMetadata();
        observePackingData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_packing);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        progressBar = findViewById(R.id.progress_packing);
        tvPercent = findViewById(R.id.tv_packing_percent);
        tvCounter = findViewById(R.id.tv_packing_counter);

        badgeP0 = findViewById(R.id.badge_p0);
        badgeP25 = findViewById(R.id.badge_p25);
        badgeP50 = findViewById(R.id.badge_p50);
        badgeP75 = findViewById(R.id.badge_p75);
        badgeP100 = findViewById(R.id.badge_p100);

        rvPackingItems = findViewById(R.id.rv_packing_items);
        rvPackingItems.setLayoutManager(new LinearLayoutManager(this));
        packingAdapter = new PackingAdapter(this, this);
        rvPackingItems.setAdapter(packingAdapter);

        fabAddPackingItem = findViewById(R.id.fab_add_packing_item);
        fabAddPackingItem.setOnClickListener(v -> {
            AddPackingItemDialogFragment fragment = AddPackingItemDialogFragment.newInstance(tripId);
            fragment.show(getSupportFragmentManager(), "add_packing_dialog");
        });

        Button btnSmartDurationSuggest = findViewById(R.id.btn_smart_duration_suggest);
        btnSmartDurationSuggest.setOnClickListener(v -> {
            packingRepository.applySmartDurationSuggestions(tripId, tripDurationMs, new PackingRepository.PackingCallback() {
                @Override
                public void onSuccess(List<PackingItemEntity> items) {
                    Toast.makeText(TripPackingActivity.this, "Smart duration items added!", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(Exception e) {
                    Toast.makeText(TripPackingActivity.this, "Failed to apply suggestions", Toast.LENGTH_SHORT).show();
                }
            });
        });

        setupTemplateChips();
    }

    private void setupTemplateChips() {
        View chipRoad = findViewById(R.id.chip_tmpl_road);
        View chipBike = findViewById(R.id.chip_tmpl_bike);
        View chipFamily = findViewById(R.id.chip_tmpl_family);
        View chipSolo = findViewById(R.id.chip_tmpl_solo);
        View chipAdventure = findViewById(R.id.chip_tmpl_adventure);
        View chipCamping = findViewById(R.id.chip_tmpl_camping);
        View chipPilgrimage = findViewById(R.id.chip_tmpl_pilgrimage);

        if (chipRoad != null) chipRoad.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_ROAD_TRIP));
        if (chipBike != null) chipBike.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_BIKE_TRIP));
        if (chipFamily != null) chipFamily.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_FAMILY_TRIP));
        if (chipSolo != null) chipSolo.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_SOLO_TRIP));
        if (chipAdventure != null) chipAdventure.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_ADVENTURE));
        if (chipCamping != null) chipCamping.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_CAMPING));
        if (chipPilgrimage != null) chipPilgrimage.setOnClickListener(v -> applyTemplate(PackingItemEntity.TEMPLATE_PILGRIMAGE));
    }

    private void applyTemplate(String templateType) {
        packingRepository.applyTemplate(tripId, templateType, new PackingRepository.PackingCallback() {
            @Override
            public void onSuccess(List<PackingItemEntity> items) {
                Toast.makeText(TripPackingActivity.this, "Applied " + templateType + " template!", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(TripPackingActivity.this, "Failed to apply template", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTripMetadata() {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            TripEntity trip = db.tripDao().getById(tripId);
            if (trip != null) {
                tripDurationMs = trip.durationMs;
            }
        });
    }

    private void observePackingData() {
        packingRepository.getItemsLiveData(tripId).observe(this, items -> {
            if (items != null) {
                packingAdapter.setItems(items);
                updatePackingProgress(items);
            }
        });

        packingRepository.syncChecklistFromFirestore(tripId);
    }

    private void updatePackingProgress(List<PackingItemEntity> items) {
        int total = items.size();
        int completed = 0;

        for (PackingItemEntity item : items) {
            if (item.isCompleted) completed++;
        }

        int percentage = total > 0 ? (completed * 100) / total : 0;
        progressBar.setProgress(percentage);
        tvPercent.setText(percentage + "%");
        tvCounter.setText(String.format(Locale.US, "%d of %d items packed", completed, total));

        // Update progress milestone badges (0%, 25%, 50%, 75%, 100%)
        updateMilestoneBadge(badgeP0, percentage >= 0);
        updateMilestoneBadge(badgeP25, percentage >= 25);
        updateMilestoneBadge(badgeP50, percentage >= 50);
        updateMilestoneBadge(badgeP75, percentage >= 75);
        updateMilestoneBadge(badgeP100, percentage >= 100);
    }

    private void updateMilestoneBadge(TextView badge, boolean isReached) {
        if (badge == null) return;
        if (isReached) {
            badge.setTextColor(Color.parseColor("#10B981"));
        } else {
            badge.setTextColor(Color.parseColor("#64748B"));
        }
    }

    @Override
    public void onItemToggle(PackingItemEntity item, boolean isCompleted) {
        if (item != null) {
            packingRepository.toggleItemCompletion(item.id, isCompleted);
        }
    }

    @Override
    public void onItemDelete(PackingItemEntity item) {
        if (item != null) {
            packingRepository.deleteItem(tripId, item.id);
            Toast.makeText(this, "Item removed", Toast.LENGTH_SHORT).show();
        }
    }
}
