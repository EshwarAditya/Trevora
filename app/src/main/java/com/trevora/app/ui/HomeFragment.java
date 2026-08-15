package com.trevora.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.trip.TripRepository;
import com.trevora.app.ui.analytics.AnalyticsActivity;
import com.trevora.app.ui.calendar.TripDetailsActivity;
import com.trevora.app.ui.map.MapActivity;
import com.trevora.app.ui.tourist.TouristPlaceAdapter;
import com.trevora.app.ui.tourist.TouristPlaceDetailsActivity;
import com.trevora.app.ui.tourist.TouristPlacesActivity;
import com.trevora.app.ui.proximity.TouristAlertSettingsActivity;
import com.trevora.app.MainActivity;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Modern Material Design 3 Dashboard Fragment featuring Welcome Banner, Current Weather,
 * Location Badge, Quick Actions, 2x2 Summary Statistics Grid, Recent Trips Carousel,
 * Nearby Destinations Carousel, Featured Telangana Destination Card, Travel Tips Card,
 * and Recently Visited Landmarks Timeline.
 */
public class HomeFragment extends Fragment implements RecentTripsAdapter.OnTripCardClickListener, TouristPlaceAdapter.OnPlaceClickListener {

    private TextView tvGreetingTime, tvUserDisplayName, tvCurrentLocation;
    private TextView tvWeatherTemp, tvWeatherCondition;

    private View cardTravelPhotoHero;
    private ImageView ivFeaturedTravelPhoto;
    private TextView tvTravelPhotoTitle, tvTravelPhotoSubtitle;

    private View layoutWelcomeEmptyState, layoutStatsDashboard, layoutRecentTripsSection, cardFeaturedDestination, cardTravelDiary;
    private View btnStartTrip, btnContinueTrip, btnExploreDestinations, btnTravelCalendar, btnEmptyStartTrip, btnTripPrepHome, btnDiaryContinue;

    private TextView tvStatTotalTrips, tvStatTotalDistance, tvStatTotalPhotos, tvStatFavDestination, tvStatMonthly;
    private TextView tvRecentlyVisitedList, tvViewAllPlaces, tvViewAllTrips, tvDiaryDate, tvDiaryTripName, tvDiaryDescription;
    private com.google.android.material.imageview.ShapeableImageView ivDiaryPhoto;

    private RecyclerView rvRecentTrips, rvNearbyPlaces;
    private RecentTripsAdapter recentTripsAdapter;
    private TouristPlaceAdapter nearbyPlacesAdapter;

