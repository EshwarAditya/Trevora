package com.trevora.app.ui.calendar;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Environment;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.repository.PhotoRepository;
import com.trevora.app.trip.TripRepository;
import com.trevora.app.ui.map.MarkerIconHelper;
import com.trevora.app.ui.map.MarkerAnimator;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TripDetailsActivity extends AppCompatActivity implements PhotoAdapter.OnPhotoClickListener {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";

    private String tripId;
    private TripEntity currentTrip;
    private TripRepository tripRepository;
    private PhotoRepository photoRepository;
    private com.trevora.app.data.repository.TimelineRepository timelineRepository;

    private Uri tempCameraUri;
    private String pendingCaption = "";

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    uploadSelectedPhoto(uri, pendingCaption);
                }
            });

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && tempCameraUri != null) {
                    uploadSelectedPhoto(tempCameraUri, pendingCaption);
                }
            });

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    launchCameraIntent();
                } else {
                    Toast.makeText(this, "Camera permission required to take photos", Toast.LENGTH_SHORT).show();
                }
            });

    // Views
    private ImageView ivHeroImage;
    private Toolbar toolbar;
    private TextView tvTitle, tvSubtitle;
    private RatingBar ratingBar;
    private TextView tvRatingScore;
    private ChipGroup chipGroupTags;
    private Button btnAddTag;

    private TextView tvDistance, tvDuration, tvSpeed;
    private MapView mapView;
    private Polyline routePolyline;

    private Button btnAddPhoto, btnAddNote, btnEditDescription, btnAddTimeline, btnAddExpense, btnPackingChecklist, btnTripSummary;
    private RecyclerView rvPhotos;
    private PhotoAdapter photoAdapter;

    private TextView tvNotesContent, tvDescriptionContent;
    private RecyclerView rvTimeline;
    private TimelineAdapter timelineAdapter;

    private FloatingActionButton fabFavorite;

    public static Intent newIntent(Context context, String tripId) {
        Intent intent = new Intent(context, TripDetailsActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        supportPostponeEnterTransition();
        getWindow().getDecorView().postDelayed(this::supportStartPostponedEnterTransition, 500);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        setContentView(R.layout.activity_trip_details);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        if (tripId == null || tripId.isEmpty()) {
            Toast.makeText(this, "Trip not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tripRepository = TripRepository.getInstance(this);
        photoRepository = PhotoRepository.getInstance();
        timelineRepository = com.trevora.app.data.repository.TimelineRepository.getInstance(this);

        bindViews();
        setupMap();
        loadTripData();
    }

    private void bindViews() {
        ivHeroImage = findViewById(R.id.iv_hero_image);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("");
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvTitle = findViewById(R.id.tv_detail_title);
        tvSubtitle = findViewById(R.id.tv_detail_subtitle);
        ratingBar = findViewById(R.id.rating_bar_trip);
        tvRatingScore = findViewById(R.id.tv_rating_score);
        chipGroupTags = findViewById(R.id.chip_group_tags);
        btnAddTag = findViewById(R.id.btn_add_tag);

        tvDistance = findViewById(R.id.tv_detail_distance);
        tvDuration = findViewById(R.id.tv_detail_duration);
        tvSpeed = findViewById(R.id.tv_detail_speed);

        mapView = findViewById(R.id.map_view_detail);

        btnAddPhoto = findViewById(R.id.btn_add_photo);
        btnAddNote = findViewById(R.id.btn_add_note);
        btnEditDescription = findViewById(R.id.btn_edit_description);
        btnAddTimeline = findViewById(R.id.btn_add_timeline);
        btnAddExpense = findViewById(R.id.btn_add_expense);
        btnPackingChecklist = findViewById(R.id.btn_packing_checklist);
        btnTripSummary = findViewById(R.id.btn_trip_summary);

        rvPhotos = findViewById(R.id.rv_photos);
        rvPhotos.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        photoAdapter = new PhotoAdapter(this, this);
        rvPhotos.setAdapter(photoAdapter);

        tvNotesContent = findViewById(R.id.tv_notes_content);
        tvDescriptionContent = findViewById(R.id.tv_description_content);

        rvTimeline = findViewById(R.id.rv_timeline);
        rvTimeline.setLayoutManager(new LinearLayoutManager(this));
        timelineAdapter = new TimelineAdapter(this);
        rvTimeline.setAdapter(timelineAdapter);

        fabFavorite = findViewById(R.id.fab_favorite_detail);

        // Interactive Event Listeners
        ratingBar.setOnRatingBarChangeListener((ratingBar, rating, fromUser) -> {
            if (fromUser && currentTrip != null) {
                currentTrip.rating = rating;
                tvRatingScore.setText(String.format(Locale.US, "%.1f / 5.0", rating));
                saveTripChanges();
            }
        });

        btnAddTag.setOnClickListener(v -> promptAddTag());
        btnAddPhoto.setOnClickListener(v -> promptAddPhotoWithCaption());
        btnAddNote.setOnClickListener(v -> promptAddNote());
        btnEditDescription.setOnClickListener(v -> promptEditDescription());
        btnAddTimeline.setOnClickListener(v -> promptAddTimelineMilestone());
        if (btnAddExpense != null) {
            btnAddExpense.setOnClickListener(v ->
                    startActivity(com.trevora.app.ui.expense.TripExpensesActivity.newIntent(this, tripId)));
        }
        if (btnPackingChecklist != null) {
            btnPackingChecklist.setOnClickListener(v ->
                    startActivity(com.trevora.app.ui.packing.TripPackingActivity.newIntent(this, tripId)));
        }
        if (btnTripSummary != null) {
            btnTripSummary.setOnClickListener(v ->
                    startActivity(com.trevora.app.ui.summary.TripSummaryActivity.newIntent(this, tripId)));
        }
        Button btnTripReplay = findViewById(R.id.btn_trip_replay);
        if (btnTripReplay != null) {
            btnTripReplay.setOnClickListener(v ->
                    startActivity(com.trevora.app.ui.replay.TripReplayActivity.newIntent(this, tripId)));
        }
        Button btnTripPrep = findViewById(R.id.btn_trip_prep);
        if (btnTripPrep != null) {
            btnTripPrep.setOnClickListener(v -> {
                Intent intent = new Intent(this, com.trevora.app.ui.map.TripPreparationActivity.class);
                intent.putExtra("extra_trip_id", tripId);
                startActivity(intent);
            });
        }

        fabFavorite.setOnClickListener(v -> {
            if (currentTrip != null) {
                currentTrip.isFavorite = !currentTrip.isFavorite;
                updateFavoriteFabIcon();
                saveTripChanges();
            }
        });
    }

    private void setupMap() {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(13.0);

        routePolyline = new Polyline(mapView);
        routePolyline.setColor(0xFF1976D2);
        routePolyline.setWidth(8f);
        mapView.getOverlays().add(routePolyline);
    }

    private void loadTripData() {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            currentTrip = db.tripDao().getById(tripId);
            runOnUiThread(() -> {
                if (currentTrip != null) {
                    populateUi(currentTrip);
                    observeTimelineEvents();
                } else {
                    Toast.makeText(this, "Trip details not found", Toast.LENGTH_SHORT).show();
                    finish();
                }
            });
        });
    }

    private void observeTimelineEvents() {
        if (tripId == null) return;
        timelineRepository.getTimelineLiveData(tripId).observe(this, entities -> {
            if (entities != null && !entities.isEmpty()) {
                timelineAdapter.setTimelineEntities(entities);
            }
        });
        timelineRepository.syncTimelineFromFirestore(tripId, null);
    }

    private void populateUi(TripEntity trip) {
        tvTitle.setText(trip.title != null ? trip.title : "Untitled Trip");
        tvSubtitle.setText(String.format("%s • %s",
                trip.destination != null ? trip.destination : "Destination",
                trip.dateString != null ? trip.dateString : "Today"));

        ratingBar.setRating(trip.rating > 0 ? trip.rating : 5.0f);
        tvRatingScore.setText(String.format(Locale.US, "%.1f / 5.0", trip.rating > 0 ? trip.rating : 5.0f));

        tvDistance.setText(String.format(Locale.US, "%.2f km", trip.distanceKm));
        tvDuration.setText(formatDuration(trip.durationMs));
        tvSpeed.setText(String.format(Locale.US, "%.1f km/h", trip.avgSpeed));

        tvDescriptionContent.setText(trip.description != null && !trip.description.isEmpty()
                ? trip.description
                : "No detailed description available. Tap Edit to add a full trip narrative.");

        updateFavoriteFabIcon();
        renderTags(trip.tagsJson);
        renderPhotos(trip);
        renderNotes(trip);
        renderTimeline(trip);
        renderMapRoute(trip);
    }

    private void updateFavoriteFabIcon() {
        if (currentTrip != null && fabFavorite != null) {
            fabFavorite.setImageResource(currentTrip.isFavorite
                    ? android.R.drawable.btn_star_big_on
                    : android.R.drawable.btn_star_big_off);
        }
    }

    private void renderTags(String tagsJson) {
        chipGroupTags.removeAllViews();
        List<String> tags = parseJsonStringArray(tagsJson);
        if (tags.isEmpty()) {
            tags.add("#Travel");
            tags.add("#Roadtrip");
        }
        for (String tag : tags) {
            Chip chip = new Chip(this);
            chip.setText(tag.startsWith("#") ? tag : "#" + tag);
            chip.setChipBackgroundColorResource(android.R.color.white);
            chip.setChipStrokeWidth(1.5f);
            chipGroupTags.addView(chip);
        }
    }

    private void renderPhotos(TripEntity trip) {
        List<String> photoUrls = parseJsonStringArray(trip.photosJson);
        photoAdapter.setPhotos(photoUrls);

        if (!photoUrls.isEmpty()) {
            Glide.with(this)
                    .load(photoUrls.get(0))
                    .listener(new com.bumptech.glide.request.RequestListener<android.graphics.drawable.Drawable>() {
                        @Override
                        public boolean onLoadFailed(@androidx.annotation.Nullable com.bumptech.glide.load.engine.GlideException e, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                            supportStartPostponedEnterTransition();
                            return false;
                        }

                        @Override
                        public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, com.bumptech.glide.request.target.Target<android.graphics.drawable.Drawable> target, com.bumptech.glide.load.DataSource dataSource, boolean isFirstResource) {
                            supportStartPostponedEnterTransition();
                            return false;
                        }
                    })
                    .into(ivHeroImage);
        } else {
            supportStartPostponedEnterTransition();
        }
    }

    private void renderNotes(TripEntity trip) {
        if (trip.notesJson != null && !trip.notesJson.isEmpty() && !trip.notesJson.equals("[]")) {
            List<String> notesList = new ArrayList<>();
            try {
                JSONArray arr = new JSONArray(trip.notesJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    notesList.add("• " + obj.optString("text", ""));
                }
            } catch (Exception ignored) {}

            if (!notesList.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (String n : notesList) {
                    sb.append(n).append("\n\n");
                }
                tvNotesContent.setText(sb.toString().trim());
                return;
            }
        }

        tvNotesContent.setText(trip.notes != null && !trip.notes.isEmpty()
                ? trip.notes
                : "No journal notes recorded yet.");
    }

    private void renderTimeline(TripEntity trip) {
        List<TimelineItem> items = new ArrayList<>();
        if (trip.timelineJson != null && !trip.timelineJson.isEmpty() && !trip.timelineJson.equals("[]")) {
            try {
                JSONArray arr = new JSONArray(trip.timelineJson);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    items.add(new TimelineItem(
                            obj.optString("time", "10:00 AM"),
                            obj.optString("title", "Milestone"),
                            obj.optString("description", ""),
                            obj.optString("type", "CHECKPOINT")
                    ));
                }
            } catch (Exception ignored) {}
        }

        if (items.isEmpty()) {
            items.add(new TimelineItem("09:00 AM", "Trip Started", "Departed towards " + (trip.destination != null ? trip.destination : "Destination"), "START"));
            items.add(new TimelineItem("11:30 AM", "Scenic Viewpoint", "Stopped for photos and rest checkpoint.", "CHECKPOINT"));
            items.add(new TimelineItem("02:00 PM", "Trip Completed", "Arrived safely. Total distance: " + String.format(Locale.US, "%.2f km", trip.distanceKm), "END"));
        }

        timelineAdapter.setItems(items);
    }

    private void renderMapRoute(TripEntity trip) {
        if (trip == null || mapView == null) return;

        for (org.osmdroid.views.overlay.Overlay o : new ArrayList<>(mapView.getOverlays())) {
            if (o instanceof Marker) {
                mapView.getOverlays().remove(o);
            }
        }

        if (trip.coordinatesJson != null && !trip.coordinatesJson.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(trip.coordinatesJson);
                List<GeoPoint> pts = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject obj = arr.getJSONObject(i);
                    double lat = obj.has("latitude") ? obj.getDouble("latitude") : obj.getDouble("lat");
                    double lon = obj.has("longitude") ? obj.getDouble("longitude") : obj.getDouble("lon");
                    pts.add(new GeoPoint(lat, lon));
                }
                if (!pts.isEmpty()) {
                    routePolyline.setPoints(pts);

                    // Add Start Pin
                    Marker startMarker = new Marker(mapView);
                    startMarker.setPosition(pts.get(0));
                    startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    startMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
                    startMarker.setInfoWindow(null);
                    startMarker.setOnMarkerClickListener((m, map) -> {
                        MarkerAnimator.animateMarkerBounce(m, map);
                        return true;
                    });
                    mapView.getOverlays().add(startMarker);
                    MarkerAnimator.animateMarkerDrop(startMarker, mapView);

                    // Add End Pin (Completed or Favorite Trip)
                    Marker endMarker = new Marker(mapView);
                    endMarker.setPosition(pts.get(pts.size() - 1));
                    endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    MarkerIconHelper.MarkerType endType = trip.isFavorite
                            ? MarkerIconHelper.MarkerType.FAVORITE_TRIP
                            : MarkerIconHelper.MarkerType.COMPLETED_TRIP;
                    endMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, endType, false));
                    endMarker.setInfoWindow(null);
                    endMarker.setOnMarkerClickListener((m, map) -> {
                        MarkerAnimator.animateMarkerBounce(m, map);
                        return true;
                    });
                    mapView.getOverlays().add(endMarker);
                    MarkerAnimator.animateMarkerDrop(endMarker, mapView);

                    mapView.getController().setZoom(14.0);
                    mapView.getController().setCenter(pts.get(0));
                    mapView.invalidate();
                }
            } catch (Exception ignored) {}
        }
    }

    private void promptAddTag() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Trip Tag");
        final EditText input = new EditText(this);
        input.setHint("#Roadtrip, #Family, #Adventure");
        builder.setView(input);
        builder.setPositiveButton("Add", (dialog, which) -> {
            String tag = input.getText().toString().trim();
            if (!tag.isEmpty()) {
                if (!tag.startsWith("#")) tag = "#" + tag;
                List<String> tags = parseJsonStringArray(currentTrip.tagsJson);
                tags.add(tag);
                currentTrip.tagsJson = new JSONArray(tags).toString();
                renderTags(currentTrip.tagsJson);
                saveTripChanges();
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void promptAddPhotoWithCaption() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Trip Photo");

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_trip, null);
        EditText etUrl = view.findViewById(R.id.et_edit_title);
        EditText etCaption = view.findViewById(R.id.et_edit_description);
        etUrl.setVisibility(View.GONE);
        etCaption.setHint("Photo Caption (e.g. Sunset view over the hills)");
        builder.setView(view);

        builder.setPositiveButton("🖼️ Gallery", (dialog, which) -> {
            pendingCaption = etCaption.getText().toString().trim();
            launchPhotoPicker();
        });

        builder.setNeutralButton("📸 Camera", (dialog, which) -> {
            pendingCaption = etCaption.getText().toString().trim();
            checkCameraPermissionAndLaunch();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void launchPhotoPicker() {
        try {
            photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        } catch (Exception e) {
            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            startActivityForResult(Intent.createChooser(intent, "Select Trip Photo"), 1001);
        }
    }

    private void checkCameraPermissionAndLaunch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraIntent();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraIntent() {
        try {
            File picturesDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            File imageFile = new File(picturesDir, "trip_photo_" + System.currentTimeMillis() + ".jpg");
            tempCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", imageFile);
            cameraLauncher.launch(tempCameraUri);
        } catch (Exception e) {
            Toast.makeText(this, "Failed to launch camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1001 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            uploadSelectedPhoto(data.getData(), pendingCaption);
        }
    }

    private void uploadSelectedPhoto(Uri photoUri, String caption) {
        Toast.makeText(this, "Uploading photo to Firebase Storage...", Toast.LENGTH_SHORT).show();
        photoRepository.uploadAndAttachPhoto(this, tripId, photoUri, caption, new PhotoRepository.PhotoUploadCallback() {
            @Override
            public void onSuccess(String photoUrl, String caption) {
                runOnUiThread(() -> {
                    Toast.makeText(TripDetailsActivity.this, "Photo uploaded & added to trip!", Toast.LENGTH_SHORT).show();
                    if (timelineRepository != null) {
                        timelineRepository.recordPhotoCaptured(tripId, photoUrl, caption, 0, 0, 0, null);
                    }
                    loadTripData();
                });
            }

            @Override
            public void onError(Exception e) {
                runOnUiThread(() -> Toast.makeText(TripDetailsActivity.this, "Upload failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void promptAddNote() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Journal Note");
        final EditText input = new EditText(this);
        input.setHint("Write your trip note entry here...");
        builder.setView(input);
        builder.setPositiveButton("Save Note", (dialog, which) -> {
            String noteText = input.getText().toString().trim();
            if (!noteText.isEmpty()) {
                try {
                    JSONArray arr = (currentTrip.notesJson != null && !currentTrip.notesJson.isEmpty())
                            ? new JSONArray(currentTrip.notesJson) : new JSONArray();
                    JSONObject noteObj = new JSONObject();
                    noteObj.put("text", noteText);
                    noteObj.put("timestampMs", System.currentTimeMillis());
                    arr.put(noteObj);
                    currentTrip.notesJson = arr.toString();
                    renderNotes(currentTrip);
                    saveTripChanges();

                    if (timelineRepository != null) {
                        timelineRepository.recordNoteAdded(tripId, noteText, 0, 0, 0, null);
                    }
                } catch (Exception ignored) {}
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void promptEditDescription() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Edit Trip Description & Narrative");
        final EditText input = new EditText(this);
        input.setText(currentTrip.description);
        builder.setView(input);
        builder.setPositiveButton("Save Description", (dialog, which) -> {
            String desc = input.getText().toString().trim();
            currentTrip.description = desc;
            tvDescriptionContent.setText(desc);
            saveTripChanges();
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void promptAddTimelineMilestone() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Timeline Milestone");
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_trip, null);
        EditText etTitle = view.findViewById(R.id.et_edit_title);
        EditText etDesc = view.findViewById(R.id.et_edit_description);
        etTitle.setHint("Milestone Title (e.g. Arrived at Fort)");
        etDesc.setHint("Milestone Description (e.g. Explored ancient architecture)");
        builder.setView(view);

        builder.setPositiveButton("Add Milestone", (dialog, which) -> {
            String title = etTitle.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();
            if (!title.isEmpty()) {
                try {
                    JSONArray arr = (currentTrip.timelineJson != null && !currentTrip.timelineJson.isEmpty())
                            ? new JSONArray(currentTrip.timelineJson) : new JSONArray();
                    JSONObject obj = new JSONObject();
                    obj.put("time", "Today");
                    obj.put("title", title);
                    obj.put("description", desc);
                    obj.put("type", "CHECKPOINT");
                    arr.put(obj);
                    currentTrip.timelineJson = arr.toString();
                    renderTimeline(currentTrip);
                    saveTripChanges();

                    if (timelineRepository != null) {
                        timelineRepository.recordArrivalAtPlace(tripId, title, desc, 0, 0, 0, null);
                    }
                } catch (Exception ignored) {}
            }
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void promptAddExpense() {
        startActivity(com.trevora.app.ui.expense.TripExpensesActivity.newIntent(this, tripId));
    }

    private void saveTripChanges() {
        if (currentTrip == null) return;
        AppDatabase.getDatabaseExecutor().execute(() -> {
            AppDatabase db = AppDatabase.getInstance(getApplicationContext());
            db.tripDao().update(currentTrip);
            tripRepository.updateTripDetails(currentTrip.id, currentTrip.title, currentTrip.description, null);
        });
    }

    @Override
    public void onPhotoClick(String photoUrl) {
        // Show full screen dialog preview
        android.app.Dialog dialog = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.setContentView(R.layout.dialog_full_screen_image);
        ImageView ivZoom = dialog.findViewById(R.id.iv_fullscreen_zoom);
        ImageView btnClose = dialog.findViewById(R.id.btn_close_fullscreen);

        if (ivZoom != null) {
            Glide.with(this).load(photoUrl).into(ivZoom);
        }
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }
        dialog.show();
    }

    private List<String> parseJsonStringArray(String jsonStr) {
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

    private String formatDuration(long ms) {
        long seconds = ms / 1000;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs);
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

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mapView != null) mapView.onDetach();
    }
}
