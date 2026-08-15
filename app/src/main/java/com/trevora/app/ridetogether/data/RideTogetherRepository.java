package com.trevora.app.ridetogether.data;

import android.location.Location;
import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.trevora.app.firebase.AuthManager;
import com.trevora.app.firebase.FirestoreManager;
import com.trevora.app.location.LocationRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Centralized repository for Trevora Ride Together feature.
 * Manages group creation, session joining, Firestore realtime position sync,
 * and integration with live LocationRepository location updates.
 */
public class RideTogetherRepository implements LocationRepository.TrackingListener {

    private static final String TAG = "RideTogetherRepo";
    private static final String COLLECTION_RIDES = "rides";
    private static final String SUBCOLLECTION_PARTICIPANTS = "participants";

    private static RideTogetherRepository instance;

    private final FirestoreManager firestoreManager;
    private final AuthManager authManager;
    private final LocationRepository locationRepository;

    private String activeRideId = null;
    private ListenerRegistration participantsListener = null;

    private final MutableLiveData<List<RideParticipant>> participantsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<RideSession> activeSessionLiveData = new MutableLiveData<>(null);

    private RideTogetherRepository() {
        this.firestoreManager = FirestoreManager.getInstance();
        this.authManager = AuthManager.getInstance();
        this.locationRepository = LocationRepository.getInstance();
    }

    public static synchronized RideTogetherRepository getInstance() {
        if (instance == null) {
            instance = new RideTogetherRepository();
        }
        return instance;
    }

    public LiveData<List<RideParticipant>> getParticipantsLiveData() {
        return participantsLiveData;
    }

    public LiveData<RideSession> getActiveSessionLiveData() {
        return activeSessionLiveData;
    }

    public String getActiveRideId() {
        return activeRideId;
    }

    /**
     * Creates a new Ride Together group session in rides/{rideId}.
     */
    public Task<String> createRideSession(String destinationName, double destLat, double destLng) {
        String code = generateSessionCode();
        String rideId = "ride_" + System.currentTimeMillis() + "_" + code;
        FirebaseUser user = authManager.getCurrentUser();
        String uid = user != null ? user.getUid() : "guest_" + System.currentTimeMillis();
        String name = (user != null && user.getDisplayName() != null) ? user.getDisplayName() : "Traveler";
        String photo = (user != null && user.getPhotoUrl() != null) ? user.getPhotoUrl().toString() : "";

        RideSession session = new RideSession(rideId, uid, destinationName, destLat, destLng);
        RideParticipant hostParticipant = new RideParticipant(uid, name, photo, true);

        Location currentLoc = locationRepository.getSession() != null ? locationRepository.getSession().getLastPoint() : null;
        if (currentLoc != null) {
            hostParticipant.setLastLatitude(currentLoc.getLatitude());
            hostParticipant.setLastLongitude(currentLoc.getLongitude());
        }

        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(rideId)
                .set(session.toMap())
                .continueWithTask(task -> firestoreManager.getDb()
                        .collection(COLLECTION_RIDES)
                        .document(rideId)
                        .collection(SUBCOLLECTION_PARTICIPANTS)
                        .document(uid)
                        .set(hostParticipant.toMap()))
                .continueWith(task -> {
                    if (task.isSuccessful()) {
                        joinLocalSession(rideId, session);
                        return rideId;
                    } else {
                        throw task.getException() != null ? task.getException() : new Exception("Failed to create group ride");
                    }
                });
    }

    private android.content.Context appContext = null;
    private final java.util.Set<String> knownParticipantUids = new java.util.HashSet<>();
    private final java.util.Set<String> notifiedArrivedUids = new java.util.HashSet<>();

    public void initContext(android.content.Context context) {
        if (context != null) {
            this.appContext = context.getApplicationContext();
        }
    }

    /**
     * Start Ride Together (Transitions status from WAITING to ACTIVE).
     */
    public Task<Void> startRideTogether() {
        if (activeRideId == null) {
            return com.google.android.gms.tasks.Tasks.forException(new Exception("No active session"));
        }
        long now = System.currentTimeMillis();
        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(activeRideId)
                .update("status", "ACTIVE", "startedAt", now)
                .addOnSuccessListener(aVoid -> {
                    RideSession s = activeSessionLiveData.getValue();
                    if (s != null) {
                        s.setStatus("ACTIVE");
                        s.setStartedAt(now);
                        activeSessionLiveData.postValue(s);
                        if (appContext != null) {
                            com.trevora.app.ridetogether.util.RideTogetherNotificationManager.notifyRideStarted(appContext, s.getDestination());
                        }
                    }
                });
    }