    private TripRepository tripRepository;
    private TelanganaTouristRepository touristRepository;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);

        tripRepository = TripRepository.getInstance(requireContext());
        touristRepository = TelanganaTouristRepository.getInstance();

        bindViews(view);
        setupQuickActions(view);
        setupRecyclerViews();
        loadDashboardData();

        // Smooth micro-animation entrance
        view.startAnimation(AnimationUtils.loadAnimation(requireContext(), android.R.anim.fade_in));

        return view;
    }

    private void bindViews(View view) {
        layoutWelcomeEmptyState = view.findViewById(R.id.layout_welcome_empty_state);
        layoutStatsDashboard = view.findViewById(R.id.layout_stats_dashboard);
        layoutRecentTripsSection = view.findViewById(R.id.layout_recent_trips_section);
        btnEmptyStartTrip = view.findViewById(R.id.btn_empty_start_trip);

        cardTravelPhotoHero = view.findViewById(R.id.card_travel_photo_hero);
        ivFeaturedTravelPhoto = view.findViewById(R.id.iv_featured_travel_photo);
        tvTravelPhotoTitle = view.findViewById(R.id.tv_travel_photo_title);
        tvTravelPhotoSubtitle = view.findViewById(R.id.tv_travel_photo_subtitle);

        cardTravelDiary = view.findViewById(R.id.card_travel_diary);
        tvDiaryDate = view.findViewById(R.id.tv_diary_date);
        tvDiaryTripName = view.findViewById(R.id.tv_diary_trip_name);
        tvDiaryDescription = view.findViewById(R.id.tv_diary_description);
        ivDiaryPhoto = view.findViewById(R.id.iv_diary_photo);
        btnDiaryContinue = view.findViewById(R.id.btn_diary_continue);

        tvGreetingTime = view.findViewById(R.id.tv_greeting_time);
        tvUserDisplayName = view.findViewById(R.id.tv_user_display_name);
        tvCurrentLocation = view.findViewById(R.id.tv_current_location);

        tvWeatherTemp = view.findViewById(R.id.tv_weather_temp);
        tvWeatherCondition = view.findViewById(R.id.tv_weather_condition);

        btnStartTrip = view.findViewById(R.id.btn_start_trip_action);
        btnContinueTrip = view.findViewById(R.id.btn_continue_trip_action);
        btnExploreDestinations = view.findViewById(R.id.btn_explore_destinations_action);
        btnTravelCalendar = view.findViewById(R.id.btn_travel_calendar_action);
        btnTripPrepHome = view.findViewById(R.id.btn_trip_prep_home);

        tvStatTotalTrips = view.findViewById(R.id.tv_stat_total_trips);
        tvStatTotalDistance = view.findViewById(R.id.tv_stat_total_distance);
        tvStatTotalPhotos = view.findViewById(R.id.tv_stat_total_photos);
        tvStatFavDestination = view.findViewById(R.id.tv_stat_fav_destination);
        tvStatMonthly = view.findViewById(R.id.tv_stat_monthly);

        tvRecentlyVisitedList = view.findViewById(R.id.tv_recently_visited_list);
        tvViewAllPlaces = view.findViewById(R.id.tv_view_all_places);
        tvViewAllTrips = view.findViewById(R.id.tv_view_all_trips);

        rvRecentTrips = view.findViewById(R.id.rv_recent_trips);
        rvNearbyPlaces = view.findViewById(R.id.rv_nearby_places);
    }

    private void setupQuickActions(View view) {
        View btnHamburger = view.findViewById(R.id.btn_hamburger_menu);
        if (btnHamburger != null) {
            btnHamburger.setOnClickListener(v -> {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openDrawer();
                }
            });
        }

        View btnNotification = view.findViewById(R.id.btn_notification_icon);
        if (btnNotification != null) {
            btnNotification.setOnClickListener(v -> {
                startActivity(new Intent(requireContext(), TouristAlertSettingsActivity.class));
            });
        }

        View.OnClickListener openDirectMap = v -> {
            startActivity(new Intent(requireActivity(), MapActivity.class));
        };

        View btnOpenMap = view.findViewById(R.id.btn_open_map_action);
        if (btnOpenMap != null) btnOpenMap.setOnClickListener(openDirectMap);
        if (tvCurrentLocation != null) tvCurrentLocation.setOnClickListener(openDirectMap);

        View.OnClickListener openPlanTrip = v -> {
            if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
            startActivity(new Intent(requireActivity(), com.trevora.app.ui.map.TripPreparationActivity.class));
        };
        if (btnStartTrip != null) btnStartTrip.setOnClickListener(openPlanTrip);
        if (btnEmptyStartTrip != null) btnEmptyStartTrip.setOnClickListener(openPlanTrip);

        if (btnContinueTrip != null) {
            btnContinueTrip.setOnClickListener(openPlanTrip);
        }

        if (btnTripPrepHome != null) {
            btnTripPrepHome.setOnClickListener(openPlanTrip);
        }

        View.OnClickListener openExplore = v -> startActivity(new Intent(requireActivity(), TouristPlacesActivity.class));
        if (btnExploreDestinations != null) btnExploreDestinations.setOnClickListener(openExplore);
        if (tvViewAllPlaces != null) tvViewAllPlaces.setOnClickListener(openExplore);

        View btnRideTogether = view.findViewById(R.id.btn_ride_together_action);
        if (btnRideTogether != null) {
            btnRideTogether.setOnClickListener(v -> startActivity(new Intent(requireActivity(), com.trevora.app.ridetogether.ui.RideTogetherActivity.class)));
        }

        if (cardFeaturedDestination != null) {
            cardFeaturedDestination.setOnClickListener(v -> {
                List<TouristPlace> places = touristRepository.getAllPlaces();
                if (places != null && !places.isEmpty()) {
                    TouristPlace featured = places.get(0);
                    Intent intent = new Intent(requireContext(), TouristPlaceDetailsActivity.class);
                    intent.putExtra("tourist_place", featured);
                    startActivity(intent);
                }
            });
        }

        if (btnTravelCalendar != null) {
            btnTravelCalendar.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                try {
                    Navigation.findNavController(requireView()).navigate(R.id.nav_calendar);
                } catch (Exception e) {
                    startActivity(new Intent(requireActivity(), com.trevora.app.ui.map.TripPreparationActivity.class));
                }
            });
        }

        if (tvViewAllTrips != null) {
            tvViewAllTrips.setOnClickListener(v -> {
                if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                try {
                    Navigation.findNavController(requireView()).navigate(R.id.nav_calendar);
                } catch (Exception ignored) {}
            });
        }

        if (tvStatTotalTrips != null && tvStatTotalTrips.getParent() != null) {
            View parentCard = (View) tvStatTotalTrips.getParent().getParent();
            if (parentCard != null) {
                parentCard.setOnClickListener(v -> {
                    if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                    startActivity(new Intent(requireActivity(), com.trevora.app.ui.analytics.AnalyticsActivity.class));
                });
            }
        }
    }

    private void setupRecyclerViews() {
        // Recent Trips Carousel
        rvRecentTrips.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        recentTripsAdapter = new RecentTripsAdapter(requireContext(), this);
        rvRecentTrips.setAdapter(recentTripsAdapter);

        // Nearby Places Carousel
        rvNearbyPlaces.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        nearbyPlacesAdapter = new TouristPlaceAdapter(requireContext(), this);
        rvNearbyPlaces.setAdapter(nearbyPlacesAdapter);
    }

    private void loadDashboardData() {
        // 1. Dynamic Greeting & User Name
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        String greeting;
        if (hour >= 5 && hour < 12) {
            greeting = "Good Morning 👋";
        } else if (hour >= 12 && hour < 17) {
            greeting = "Good Afternoon ☀️";
        } else {
            greeting = "Good Evening 🌙";
        }
        tvGreetingTime.setText(greeting);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getDisplayName() != null && !user.getDisplayName().isEmpty()) {
            tvUserDisplayName.setText(user.getDisplayName());
        } else if (user != null && user.getEmail() != null) {
            String name = user.getEmail().split("@")[0];
            tvUserDisplayName.setText(name.substring(0, 1).toUpperCase() + name.substring(1));
        } else {
            tvUserDisplayName.setText("Traveler");
        }

        // 2. Weather & Location Badges from Real GPS & WeatherRepository
        updateLocationAndWeather();

        // 3. Summary Statistics & Recent Trips
        tripRepository.getAllTrips(new TripRepository.GetTripsCallback() {
            @Override
            public void onSuccess(List<TripEntity> trips) {
                if (!isAdded()) return;

                int totalTrips = trips != null ? trips.size() : 0;
                double totalDistance = 0.0;
                int monthlyTrips = 0;
                double monthlyDist = 0.0;

                String formattedDate = TripEntity.formatDateString(System.currentTimeMillis());
                String currentMonth = (formattedDate != null && formattedDate.length() >= 7) ? formattedDate.substring(0, 7) : "";

                int totalPhotos = 0;
                StringBuilder visitedSb = new StringBuilder();
                int visitedCount = 0;
                java.util.Set<String> addedPlaces = new java.util.HashSet<>();

                if (trips != null) {
                    for (TripEntity t : trips) {
                        totalDistance += t.distanceKm;
                        if (t.dateString != null && t.dateString.startsWith(currentMonth)) {
                            monthlyTrips++;
                            monthlyDist += t.distanceKm;
                        }
                        if (t.photosJson != null && !t.photosJson.isEmpty() && !t.photosJson.equals("[]")) {
                            try {
                                org.json.JSONArray arr = new org.json.JSONArray(t.photosJson);
                                totalPhotos += arr.length();
                            } catch (Exception ignored) {}
                        }

                        // Collect real visited places from stored trip entity
                        if (t.visitedPlacesJson != null && !t.visitedPlacesJson.isEmpty() && !t.visitedPlacesJson.equals("[]")) {
                            try {
                                org.json.JSONArray arr = new org.json.JSONArray(t.visitedPlacesJson);
                                for (int i = 0; i < arr.length(); i++) {
                                    String placeName = arr.getString(i);
                                    if (placeName != null && !placeName.trim().isEmpty() && !addedPlaces.contains(placeName.trim())) {
                                        addedPlaces.add(placeName.trim());
                                        if (visitedCount > 0) visitedSb.append("\n");
                                        visitedSb.append("• ").append(placeName.trim());
                                        visitedCount++;
                                        if (visitedCount >= 5) break;
                                    }
                                }
                            } catch (Exception ignored) {}
                        } else if (t.destination != null && !t.destination.trim().isEmpty() && !"Custom Route".equals(t.destination.trim()) && !addedPlaces.contains(t.destination.trim())) {
                            addedPlaces.add(t.destination.trim());
                            if (visitedCount > 0) visitedSb.append("\n");
                            visitedSb.append("• ").append(t.destination.trim());
                            visitedCount++;
                        }
                    }
                }

                if (totalTrips == 0) {
                    if (layoutWelcomeEmptyState != null) layoutWelcomeEmptyState.setVisibility(View.VISIBLE);
                    if (layoutStatsDashboard != null) layoutStatsDashboard.setVisibility(View.GONE);
                    if (layoutRecentTripsSection != null) layoutRecentTripsSection.setVisibility(View.GONE);
                } else {
                    if (layoutWelcomeEmptyState != null) layoutWelcomeEmptyState.setVisibility(View.GONE);
                    if (layoutStatsDashboard != null) layoutStatsDashboard.setVisibility(View.VISIBLE);
                    if (layoutRecentTripsSection != null) layoutRecentTripsSection.setVisibility(View.VISIBLE);
                }

                tvStatTotalTrips.setText(totalTrips + (totalTrips == 1 ? " Trip" : " Trips"));
                tvStatTotalDistance.setText(String.format(Locale.US, "%.1f km", totalDistance));
                if (tvStatTotalPhotos != null) {
                    tvStatTotalPhotos.setText(totalPhotos + (totalPhotos == 1 ? " Photo" : " Photos"));
                }
                tvStatMonthly.setText(String.format(Locale.US, "%d Trips (%.0f km)", monthlyTrips, monthlyDist));
                tvStatFavDestination.setText((totalTrips > 0 && trips.get(0).destination != null && !trips.get(0).destination.isEmpty())
                        ? trips.get(0).destination
                        : "Not yet set");

                // Recently Visited Places Timeline from real stored trips
                if (visitedCount > 0) {
                    tvRecentlyVisitedList.setText(visitedSb.toString());
                } else {
                    tvRecentlyVisitedList.setText("No recent places visited");
                }

                // Update Recent Trips Carousel & Travel Diary Compact Card
                if (trips != null && !trips.isEmpty()) {
                    recentTripsAdapter.setTrips(trips);

                    TripEntity latest = trips.get(0);
                    String tripTitle = (latest.title != null && !latest.title.trim().isEmpty())
                            ? latest.title : (latest.destination != null ? latest.destination : "Untitled Trip");
                    if (tvDiaryTripName != null) tvDiaryTripName.setText(tripTitle);
                    if (tvDiaryDate != null) tvDiaryDate.setText(latest.dateString != null ? latest.dateString : "");
                    
                    String desc = (latest.description != null && !latest.description.trim().isEmpty())
                            ? latest.description : ((latest.notes != null && !latest.notes.trim().isEmpty())
                            ? latest.notes : String.format(Locale.US, "Recorded trip • %.1f km", latest.distanceKm));
                    if (tvDiaryDescription != null) tvDiaryDescription.setText(desc);

                    String photoUrl = null;
                    if (latest.photosJson != null && !latest.photosJson.isEmpty() && !latest.photosJson.equals("[]")) {
                        try {
                            org.json.JSONArray arr = new org.json.JSONArray(latest.photosJson);
                            if (arr.length() > 0) photoUrl = arr.getString(0);
                        } catch (Exception ignored) {}
                    }

                    if (photoUrl != null && !photoUrl.isEmpty() && ivDiaryPhoto != null) {
                        ivDiaryPhoto.setVisibility(View.VISIBLE);
                        com.bumptech.glide.Glide.with(requireContext())
                                .load(photoUrl)
                                .centerCrop()
                                .placeholder(R.drawable.ic_place)
                                .into(ivDiaryPhoto);
                    } else if (ivDiaryPhoto != null) {
                        ivDiaryPhoto.setVisibility(View.GONE);
                    }

                    View.OnClickListener openLatestTrip = v -> {
                        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                        startActivity(TripDetailsActivity.newIntent(requireContext(), latest.id));
                    };
                    if (btnDiaryContinue != null) btnDiaryContinue.setOnClickListener(openLatestTrip);
                    if (cardTravelDiary != null) cardTravelDiary.setOnClickListener(openLatestTrip);
                } else {
                    if (tvDiaryTripName != null) tvDiaryTripName.setText("No diary entries yet");
                    if (tvDiaryDate != null) tvDiaryDate.setText("");
                    if (tvDiaryDescription != null) tvDiaryDescription.setText("Start a trip to record your adventures, photos, and notes.");
                    if (ivDiaryPhoto != null) ivDiaryPhoto.setVisibility(View.GONE);

                    View.OnClickListener openAnalytics = v -> {
                        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                        startActivity(new Intent(requireContext(), AnalyticsActivity.class));
                    };
                    if (btnDiaryContinue != null) btnDiaryContinue.setOnClickListener(openAnalytics);
                    if (cardTravelDiary != null) cardTravelDiary.setOnClickListener(openAnalytics);
                }

                updateFeaturedTravelPhoto(trips);
            }

            @Override
            public void onError(Exception e) {
                if (isAdded()) {
                    tvRecentlyVisitedList.setText("No recent places visited");
                    if (tvDiaryTripName != null) tvDiaryTripName.setText("No diary entries yet");
                    if (tvDiaryDate != null) tvDiaryDate.setText("");
                    if (tvDiaryDescription != null) tvDiaryDescription.setText("Start a trip to record your adventures, photos, and notes.");
                    if (ivDiaryPhoto != null) ivDiaryPhoto.setVisibility(View.GONE);

                    View.OnClickListener openAnalytics = v -> {
                        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
                        startActivity(new Intent(requireContext(), AnalyticsActivity.class));
                    };
                    if (btnDiaryContinue != null) btnDiaryContinue.setOnClickListener(openAnalytics);
                    if (cardTravelDiary != null) cardTravelDiary.setOnClickListener(openAnalytics);
                    updateFeaturedTravelPhoto(null);
                }
            }
        });

        // 4. Nearby Destinations Carousel
        List<TouristPlace> allPlaces = touristRepository.getAllPlaces();
        if (allPlaces.size() > 8) {
            nearbyPlacesAdapter.setPlaces(allPlaces.subList(0, 8));
        } else {
            nearbyPlacesAdapter.setPlaces(allPlaces);
        }
    }

    private void updateLocationAndWeather() {
        if (!isAdded() || getContext() == null) return;

        if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(requireActivity())
                    .getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null && isAdded()) {
                            double lat = location.getLatitude();
                            double lon = location.getLongitude();

                            // 1. Move reverse geocoding completely off the UI thread
                            final android.content.Context appContext = requireContext().getApplicationContext();
                            java.util.concurrent.Executors.newSingleThreadExecutor().execute(() -> {
                                String locationText;
                                try {
                                    android.location.Geocoder geocoder = new android.location.Geocoder(appContext, Locale.getDefault());
                                    List<android.location.Address> addresses = geocoder.getFromLocation(lat, lon, 1);
                                    if (addresses != null && !addresses.isEmpty()) {
                                        android.location.Address addr = addresses.get(0);
                                        String city = addr.getLocality() != null ? addr.getLocality() : addr.getSubAdminArea();
                                        String state = addr.getAdminArea();
                                        if (city != null && state != null) {
                                            locationText = city + ", " + state;
                                        } else if (city != null) {
                                            locationText = city;
                                        } else {
                                            locationText = String.format(Locale.US, "%.4f, %.4f", lat, lon);
                                        }
                                    } else {
                                        locationText = String.format(Locale.US, "%.4f, %.4f", lat, lon);
                                    }
                                } catch (Exception e) {
                                    locationText = String.format(Locale.US, "%.4f, %.4f", lat, lon);
                                }

                                final String finalLocText = locationText;
                                if (isAdded() && getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (isAdded() && tvCurrentLocation != null) {
                                            tvCurrentLocation.setText(finalLocText);
                                        }
                                    });
                                }
                            });

                            // 2. Fetch weather asynchronously
                            com.trevora.app.data.repository.WeatherRepository.getInstance(requireContext())
                                    .fetchWeatherForLocation(lat, lon, new com.trevora.app.data.repository.WeatherRepository.WeatherCallback() {
                                        @Override
                                        public void onWeatherLoaded(com.trevora.app.data.repository.WeatherRepository.WeatherData data) {
                                            if (isAdded() && data != null) {
                                                tvWeatherTemp.setText((data.weatherIcon != null ? data.weatherIcon + " " : "") + data.temp);
                                                tvWeatherCondition.setText(data.condition);
                                            }
                                        }

                                        @Override
                                        public void onError(String message) {
                                            if (isAdded()) {
                                                tvWeatherTemp.setText("--°C");
                                                tvWeatherCondition.setText("Weather unavailable");
                                            }
                                        }
                                    });

                            updateNearbyPlacesForLocation(location);
                        } else if (isAdded()) {
                            tvCurrentLocation.setText("Location unavailable");
                            tvWeatherTemp.setText("--°C");
                            tvWeatherCondition.setText("Weather unavailable");
                        }
                    })
                    .addOnFailureListener(e -> {
                        if (isAdded()) {
                            tvCurrentLocation.setText("Location unavailable");
                            tvWeatherTemp.setText("--°C");
                            tvWeatherCondition.setText("Weather unavailable");
                        }
                    });
        } else if (isAdded()) {
            tvCurrentLocation.setText("Location permission required");
            tvWeatherTemp.setText("--°C");
            tvWeatherCondition.setText("Weather unavailable");
        }
    }

    private void updateNearbyPlacesForLocation(android.location.Location userLocation) {
        List<TouristPlace> allPlaces = touristRepository.getAllPlaces();
        if (allPlaces != null && !allPlaces.isEmpty()) {
            if (userLocation != null) {
                java.util.Collections.sort(allPlaces, (p1, p2) -> {
                    float[] r1 = new float[1];
                    float[] r2 = new float[1];
                    android.location.Location.distanceBetween(userLocation.getLatitude(), userLocation.getLongitude(), p1.getLatitude(), p1.getLongitude(), r1);
                    android.location.Location.distanceBetween(userLocation.getLatitude(), userLocation.getLongitude(), p2.getLatitude(), p2.getLongitude(), r2);
                    return Float.compare(r1[0], r2[0]);
                });
            }
            if (allPlaces.size() > 8) {
                nearbyPlacesAdapter.setPlaces(allPlaces.subList(0, 8));
            } else {
                nearbyPlacesAdapter.setPlaces(allPlaces);
            }
        }
    }

    private long lastDataLoadTimeMs = 0L;

    @Override
    public void onResume() {
        super.onResume();
        if (System.currentTimeMillis() - lastDataLoadTimeMs > 15000L) {
            lastDataLoadTimeMs = System.currentTimeMillis();
            loadDashboardData();
        }
    }

    @Override
    public void onTripClick(TripEntity trip) {
        if (trip != null) {
            startActivity(TripDetailsActivity.newIntent(requireContext(), trip.id));
        }
    }

    @Override
    public void onPlaceClick(TouristPlace place, View sharedImageView) {
        if (place != null && isAdded()) {
            Intent intent = new Intent(requireContext(), TouristPlaceDetailsActivity.class);
            intent.putExtra("tourist_place", place);
            if (sharedImageView != null && getActivity() != null) {
                androidx.core.app.ActivityOptionsCompat options =
                        androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(
                                getActivity(), sharedImageView, "hero_image");
                startActivity(intent, options.toBundle());
            } else {
                startActivity(intent);
            }
        }
    }

    private void updateFeaturedTravelPhoto(List<TripEntity> trips) {
        if (!isAdded() || ivFeaturedTravelPhoto == null) return;

        String photoUrl = null;
        String title = null;
        String subtitle = null;
        TripEntity photoTrip = null;

        // 1. Prefer the user's existing saved trip photo if available
        if (trips != null) {
            for (TripEntity t : trips) {
                if (t.photosJson != null && !t.photosJson.isEmpty() && !t.photosJson.equals("[]")) {
                    try {
                        org.json.JSONArray arr = new org.json.JSONArray(t.photosJson);
                        if (arr.length() > 0) {
                            photoUrl = arr.getString(0);
                            photoTrip = t;
                            title = (t.title != null && !t.title.trim().isEmpty()) ? t.title : t.destination;
                            subtitle = "Captured from your travel diary • " + (t.dateString != null ? t.dateString : "");
                            break;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        // 2. If no saved trip photo exists, use an authentic tourist-place asset from repository
        TouristPlace featuredPlace = null;
        if (photoUrl == null || photoUrl.isEmpty()) {
            List<TouristPlace> places = touristRepository.getAllPlaces();
            if (places != null && !places.isEmpty()) {
                featuredPlace = places.get(0);
                photoUrl = (featuredPlace.getImageUrl() != null && !featuredPlace.getImageUrl().isEmpty())
                        ? featuredPlace.getImageUrl() : featuredPlace.getThumbnailUrl();
                title = featuredPlace.getName();
                subtitle = featuredPlace.getDescription();
            }
        }

        if (photoUrl != null && !photoUrl.isEmpty()) {
            if (tvTravelPhotoTitle != null) tvTravelPhotoTitle.setText(title != null ? title : "Featured Destination");
            if (tvTravelPhotoSubtitle != null) tvTravelPhotoSubtitle.setText(subtitle != null ? subtitle : "");

            androidx.swiperefreshlayout.widget.CircularProgressDrawable progressDrawable =
                    new androidx.swiperefreshlayout.widget.CircularProgressDrawable(requireContext());
            progressDrawable.setStrokeWidth(5f);
            progressDrawable.setCenterRadius(28f);
            progressDrawable.start();

            com.bumptech.glide.request.RequestOptions options = new com.bumptech.glide.request.RequestOptions()
                    .placeholder(progressDrawable)
                    .error(R.drawable.ic_place)
                    .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                    .skipMemoryCache(false);

            com.bumptech.glide.Glide.with(requireContext())
                    .load(photoUrl)
                    .apply(options)
                    .centerCrop()
                    .into(ivFeaturedTravelPhoto);

            final TripEntity targetTrip = photoTrip;
            final TouristPlace targetPlace = featuredPlace;

            if (cardTravelPhotoHero != null) {
                cardTravelPhotoHero.setOnClickListener(v -> {
                    if (targetTrip != null) {
                        startActivity(TripDetailsActivity.newIntent(requireContext(), targetTrip.id));
                    } else if (targetPlace != null) {
                        Intent intent = new Intent(requireContext(), TouristPlaceDetailsActivity.class);
                        intent.putExtra("tourist_place", targetPlace);
                        startActivity(intent);
                    }
                });
            }
        }
    }
}
