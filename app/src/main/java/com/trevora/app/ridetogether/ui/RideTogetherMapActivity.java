package com.trevora.app.ridetogether.ui;

import android.content.Intent;
import android.graphics.Color;
import android.location.Location;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.firebase.AuthManager;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.location.TrackingSession;
import com.trevora.app.ridetogether.data.RideParticipant;
import com.trevora.app.ridetogether.data.RideSession;
import com.trevora.app.ridetogether.data.RideTogetherRepository;
import com.trevora.app.ridetogether.util.RelativePositionCalculator;
import com.trevora.app.ui.map.AnimatedLocationOverlay;
import com.trevora.app.ui.map.MarkerIconHelper;

import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Isolated Map Screen for Trevora Ride Together.
 * Reuses OSM MapView engine, displays live participant markers with profile avatars,
 * draws active destination route, and calculates relative position ("350 m ahead", "1.1 km behind").
 */
public class RideTogetherMapActivity extends AppCompatActivity implements LocationRepository.TrackingListener {

    private MapView map;
    private IMapController mapController;
    private AnimatedLocationOverlay locationOverlay;
    private Polyline routePolyline;
    private Marker destinationMarker;

    private TextView tvMapTitle, tvMapDestination;
    private MaterialCardView cardParticipantInfo;
    private ImageView ivSelectedAvatar;
    private TextView tvSelectedName, tvSelectedRelativePos, tvSelectedStatus, tvSelectedUpdated;

    private RideTogetherRepository repository;
    private final Map<String, Marker> participantMarkers = new HashMap<>();