    /**
     * Complete Ride Together (Transitions status to COMPLETED).
     */
    public Task<Void> completeRideTogether() {
        if (activeRideId == null) {
            return com.google.android.gms.tasks.Tasks.forException(new Exception("No active session"));
        }
        long now = System.currentTimeMillis();
        FirebaseUser user = authManager.getCurrentUser();
        if (user != null) {
            firestoreManager.getDb()
                    .collection(COLLECTION_RIDES)
                    .document(activeRideId)
                    .collection(SUBCOLLECTION_PARTICIPANTS)
                    .document(user.getUid())
                    .update("isActive", false, "activityStatus", "Arrived", "lastUpdatedAt", now);
        }
        locationRepository.removeListener(this);
        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(activeRideId)
                .update("status", "COMPLETED", "completedAt", now)
                .addOnSuccessListener(aVoid -> {
                    RideSession s = activeSessionLiveData.getValue();
                    if (s != null) {
                        s.setStatus("COMPLETED");
                        s.setCompletedAt(now);
                        activeSessionLiveData.postValue(s);
                        if (appContext != null) {
                            com.trevora.app.ridetogether.util.RideTogetherNotificationManager.notifyRideCompleted(appContext, s.getDestination());
                        }
                    }
                });
    }

    /**
     * Validates and fetches ride session metadata WITHOUT joining or exposing live location.
     */
    public Task<RideSession> fetchRideSessionDetails(String rideId) {
        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(rideId.trim())
                .get()
                .continueWith(task -> {
                    DocumentSnapshot doc = task.getResult();
                    if (doc == null || !doc.exists()) {
                        throw new Exception("Group ride not found or link expired.");
                    }
                    return doc.toObject(RideSession.class);
                });
    }

    /**
     * Joins an existing Ride Together session via rideId.
     */
    public Task<Void> joinRideSession(String rideIdInput) {
        final String rideId = rideIdInput.trim();
        FirebaseUser user = authManager.getCurrentUser();
        String uid = user != null ? user.getUid() : "guest_" + System.currentTimeMillis();
        String name = (user != null && user.getDisplayName() != null) ? user.getDisplayName() : "Traveler";
        String photo = (user != null && user.getPhotoUrl() != null) ? user.getPhotoUrl().toString() : "";

        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(rideId)
                .get()
                .continueWithTask(task -> {
                    DocumentSnapshot doc = task.getResult();
                    if (doc == null || !doc.exists()) {
                        throw new Exception("Ride session invalid or expired.");
                    }
                    RideSession session = doc.toObject(RideSession.class);

                    if (rideId.equals(activeRideId)) {
                        joinLocalSession(rideId, session);
                        return com.google.android.gms.tasks.Tasks.forResult(null);
                    }

                    RideParticipant participant = new RideParticipant(uid, name, photo, false);
                    Location currentLoc = locationRepository.getSession() != null ? locationRepository.getSession().getLastPoint() : null;
                    if (currentLoc != null) {
                        participant.setLastLatitude(currentLoc.getLatitude());
                        participant.setLastLongitude(currentLoc.getLongitude());
                    }

                    joinLocalSession(rideId, session);

                    return firestoreManager.getDb()
                            .collection(COLLECTION_RIDES)
                            .document(rideId)
                            .collection(SUBCOLLECTION_PARTICIPANTS)
                            .document(uid)
                            .set(participant.toMap());
                });
    }

    private void joinLocalSession(String rideId, RideSession session) {
        this.activeRideId = rideId;
        this.activeSessionLiveData.postValue(session);
        this.locationRepository.addListener(this);
        startRealtimeParticipantListener(rideId);
    }

