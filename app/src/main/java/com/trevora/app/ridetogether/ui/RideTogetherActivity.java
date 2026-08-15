package com.trevora.app.ridetogether.ui;

import android.content.Intent;
import android.location.Location;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;
import com.trevora.app.location.LocationRepository;
import com.trevora.app.ridetogether.data.RideParticipant;
import com.trevora.app.ridetogether.data.RideSession;
import com.trevora.app.ridetogether.data.RideTogetherRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RideTogetherActivity extends AppCompatActivity {

    private Spinner spinnerDestination;
    private EditText etRideInput;
    private View cardRideSetup, layoutActiveSession;
    private TextView tvActiveCode, tvRideDestination, tvStatusBadge;
    private View btnStartRideTogether, btnInviteParticipants;

    private RideTogetherRepository repository;
    private TelanganaTouristRepository touristPlacesRepository;
    private ParticipantAdapter adapter;

    private List<TouristPlace> availablePlaces = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ride_together);

        repository = RideTogetherRepository.getInstance();
        repository.initContext(this);
        touristPlacesRepository = TelanganaTouristRepository.getInstance();

        initViews();
        setupDestinationSpinner();
        setupRecyclerView();
        observeRepository();
        handleDeepLinkIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDeepLinkIntent(intent);
    }

    private void handleDeepLinkIntent(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        android.net.Uri uri = intent.getData();
        String path = uri.getPath();
        String rideId = null;

        if (path != null && path.startsWith("/ride/")) {
            rideId = path.substring("/ride/".length()).trim();
        } else if (uri.getQueryParameter("rideId") != null) {
            rideId = uri.getQueryParameter("rideId").trim();
        }

        if (!TextUtils.isEmpty(rideId)) {
            validateAndPreviewRide(rideId);
        }
    }

    private void validateAndPreviewRide(String rideId) {
        repository.fetchRideSessionDetails(rideId).addOnSuccessListener(session -> {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Group Ride Invitation")
                    .setMessage("Destination: " + session.getDestination() + "\nStatus: " + session.getStatus())
                    .setPositiveButton("Join Group Ride", (dialog, which) -> {
                        repository.joinRideSession(session.getRideId()).addOnSuccessListener(aVoid -> {
                            Toast.makeText(this, "Joined Group Trip Lobby!", Toast.LENGTH_SHORT).show();
                        }).addOnFailureListener(e -> {
                            Toast.makeText(this, "Failed to join: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Invalid or expired ride link: " + e.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private void initViews() {
        View btnBack = findViewById(R.id.btn_back_ride_together);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        spinnerDestination = findViewById(R.id.spinner_destination);
        etRideInput = findViewById(R.id.et_ride_input);
        cardRideSetup = findViewById(R.id.card_ride_setup);
        layoutActiveSession = findViewById(R.id.layout_active_session);
        tvActiveCode = findViewById(R.id.tv_active_code);
        tvRideDestination = findViewById(R.id.tv_ride_destination);
        tvStatusBadge = findViewById(R.id.tv_status_badge);
        btnStartRideTogether = findViewById(R.id.btn_start_ride_together);
        btnInviteParticipants = findViewById(R.id.btn_invite_participants);

        View btnCopyCode = findViewById(R.id.btn_copy_code);
        if (btnCopyCode != null) {
            btnCopyCode.setOnClickListener(v -> copyRideIdToClipboard());
        }

        View btnCreate = findViewById(R.id.btn_create_ride);
        if (btnCreate != null) {
            btnCreate.setOnClickListener(v -> createRide());
        }

        View btnJoin = findViewById(R.id.btn_join_ride);
        if (btnJoin != null) {
            btnJoin.setOnClickListener(v -> joinRide());
        }

        View btnLeave = findViewById(R.id.btn_leave_ride);
        if (btnLeave != null) {
            btnLeave.setOnClickListener(v -> {
                repository.leaveActiveSession();
                Toast.makeText(this, "Left ride session", Toast.LENGTH_SHORT).show();
            });
        }

        View btnOpenMap = findViewById(R.id.btn_open_group_map);
        if (btnOpenMap != null) {
            btnOpenMap.setOnClickListener(v -> startActivity(new Intent(this, RideTogetherMapActivity.class)));
        }

        View btnUpdateStatus = findViewById(R.id.btn_update_status);
        if (btnUpdateStatus != null) {
            btnUpdateStatus.setOnClickListener(v -> showStatusSelectionDialog());
        }

        if (btnStartRideTogether != null) {
            btnStartRideTogether.setOnClickListener(v -> {
                repository.startRideTogether().addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Ride Together Started! Group Location Sharing Active", Toast.LENGTH_SHORT).show();
                });
            });
        }

        if (btnInviteParticipants != null) {
            btnInviteParticipants.setOnClickListener(v -> shareInviteCode());
        }
    }

    private void copyRideIdToClipboard() {
        RideSession session = repository.getActiveSessionLiveData().getValue();
        if (session == null) return;
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        android.content.ClipData clip = android.content.ClipData.newPlainText("Ride ID", session.getRideId());
        if (clipboard != null) {
            clipboard.setPrimaryClip(clip);
            Toast.makeText(this, "Ride ID copied to clipboard!", Toast.LENGTH_SHORT).show();
        }
    }

    private void setupDestinationSpinner() {
        availablePlaces = touristPlacesRepository.getAllPlaces();
        List<String> names = new ArrayList<>();
        if (availablePlaces != null && !availablePlaces.isEmpty()) {
            for (TouristPlace p : availablePlaces) {
                names.add(p.getName() + " (" + p.getLocationName() + ")");
            }
        } else {
            names.add("Charminar, Hyderabad");
            names.add("Golconda Fort, Hyderabad");
            names.add("Warangal Fort, Warangal");
        }

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerDestination.setAdapter(spinnerAdapter);
    }

    private void setupRecyclerView() {
        RecyclerView rvRideParticipants = findViewById(R.id.rv_ride_participants);
        if (rvRideParticipants != null) {
            rvRideParticipants.setLayoutManager(new LinearLayoutManager(this));
            adapter = new ParticipantAdapter();
            rvRideParticipants.setAdapter(adapter);
        }
    }

    private void observeRepository() {
        com.trevora.app.ridetogether.util.NetworkConnectivityHelper.getInstance().init(this);
        com.trevora.app.ridetogether.util.NetworkConnectivityHelper.getInstance().getIsOnlineLiveData().observe(this, isOnline -> {
            if (tvStatusBadge != null) {
                if (!isOnline) {
                    tvStatusBadge.setText("OFFLINE (Sync Pending)");
                    tvStatusBadge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626)); // Red Offline
                } else {
                    RideSession s = repository.getActiveSessionLiveData().getValue();
                    if (s != null) {
                        tvStatusBadge.setText(s.getStatus());
                        if ("ACTIVE".equalsIgnoreCase(s.getStatus())) {
                            tvStatusBadge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF059669));
                        } else {
                            tvStatusBadge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFD97706));
                        }
                    }
                }
            }
        });

        repository.getActiveSessionLiveData().observe(this, session -> {
            if (session != null) {
                cardRideSetup.setVisibility(View.GONE);
                layoutActiveSession.setVisibility(View.VISIBLE);
                tvActiveCode.setText(session.getRideId());
                tvRideDestination.setText("Destination: " + session.getDestination());
                tvStatusBadge.setText(session.getStatus());

                com.google.firebase.auth.FirebaseUser user = com.trevora.app.firebase.AuthManager.getInstance().getCurrentUser();
                String currentUid = user != null ? user.getUid() : "";
                boolean isCreator = session.getCreatorId().equals(currentUid);

                TextView tvWaitingForCreator = findViewById(R.id.tv_waiting_for_creator);

                if ("ACTIVE".equalsIgnoreCase(session.getStatus())) {
                    btnStartRideTogether.setVisibility(View.GONE);
                    if (tvWaitingForCreator != null) tvWaitingForCreator.setVisibility(View.GONE);
                    tvStatusBadge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF059669)); // Green ACTIVE
                } else {
                    btnStartRideTogether.setVisibility(isCreator ? View.VISIBLE : View.GONE);
                    if (tvWaitingForCreator != null) {
                        tvWaitingForCreator.setVisibility(isCreator ? View.GONE : View.VISIBLE);
                    }
                    tvStatusBadge.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFD97706)); // Amber WAITING
                }
            } else {
                cardRideSetup.setVisibility(View.VISIBLE);
                layoutActiveSession.setVisibility(View.GONE);
            }
        });

        repository.getParticipantsLiveData().observe(this, list -> {
            TextView tvCount = findViewById(R.id.tv_participant_count);
            TextView tvEmpty = findViewById(R.id.tv_empty_participants);
            int count = (list != null) ? list.size() : 0;

            if (tvCount != null) {
                tvCount.setText("(" + count + " joined)");
            }
            if (tvEmpty != null) {
                tvEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            }
            if (adapter != null) {
                adapter.setParticipants(list);
            }
        });
    }

    private void createRide() {
        String destName = "Group Adventure";
        double lat = 17.3616;
        double lng = 78.4747;

        int pos = spinnerDestination.getSelectedItemPosition();
        if (availablePlaces != null && pos >= 0 && pos < availablePlaces.size()) {
            TouristPlace place = availablePlaces.get(pos);
            destName = place.getName();
            lat = place.getLatitude();
            lng = place.getLongitude();
        }

        repository.createRideSession(destName, lat, lng).addOnSuccessListener(rideId -> {
            Toast.makeText(this, "Group Trip Created! Ride ID: " + rideId, Toast.LENGTH_LONG).show();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Error creating group trip: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void joinRide() {
        String rideId = etRideInput.getText().toString().trim();
        if (TextUtils.isEmpty(rideId)) {
            Toast.makeText(this, "Please enter a valid Ride ID", Toast.LENGTH_SHORT).show();
            return;
        }
        repository.joinRideSession(rideId).addOnSuccessListener(unused -> {
            Toast.makeText(this, "Joined Group Trip Lobby!", Toast.LENGTH_SHORT).show();
        }).addOnFailureListener(e -> {
            Toast.makeText(this, "Failed to join: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    private void showStatusSelectionDialog() {
        final String[] options = {"Travelling", "Stopped", "Refueling", "Break", "Arrived"};
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Select Activity Status")
                .setItems(options, (dialog, which) -> {
                    String selected = options[which];
                    repository.updateUserActivityStatus(selected).addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Status updated to: " + selected, Toast.LENGTH_SHORT).show();
                    }).addOnFailureListener(e -> {
                        Toast.makeText(this, "Failed to update status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void shareInviteCode() {
        RideSession session = repository.getActiveSessionLiveData().getValue();
        if (session == null) return;

        String shareBody = "Join my Trevora Ride Together group trip to " + session.getDestination() +
                "!\n\nRide ID: " + session.getRideId() +
                "\nDeep Link: https://trevora.app/ride/" + session.getRideId();

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "Trevora Ride Together Invite");
        intent.putExtra(Intent.EXTRA_TEXT, shareBody);
        startActivity(Intent.createChooser(intent, "Invite Participants via"));
    }

    // ---- Inner Adapter for Member List ----

    private static class ParticipantAdapter extends RecyclerView.Adapter<ParticipantAdapter.ViewHolder> {

        private final List<RideParticipant> participants = new ArrayList<>();

        public void setParticipants(List<RideParticipant> newParticipants) {
            this.participants.clear();
            if (newParticipants != null) {
                this.participants.addAll(newParticipants);
            }
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_ride_participant, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            holder.bind(participants.get(position));
        }

        @Override
        public int getItemCount() {
            return participants.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvName, tvBadge, tvStatus, tvDistance;
            android.widget.ImageView ivRiderIcon;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tv_rider_name);
                tvBadge = itemView.findViewById(R.id.tv_host_badge);
                tvStatus = itemView.findViewById(R.id.tv_rider_status);
                tvDistance = itemView.findViewById(R.id.tv_rider_distance);
                ivRiderIcon = itemView.findViewById(R.id.iv_rider_icon);
            }

            void bind(RideParticipant p) {
                tvName.setText(p.getDisplayName());
                tvBadge.setVisibility(p.isHost() ? View.VISIBLE : View.GONE);

                String lastSeenText = com.trevora.app.ridetogether.util.TimeAgoFormatter.formatLastSeen(p.getLastUpdatedAt());
                tvStatus.setText("Status: " + p.getActivityStatus() + " • " + lastSeenText);

                if (ivRiderIcon != null && !TextUtils.isEmpty(p.getPhotoUrl())) {
                    com.bumptech.glide.Glide.with(itemView.getContext())
                            .load(p.getPhotoUrl())
                            .circleCrop()
                            .placeholder(R.drawable.ic_profile)
                            .into(ivRiderIcon);
                }

                Location myLoc = LocationRepository.getInstance().getSession() != null ? LocationRepository.getInstance().getSession().getLastPoint() : null;
                if (myLoc != null && p.getLastLatitude() != 0) {
                    float[] results = new float[1];
                    Location.distanceBetween(myLoc.getLatitude(), myLoc.getLongitude(), p.getLastLatitude(), p.getLastLongitude(), results);
                    float km = results[0] / 1000f;
                    tvDistance.setText(String.format(Locale.getDefault(), "%.1f km", km));
                } else {
                    tvDistance.setText("Nearby");
                }
            }
        }
    }
}