    private Location currentUserLocation = null;
    private final List<Location> routePointsCache = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize OSMDroid Configuration
        Configuration.getInstance().load(getApplicationContext(), PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));

        setContentView(R.layout.activity_ride_together_map);

        repository = RideTogetherRepository.getInstance();

        initViews();
        initMap();
        observeRideSession();

        LocationRepository.getInstance().addListener(this);
    }

    private void initViews() {
        map = findViewById(R.id.map_ride_together);
        tvMapTitle = findViewById(R.id.tv_map_title);
        tvMapDestination = findViewById(R.id.tv_map_destination);

        cardParticipantInfo = findViewById(R.id.card_participant_info);
        ivSelectedAvatar = findViewById(R.id.iv_selected_avatar);
        tvSelectedName = findViewById(R.id.tv_selected_name);
        tvSelectedRelativePos = findViewById(R.id.tv_selected_relative_pos);
        tvSelectedStatus = findViewById(R.id.tv_selected_status);
        tvSelectedUpdated = findViewById(R.id.tv_selected_updated);

        View btnBack = findViewById(R.id.btn_back_map);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        View btnLobby = findViewById(R.id.btn_lobby);
        if (btnLobby != null) {
            btnLobby.setOnClickListener(v -> startActivity(new Intent(this, RideTogetherActivity.class)));
        }

        View btnCloseCard = findViewById(R.id.btn_close_participant_card);
        if (btnCloseCard != null) {
            btnCloseCard.setOnClickListener(v -> cardParticipantInfo.setVisibility(View.GONE));
        }

        View fabRecenter = findViewById(R.id.fab_recenter_riders);
        if (fabRecenter != null) {
            fabRecenter.setOnClickListener(v -> focusAllRiders());
        }

        View fabMyLocation = findViewById(R.id.fab_my_location);
        if (fabMyLocation != null) {
            fabMyLocation.setOnClickListener(v -> centerUserLocation());
        }
    }

    private void initMap() {
        map.setMultiTouchControls(true);
        mapController = map.getController();
        mapController.setZoom(15.0);

        locationOverlay = new AnimatedLocationOverlay(this, map);
        map.getOverlays().add(locationOverlay);

        routePolyline = new Polyline(map);
        routePolyline.getOutlinePaint().setColor(Color.parseColor("#059669"));
        routePolyline.getOutlinePaint().setStrokeWidth(10.0f);
        map.getOverlays().add(routePolyline);

        Location loc = LocationRepository.getInstance().getSession() != null ?
                LocationRepository.getInstance().getSession().getLastPoint() : null;
        if (loc != null) {
            currentUserLocation = loc;
            GeoPoint gp = new GeoPoint(loc.getLatitude(), loc.getLongitude());
            mapController.setCenter(gp);
            locationOverlay.updateLocation(loc);
        }
    }

    private void observeRideSession() {
        repository.getActiveSessionLiveData().observe(this, session -> {
            if (session != null) {
                tvMapDestination.setText("Destination: " + session.getDestination());
                updateDestinationOnMap(session);
            }
        });

        repository.getParticipantsLiveData().observe(this, this::updateParticipantMarkersOnMap);
    }

    private void updateDestinationOnMap(RideSession session) {
        if (session.getDestinationLat() == 0 && session.getDestinationLng() == 0) return;

        GeoPoint destGeo = new GeoPoint(session.getDestinationLat(), session.getDestinationLng());

        if (destinationMarker == null) {
            destinationMarker = new Marker(map);
            destinationMarker.setTitle("Destination: " + session.getDestination());
            destinationMarker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.TOURIST_PLACE, false));
            map.getOverlays().add(destinationMarker);
        }
        destinationMarker.setPosition(destGeo);

        // Update route polyline if user location is available
        if (currentUserLocation != null) {
            List<GeoPoint> points = new ArrayList<>();
            points.add(new GeoPoint(currentUserLocation.getLatitude(), currentUserLocation.getLongitude()));
            points.add(destGeo);
            routePolyline.setPoints(points);

            routePointsCache.clear();
            routePointsCache.add(currentUserLocation);

            Location destLoc = new Location("destination");
            destLoc.setLatitude(session.getDestinationLat());
            destLoc.setLongitude(session.getDestinationLng());
            routePointsCache.add(destLoc);
        }
        map.invalidate();
    }

    private void updateParticipantMarkersOnMap(List<RideParticipant> participants) {
        if (participants == null) return;

        FirebaseUser currentUser = AuthManager.getInstance().getCurrentUser();
        String myUid = currentUser != null ? currentUser.getUid() : "";

        for (RideParticipant p : participants) {
            if (p.getUid().equals(myUid) || p.getLastLatitude() == 0) continue;

            GeoPoint pGeo = new GeoPoint(p.getLastLatitude(), p.getLastLongitude());
            Marker marker = participantMarkers.get(p.getUid());

            if (marker == null) {
                marker = new Marker(map);
                marker.setIcon(MarkerIconHelper.getMarkerIcon(this, MarkerIconHelper.MarkerType.CURRENT_TRIP, false));
                map.getOverlays().add(marker);
                participantMarkers.put(p.getUid(), marker);
            }

            marker.setPosition(pGeo);
            marker.setTitle(p.getDisplayName());

            Location riderLoc = new Location("rider");
            riderLoc.setLatitude(p.getLastLatitude());
            riderLoc.setLongitude(p.getLastLongitude());

            RelativePositionCalculator.RelativePositionResult relPos =
                    RelativePositionCalculator.calculateRelativePosition(currentUserLocation, riderLoc, routePointsCache);

            marker.setSnippet(relPos.formattedText + " • " + p.getActivityStatus());

            final RideParticipant participantRef = p;
            final RelativePositionCalculator.RelativePositionResult relRef = relPos;
            marker.setOnMarkerClickListener((m, mapView) -> {
                showParticipantDetailsCard(participantRef, relRef);
                return true;
            });
        }
        map.invalidate();
    }

    private void showParticipantDetailsCard(RideParticipant p, RelativePositionCalculator.RelativePositionResult relPos) {
        tvSelectedName.setText(p.getDisplayName() + (p.isHost() ? " (HOST)" : ""));
        tvSelectedRelativePos.setText(relPos.formattedText);
        tvSelectedStatus.setText("Status: " + p.getActivityStatus());
        tvSelectedUpdated.setText(p.isActive() ? "Active" : "Inactive");

        if (ivSelectedAvatar != null && p.getPhotoUrl() != null && !p.getPhotoUrl().isEmpty()) {
            Glide.with(this)
                    .load(p.getPhotoUrl())
                    .circleCrop()
                    .placeholder(R.drawable.ic_profile)
                    .into(ivSelectedAvatar);
        }
        cardParticipantInfo.setVisibility(View.VISIBLE);
    }

    private void centerUserLocation() {
        if (currentUserLocation != null) {
            GeoPoint gp = new GeoPoint(currentUserLocation.getLatitude(), currentUserLocation.getLongitude());
            mapController.animateTo(gp);
        }
    }

    private void focusAllRiders() {
        List<GeoPoint> points = new ArrayList<>();
        if (currentUserLocation != null) {
            points.add(new GeoPoint(currentUserLocation.getLatitude(), currentUserLocation.getLongitude()));
        }
        for (Marker m : participantMarkers.values()) {
            points.add(m.getPosition());
        }
        if (!points.isEmpty()) {
            mapController.animateTo(points.get(0));
        }
    }

    @Override
    public void onLocationUpdate(Location location, TrackingSession session) {
        if (location == null) return;
        currentUserLocation = location;
        locationOverlay.updateLocation(location);
        updateParticipantMarkersOnMap(repository.getParticipantsLiveData().getValue());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LocationRepository.getInstance().removeListener(this);
    }
}