    /**
     * Listens for realtime location updates of all riders in the session.
     */
    private void startRealtimeParticipantListener(String rideId) {
        if (participantsListener != null) {
            participantsListener.remove();
        }
        participantsListener = firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(rideId)
                .collection(SUBCOLLECTION_PARTICIPANTS)
                .addSnapshotListener((snapshots, e) -> {
                    if (e != null) {
                        Log.e(TAG, "Participant listen error", e);
                        return;
                    }
                    if (snapshots != null) {
                        List<RideParticipant> list = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : snapshots) {
                            RideParticipant participant = doc.toObject(RideParticipant.class);
                            list.add(participant);
                        }
                        participantsLiveData.postValue(list);
                    }
                });
    }

    private static final float MIN_UPDATE_DISTANCE_METERS = 15.0f; // 15 meters
    private static final long MIN_UPDATE_INTERVAL_MS = 10000L;    // 10 seconds

    private Location lastPublishedLocation = null;
    private long lastPublishedTimeMs = 0L;

    private String manualActivityStatus = null;

    /**
     * Allows user to manually update their status (Travelling, Stopped, Refueling, Break, Arrived).
     */
    public Task<Void> updateUserActivityStatus(String status) {
        if (activeRideId == null) {
            return com.google.android.gms.tasks.Tasks.forException(new Exception("No active group ride session"));
        }
        FirebaseUser user = authManager.getCurrentUser();
        String uid = user != null ? user.getUid() : null;
        if (uid == null) {
            return com.google.android.gms.tasks.Tasks.forException(new Exception("User not authenticated"));
        }

        this.manualActivityStatus = status;

        return firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(activeRideId)
                .collection(SUBCOLLECTION_PARTICIPANTS)
                .document(uid)
                .update("activityStatus", status, "lastUpdatedAt", System.currentTimeMillis());
    }

    /**
     * Leave active group ride session and disable active presence.
     */
    public void leaveActiveSession() {
        if (activeRideId == null) return;
        FirebaseUser user = authManager.getCurrentUser();
        if (user != null) {
            firestoreManager.getDb()
                    .collection(COLLECTION_RIDES)
                    .document(activeRideId)
                    .collection(SUBCOLLECTION_PARTICIPANTS)
                    .document(user.getUid())
                    .update("isActive", false, "activityStatus", "Stopped", "lastUpdatedAt", System.currentTimeMillis());
        }
        if (participantsListener != null) {
            participantsListener.remove();
            participantsListener = null;
        }
        locationRepository.removeListener(this);
        activeRideId = null;
        manualActivityStatus = null;
        lastPublishedLocation = null;
        lastPublishedTimeMs = 0L;
        activeSessionLiveData.postValue(null);
        participantsLiveData.postValue(new ArrayList<>());
    }

    @Override
    public void onLocationUpdate(Location location, com.trevora.app.location.TrackingSession session) {
        if (activeRideId == null || location == null) return;

        // ONLY share live location when the Ride Together session status is ACTIVE
        RideSession currentSession = activeSessionLiveData.getValue();
        if (currentSession == null || !"ACTIVE".equalsIgnoreCase(currentSession.getStatus())) {
            return;
        }

        FirebaseUser user = authManager.getCurrentUser();
        String uid = user != null ? user.getUid() : null;
        if (uid == null) return;

        long now = System.currentTimeMillis();

        // Throttle updates: require >15m movement OR >10s elapsed to reduce battery/Firestore writes
        if (lastPublishedLocation != null) {
            float distanceMoved = lastPublishedLocation.distanceTo(location);
            long timeElapsed = now - lastPublishedTimeMs;
            if (distanceMoved < MIN_UPDATE_DISTANCE_METERS && timeElapsed < MIN_UPDATE_INTERVAL_MS) {
                return; // Throttled to save resources
            }
        }

        lastPublishedLocation = new Location(location);
        lastPublishedTimeMs = now;

        // Auto-detect status safely without overriding explicit user choices like Refueling / Break
        String activityStatus = "Travelling";
        if (manualActivityStatus != null && ("Refueling".equals(manualActivityStatus) || "Break".equals(manualActivityStatus))
                && (!location.hasSpeed() || location.getSpeed() <= 1.5f)) {
            activityStatus = manualActivityStatus;
        } else {
            if (currentSession.getDestinationLat() != 0) {
                float[] destDist = new float[1];
                Location.distanceBetween(location.getLatitude(), location.getLongitude(),
                        currentSession.getDestinationLat(), currentSession.getDestinationLng(), destDist);
                if (destDist[0] < 50.0f) {
                    activityStatus = "Arrived";
                } else if (location.hasSpeed() && location.getSpeed() > 1.5f) {
                    activityStatus = "Travelling";
                } else {
                    activityStatus = "Stopped";
                }
            } else if (location.hasSpeed() && location.getSpeed() > 1.5f) {
                activityStatus = "Travelling";
            } else {
                activityStatus = "Stopped";
            }
        }

        firestoreManager.getDb()
                .collection(COLLECTION_RIDES)
                .document(activeRideId)
                .collection(SUBCOLLECTION_PARTICIPANTS)
                .document(uid)
                .update(
                        "lastLatitude", location.getLatitude(),
                        "lastLongitude", location.getLongitude(),
                        "lastUpdatedAt", now,
                        "activityStatus", activityStatus,
                        "isActive", true
                ).addOnFailureListener(e -> Log.d(TAG, "Throttled location update pending retry"));
    }

    private String generateSessionCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder();
        Random r = new Random();
        for (int i = 0; i < 6; i++) {
            sb.append(chars.charAt(r.nextInt(chars.length())));
        }
        return sb.toString();
    }
}
