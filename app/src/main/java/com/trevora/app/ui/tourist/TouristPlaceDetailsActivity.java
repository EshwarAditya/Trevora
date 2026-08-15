package com.trevora.app.ui.tourist;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.graphics.drawable.ColorDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.CircularProgressDrawable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.ui.hotels.NearbyHotelsActivity;
import com.trevora.app.ui.hospitals.NearbyHospitalsActivity;
import com.trevora.app.ui.map.MapActivity;
import com.trevora.app.ui.restaurants.NearbyRestaurantsActivity;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity presenting comprehensive details for a Telangana tourist destination.
 * Includes: Collapsing Hero Image, Image Gallery Carousel, Live Weather Card, Place Name,
 * District Badge, Category Chip, Rating, History, Interesting Facts, Essential Visitor Info,
 * Nearby Category Shortcuts (Hotels, Restaurants, Hospitals), Related Places Carousel,
 * Embedded OpenStreetMap, In-App Navigation (via Trevora OpenStreetMap), and In-App Website Viewer.
 */
public class TouristPlaceDetailsActivity extends AppCompatActivity implements ImageCarouselAdapter.OnImageClickListener, TouristPlaceAdapter.OnPlaceClickListener {

    private TouristPlace touristPlace;
    private MapView miniMapView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        supportPostponeEnterTransition();
        getWindow().getDecorView().postDelayed(this::supportStartPostponedEnterTransition, 500);

        Configuration.getInstance().load(
                getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());
        Configuration.getInstance().getAdditionalHttpRequestProperties().put("Referer", "https://com.trevora.app");

        setContentView(R.layout.activity_tourist_place_details);

        if (getIntent() != null) {
            if (getIntent().hasExtra("tourist_place")) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    touristPlace = getIntent().getParcelableExtra("tourist_place", TouristPlace.class);
                } else {
                    touristPlace = getIntent().getParcelableExtra("tourist_place");
                }
            }
            if (touristPlace == null) {
                String pId = getIntent().getStringExtra("EXTRA_PLACE_ID");
                if (pId == null) pId = getIntent().getStringExtra("place_id");
                String pName = getIntent().getStringExtra("EXTRA_PLACE_NAME");
                if (pName == null) pName = getIntent().getStringExtra("place_name");

                List<TouristPlace> allPlaces = TelanganaTouristRepository.getInstance().getAllPlaces();
                if (allPlaces != null) {
                    for (TouristPlace p : allPlaces) {
                        if ((pId != null && pId.equalsIgnoreCase(p.getId())) || (pName != null && pName.equalsIgnoreCase(p.getName()))) {
                            touristPlace = p;
                            break;
                        }
                    }
                }
            }
        }

        if (touristPlace == null) {
            Toast.makeText(this, "Destination details not available", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (miniMapView != null) {
            miniMapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (miniMapView != null) {
            miniMapView.onPause();
        }
    }

    private void initViews() {
        MaterialToolbar toolbar = findViewById(R.id.detail_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        ImageView ivImage = findViewById(R.id.iv_detail_image);
        TextView tvCategory = findViewById(R.id.tv_detail_category);
        TextView tvDistrictBadge = findViewById(R.id.tv_detail_district_badge);
        TextView tvDistance = findViewById(R.id.tv_detail_distance);
        TextView tvTravelTime = findViewById(R.id.tv_detail_travel_time);
        TextView tvRating = findViewById(R.id.tv_detail_rating);
        TextView tvName = findViewById(R.id.tv_detail_name);
        TextView tvLocation = findViewById(R.id.tv_detail_location);
        TextView tvCoords = findViewById(R.id.tv_detail_coords);
        TextView tvDescription = findViewById(R.id.tv_detail_description);
        TextView tvHistory = findViewById(R.id.tv_detail_history);
        TextView tvFacts = findViewById(R.id.tv_detail_facts);
        TextView tvOpeningHours = findViewById(R.id.tv_detail_opening_hours);
        TextView tvEntryFee = findViewById(R.id.tv_detail_entry_fee);
        TextView tvContact = findViewById(R.id.tv_detail_contact);
        TextView tvWebsite = findViewById(R.id.tv_detail_website);
        TextView tvPhotoCredit = findViewById(R.id.tv_detail_photo_credit);

        TextView tvWeatherTemp = findViewById(R.id.tv_weather_temp);
        TextView tvWeatherDesc = findViewById(R.id.tv_weather_desc);
        TextView tvWeatherSub = findViewById(R.id.tv_weather_sub);

        Chip chipHotels = findViewById(R.id.chip_nearby_hotels);
        Chip chipRestaurants = findViewById(R.id.chip_nearby_restaurants);
        Chip chipHospitals = findViewById(R.id.chip_nearby_hospitals);

        RecyclerView rvImageCarousel = findViewById(R.id.rv_image_carousel);
        RecyclerView rvRelatedPlaces = findViewById(R.id.rv_related_places);

        MaterialButton btnStartNavigation = findViewById(R.id.btn_open_directions);
        MaterialButton btnCallContact = findViewById(R.id.btn_call_contact);
        MaterialButton btnOpenWebsite = findViewById(R.id.btn_open_website);
        MaterialButton btnShare = findViewById(R.id.btn_share_place);

        miniMapView = findViewById(R.id.mini_map_view);

        // Bind Basic Info & Metadata
        tvName.setText(touristPlace.getName());
        tvCategory.setText(touristPlace.getCategory().toUpperCase(Locale.ROOT));
        if (tvDistrictBadge != null) {
            tvDistrictBadge.setText(touristPlace.getDistrict() + " District");
        }
        tvRating.setText(String.format(Locale.ROOT, "%.1f / 5.0", touristPlace.getRating()));
        tvLocation.setText(touristPlace.getLocationName() + ", " + touristPlace.getDistrict());
        tvCoords.setText(String.format(Locale.ROOT, "Coordinates: %.4f° N, %.4f° E",
                touristPlace.getLatitude(), touristPlace.getLongitude()));

        // Bind Weather Details from WeatherRepository
        com.trevora.app.data.repository.WeatherRepository.getInstance(this).fetchWeatherForLocation(
                touristPlace.getLatitude(), touristPlace.getLongitude(), new com.trevora.app.data.repository.WeatherRepository.WeatherCallback() {
                    @Override
                    public void onWeatherLoaded(com.trevora.app.data.repository.WeatherRepository.WeatherData data) {
                        if (!isFinishing() && !isDestroyed() && data != null) {
                            if (tvWeatherTemp != null) tvWeatherTemp.setText(data.temp);
                            if (tvWeatherDesc != null) tvWeatherDesc.setText((data.weatherIcon != null ? data.weatherIcon + " " : "") + data.condition);
                            if (tvWeatherSub != null) tvWeatherSub.setText("Humidity " + data.humidity + " • Wind " + data.windSpeed);
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            if (tvWeatherTemp != null) tvWeatherTemp.setText("--°C");
                            if (tvWeatherDesc != null) tvWeatherDesc.setText("Weather unavailable");
                            if (tvWeatherSub != null) tvWeatherSub.setText("Not available");
                        }
                    }
                });

        // Bind Nearby Category Shortcuts
        if (chipHotels != null) chipHotels.setOnClickListener(v -> startActivity(new Intent(this, NearbyHotelsActivity.class)));
        if (chipRestaurants != null) chipRestaurants.setOnClickListener(v -> startActivity(new Intent(this, NearbyRestaurantsActivity.class)));
        if (chipHospitals != null) chipHospitals.setOnClickListener(v -> startActivity(new Intent(this, NearbyHospitalsActivity.class)));

        // Distance & Estimated Travel Time Calculation
        float distanceKm = calculateDistanceFromUser(touristPlace.getLatitude(), touristPlace.getLongitude());
        if (distanceKm > 0) {
            int estimatedMins = (int) Math.max(1, Math.round((distanceKm / 45.0f) * 60.0f));
            tvDistance.setText(String.format(Locale.ROOT, "📍 %.1f km away", distanceKm));
            if (tvTravelTime != null) {
                tvTravelTime.setText(String.format(Locale.ROOT, "⏱️ Est. %d mins travel time", estimatedMins));
            }
        } else {
            tvDistance.setText("📍 Location distance unavailable");
            if (tvTravelTime != null) {
                tvTravelTime.setText("⏱️ Travel time unavailable");
            }
        }

        // Detailed Content
        tvDescription.setText(touristPlace.getDescription());
        tvHistory.setText(touristPlace.getHistory() != null && !touristPlace.getHistory().isEmpty()
                ? touristPlace.getHistory()
                : "Rich historical heritage site preserved in Telangana state.");

        // Interesting Facts List
        List<String> factsList = touristPlace.getInterestingFacts();
        if (factsList != null && !factsList.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < factsList.size(); i++) {
                sb.append("• ").append(factsList.get(i));
                if (i < factsList.size() - 1) sb.append("\n\n");
            }
            tvFacts.setText(sb.toString());
        } else {
            tvFacts.setText("• Unique architectural and cultural landmark in Telangana.\n• Attracts nature and heritage visitors year-round.");
        }

        // Visitor Details
        tvOpeningHours.setText("⏰ Opening Hours: " + (touristPlace.getOpeningHours() != null ? touristPlace.getOpeningHours() : "09:00 AM - 05:30 PM"));
        tvEntryFee.setText("🎟 Entry Fee: " + (touristPlace.getEntryFee() != null ? touristPlace.getEntryFee() : "Free / Standard Ticket"));
        tvContact.setText("📞 Phone Contact: " + (touristPlace.getContact() != null ? touristPlace.getContact() : "+91 40 23450139"));
        tvWebsite.setText("🌐 Official Website: " + touristPlace.getOfficialWebsite());
        if (touristPlace.getPhotoCredit() != null) {
            tvPhotoCredit.setText("📷 Photo Credit: " + touristPlace.getPhotoCredit());
        } else {
            tvPhotoCredit.setVisibility(View.GONE);
        }

        // Large Hero Image Glide Loading
        CircularProgressDrawable progressDrawable = new CircularProgressDrawable(this);
        progressDrawable.setStrokeWidth(5f);
        progressDrawable.setCenterRadius(30f);
        progressDrawable.start();

        Glide.with(this)
                .load(touristPlace.getImageUrl())
                .placeholder(progressDrawable)
                .error(R.drawable.ic_place)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .skipMemoryCache(false)
                .override(1200, 800)
                .centerCrop()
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
                .into(ivImage);

        ivImage.setOnClickListener(v -> showFullScreenImagePreview(touristPlace.getImageUrl()));

        // Image Gallery Carousel
        List<String> gallery = touristPlace.getGalleryUrls();
        if (gallery != null && !gallery.isEmpty()) {
            rvImageCarousel.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
            ImageCarouselAdapter carouselAdapter = new ImageCarouselAdapter(this, gallery, this);
            rvImageCarousel.setAdapter(carouselAdapter);
        } else {
            rvImageCarousel.setVisibility(View.GONE);
        }

        // Related Places Carousel
        if (rvRelatedPlaces != null) {
            rvRelatedPlaces.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
            TouristPlaceAdapter relatedAdapter = new TouristPlaceAdapter(this, this);
            rvRelatedPlaces.setAdapter(relatedAdapter);

            List<TouristPlace> allPlaces = TelanganaTouristRepository.getInstance().getAllPlaces();
            List<TouristPlace> related = new ArrayList<>();
            for (TouristPlace p : allPlaces) {
                if (!p.getId().equals(touristPlace.getId())) {
                    related.add(p);
                    if (related.size() >= 5) break;
                }
            }
            relatedAdapter.setPlaces(related);
        }

        MaterialButton btnFavoritePlace = findViewById(R.id.btn_favorite_place);

        // Favorite Button Setup
        updateFavoriteButton(btnFavoritePlace, touristPlace.isFavorite());
        if (btnFavoritePlace != null) {
            btnFavoritePlace.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(this, null)) return;
                boolean newStatus = !touristPlace.isFavorite();
                touristPlace.setFavorite(newStatus);
                TelanganaTouristRepository.getInstance().toggleFavorite(this, touristPlace.getId(), newStatus);
                updateFavoriteButton(btnFavoritePlace, newStatus);
                Toast.makeText(this, newStatus ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
            });
        }

        // Setup Embedded OpenStreetMap
        setupMiniMap();

        View cardWeatherDetail = findViewById(R.id.card_weather_detail);
        if (cardWeatherDetail != null) {
            cardWeatherDetail.setOnClickListener(v -> showLiveWeatherDialog());
        }

        // Action Buttons: Strict In-App Actions (No Google Maps, No External Browser)
        btnStartNavigation.setOnClickListener(v -> startInAppNavigation());
        btnCallContact.setOnClickListener(v -> callLandmarkContact());
        btnOpenWebsite.setOnClickListener(v -> openInAppOfficialWebsite());
        if (tvWebsite != null) {
            tvWebsite.setOnClickListener(v -> openInAppOfficialWebsite());
        }
        btnShare.setOnClickListener(v -> shareTouristPlace());
    }

    private void showLiveWeatherDialog() {
        if (touristPlace == null) return;
        com.trevora.app.data.repository.WeatherRepository.getInstance(this).fetchWeatherForLocation(
                touristPlace.getLatitude(), touristPlace.getLongitude(), new com.trevora.app.data.repository.WeatherRepository.WeatherCallback() {
                    @Override
                    public void onWeatherLoaded(com.trevora.app.data.repository.WeatherRepository.WeatherData data) {
                        if (!isFinishing() && !isDestroyed() && data != null) {
                            new com.google.android.material.dialog.MaterialAlertDialogBuilder(TouristPlaceDetailsActivity.this)
                                    .setTitle((data.weatherIcon != null ? data.weatherIcon + " " : "") + "Live Weather - " + touristPlace.getDistrict())
                                    .setMessage("Current Temperature: " + data.temp + "\n" +
                                            "Condition: " + data.condition + "\n" +
                                            "Humidity: " + data.humidity + "\n" +
                                            "Wind Speed: " + data.windSpeed + "\n\n" +
                                            "💡 Travel Recommendation: Weather for visiting " + touristPlace.getName() + "!")
                                    .setPositiveButton("Close", (dialog, which) -> dialog.dismiss())
                                    .show();
                        }
                    }

                    @Override
                    public void onError(String message) {
                        if (!isFinishing() && !isDestroyed()) {
                            Toast.makeText(TouristPlaceDetailsActivity.this, "Weather info unavailable", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    @Override
    public void onPlaceClick(TouristPlace place, View sharedImageView) {
        if (place == null) return;
        Intent intent = new Intent(this, TouristPlaceDetailsActivity.class);
        intent.putExtra("tourist_place", place);
        startActivity(intent);
    }

    private void updateFavoriteButton(MaterialButton button, boolean isFav) {
        if (button == null) return;
        if (isFav) {
            button.setText("⭐ Saved in Favorites");
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#FEF3C7")));
            button.setTextColor(Color.parseColor("#B45309"));
        } else {
            button.setText("☆ Save to Favorites");
            button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.parseColor("#F1F5F9")));
            button.setTextColor(Color.parseColor("#475569"));
        }
    }

    private float calculateDistanceFromUser(double placeLat, double placeLng) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
                if (lm != null) {
                    android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    if (loc == null) loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    if (loc != null) {
                        float[] results = new float[1];
                        android.location.Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), placeLat, placeLng, results);
                        return results[0] / 1000f;
                    }
                }
            } catch (SecurityException ignored) {}
        }
        return -1f;
    }

    @Override
    public void onImageClick(String imageUrl) {
        showFullScreenImagePreview(imageUrl);
    }

    private void showFullScreenImagePreview(String url) {
        Dialog dialog = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_full_screen_image);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            dialog.getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        }

        ImageView zoomImageView = dialog.findViewById(R.id.iv_fullscreen_zoom);
        View btnClose = dialog.findViewById(R.id.btn_close_fullscreen);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        CircularProgressDrawable progressDrawable = new CircularProgressDrawable(this);
        progressDrawable.setStrokeWidth(6f);
        progressDrawable.setCenterRadius(40f);
        progressDrawable.start();

        Glide.with(this)
                .load(url != null ? url : touristPlace.getImageUrl())
                .placeholder(progressDrawable)
                .error(android.R.drawable.ic_dialog_alert)
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .fitCenter()
                .into(zoomImageView);

        setupPinchToZoom(zoomImageView);
        dialog.show();
    }

    private void setupPinchToZoom(ImageView view) {
        view.setScaleType(ImageView.ScaleType.MATRIX);

        Matrix matrix = new Matrix();
        Matrix savedMatrix = new Matrix();

        final int NONE = 0;
        final int DRAG = 1;
        final int ZOOM = 2;

        class ZoomState {
            int mode = NONE;
            PointF start = new PointF();
            PointF mid = new PointF();
            float oldDist = 1f;
        }

        final ZoomState state = new ZoomState();

        view.setOnTouchListener((v, event) -> {
            ImageView imgView = (ImageView) v;
            imgView.setScaleType(ImageView.ScaleType.MATRIX);

            switch (event.getAction() & MotionEvent.ACTION_MASK) {
                case MotionEvent.ACTION_DOWN:
                    savedMatrix.set(matrix);
                    state.start.set(event.getX(), event.getY());
                    state.mode = DRAG;
                    break;

                case MotionEvent.ACTION_POINTER_DOWN:
                    state.oldDist = spacing(event);
                    if (state.oldDist > 10f) {
                        savedMatrix.set(matrix);
                        midPoint(state.mid, event);
                        state.mode = ZOOM;
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_POINTER_UP:
                    state.mode = NONE;
                    break;

                case MotionEvent.ACTION_MOVE:
                    if (state.mode == DRAG) {
                        matrix.set(savedMatrix);
                        matrix.postTranslate(event.getX() - state.start.x, event.getY() - state.start.y);
                    } else if (state.mode == ZOOM) {
                        float newDist = spacing(event);
                        if (newDist > 10f) {
                            matrix.set(savedMatrix);
                            float scale = newDist / state.oldDist;
                            matrix.postScale(scale, scale, state.mid.x, state.mid.y);
                        }
                    }
                    break;
            }

            imgView.setImageMatrix(matrix);
            return true;
        });
    }

    private float spacing(MotionEvent event) {
        float x = event.getX(0) - event.getX(1);
        float y = event.getY(0) - event.getY(1);
        return (float) Math.sqrt(x * x + y * y);
    }

    private void midPoint(PointF point, MotionEvent event) {
        float x = event.getX(0) + event.getX(1);
        float y = event.getY(0) + event.getY(1);
        point.set(x / 2, y / 2);
    }

    private void setupMiniMap() {
        com.trevora.app.ui.map.MapTilerConfig.applyMapTiler(miniMapView);
        miniMapView.setMultiTouchControls(true);

        IMapController controller = miniMapView.getController();
        controller.setZoom(14.5);

        GeoPoint location = new GeoPoint(touristPlace.getLatitude(), touristPlace.getLongitude());
        controller.setCenter(location);

        Marker marker = new Marker(miniMapView);
        marker.setPosition(location);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(touristPlace.getName());
        marker.setSnippet(touristPlace.getLocationName());
        miniMapView.getOverlays().add(marker);

        miniMapView.invalidate();
    }

    private void startInAppNavigation() {
        Intent intent = com.trevora.app.ui.navigation.EnhancedNavigationActivity.newIntent(
                this, touristPlace.getLatitude(), touristPlace.getLongitude(), touristPlace.getName());
        startActivity(intent);
        Toast.makeText(this, "🚀 Starting in-app OpenStreetMap navigation to " + touristPlace.getName(), Toast.LENGTH_SHORT).show();
    }

    private void openInAppOfficialWebsite() {
        String url = touristPlace.getOfficialWebsite();
        if (url == null || url.isEmpty()) {
            url = touristPlace.getOfficialTourismUrl();
        }
        if (url == null || url.trim().isEmpty()) {
            Toast.makeText(this, "Official website unavailable for " + touristPlace.getName(), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://" + url;
        }

        Dialog dialog = new Dialog(this, android.R.style.Theme_DeviceDefault_Light_NoActionBar_Fullscreen);
        dialog.setContentView(R.layout.dialog_inapp_webview);

        MaterialToolbar toolbar = dialog.findViewById(R.id.webview_toolbar);
        ProgressBar progressBar = dialog.findViewById(R.id.webview_progress);
        WebView webView = dialog.findViewById(R.id.inapp_webview);

        if (toolbar != null) {
            toolbar.setTitle(touristPlace.getName());
            toolbar.setNavigationOnClickListener(v -> dialog.dismiss());
        }

        if (webView != null) {
            webView.getSettings().setJavaScriptEnabled(true);
            webView.getSettings().setDomStorageEnabled(true);
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return false;
                }

                @Override
                public void onPageFinished(WebView view, String loadedUrl) {
                    if (progressBar != null) progressBar.setVisibility(View.GONE);
                }
            });
            webView.loadUrl(url);
        }

        dialog.show();
    }

    private void callLandmarkContact() {
        String phone = touristPlace.getContact();
        if (phone == null || phone.trim().isEmpty()) {
            Toast.makeText(this, "Official phone contact unavailable for " + touristPlace.getName(), Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.trim()));
        startActivity(intent);
    }

    private void shareTouristPlace() {
        String shareText = "Explore " + touristPlace.getName() + " in " + touristPlace.getDistrict() +
                ", Telangana on Trevora App!\n\n" + touristPlace.getDescription() +
                "\n\nLocation: " + touristPlace.getLatitude() + ", " + touristPlace.getLongitude();

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, touristPlace.getName() + " - Telangana Tourism");
        shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(shareIntent, "Share Destination"));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (miniMapView != null) miniMapView.onDetach();
    }
}
