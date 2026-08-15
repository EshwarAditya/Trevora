package com.trevora.app.data.repository;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.TimelineDao;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.firebase.FirestoreManager;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repository enforcing offline-first Room DB cache and Firebase Firestore synchronization
 * for Smart Trip Timelines under `users/{uid}/trips/{tripId}/timeline/{timelineId}`.
 */
public class TimelineRepository {

    private static final String TAG = "TimelineRepository";
    private static volatile TimelineRepository instance;

    private final Context context;
    private final TimelineDao timelineDao;
    private final Handler mainHandler;

    public interface TimelineCallback {
        void onSuccess(TimelineEntity entity);
        void onError(Exception e);
    }

    public interface TimelineListCallback {
        void onSuccess(List<TimelineEntity> items);
        void onError(Exception e);
    }

    private TimelineRepository(Context context) {
        this.context = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(this.context);
        this.timelineDao = db.timelineDao();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static TimelineRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (TimelineRepository.class) {
                if (instance == null) {
                    instance = new TimelineRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<List<TimelineEntity>> getTimelineLiveData(String tripId) {
        return timelineDao.getTimelineLiveData(tripId);
    }

    public void getTimelineForTrip(String tripId, TimelineListCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<TimelineEntity> list = timelineDao.getTimelineForTrip(tripId);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(list));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    // ---- Event Recording Helpers ---------------------------------

    public void recordTripStart(String tripId, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        recordEvent(tripId, TimelineEntity.TYPE_TRIP_STARTED, "Trip Started",
                "Departed for journey. Live tracking active.", lat, lon, speed, null, callback);
    }

    public void recordTripPause(String tripId, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        recordEvent(tripId, TimelineEntity.TYPE_TRIP_PAUSED, "Trip Paused",
                "Trip tracking temporarily paused.", lat, lon, speed, null, callback);
    }

    public void recordTripResume(String tripId, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        recordEvent(tripId, TimelineEntity.TYPE_TRIP_RESUMED, "Trip Resumed",
                "Trip tracking resumed.", lat, lon, speed, null, callback);
    }

    public void recordTripEnd(String tripId, double lat, double lon, double speed, String summaryText, @Nullable TimelineCallback callback) {
        recordEvent(tripId, TimelineEntity.TYPE_TRIP_ENDED, "Trip Completed",
                summaryText != null && !summaryText.isEmpty() ? summaryText : "Arrived safely at destination.",
                lat, lon, speed, null, callback);
    }

    public void recordArrivalAtPlace(String tripId, String placeName, String placeDesc, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        String desc = (placeDesc != null && !placeDesc.isEmpty()) ? placeDesc : "Arrived at " + placeName;
        recordEvent(tripId, TimelineEntity.TYPE_ARRIVAL_PLACE, "Arrived at " + placeName, desc, lat, lon, speed, null, callback);
    }

    public void recordPhotoCaptured(String tripId, String photoUrl, String caption, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        JSONObject json = new JSONObject();
        try {
            json.put("photoUrl", photoUrl != null ? photoUrl : "");
            json.put("caption", caption != null ? caption : "");
        } catch (Exception ignored) {}

        String desc = (caption != null && !caption.trim().isEmpty()) ? caption.trim() : "Captured a photo during trip";
        recordEvent(tripId, TimelineEntity.TYPE_PHOTO_CAPTURED, "Photo Captured", desc, lat, lon, speed, json.toString(), callback);
    }

    public void recordNoteAdded(String tripId, String noteText, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        JSONObject json = new JSONObject();
        try {
            json.put("noteText", noteText != null ? noteText : "");
        } catch (Exception ignored) {}

        recordEvent(tripId, TimelineEntity.TYPE_NOTE_ADDED, "Note Added", noteText, lat, lon, speed, json.toString(), callback);
    }

    public void recordExpenseAdded(String tripId, double amount, String currency, String category, String note, double lat, double lon, double speed, @Nullable TimelineCallback callback) {
        JSONObject json = new JSONObject();
        try {
            json.put("amount", amount);
            json.put("currency", currency != null ? currency : "INR");
            json.put("category", category != null ? category : "General");
            json.put("note", note != null ? note : "");
        } catch (Exception ignored) {}

        String curr = currency != null ? currency : "₹";
        if ("INR".equalsIgnoreCase(curr)) curr = "₹";
        String title = String.format(Locale.US, "Expense: %s %.2f (%s)", curr, amount, category != null ? category : "General");
        String desc = note != null && !note.isEmpty() ? note : "Added trip expense";

        recordEvent(tripId, TimelineEntity.TYPE_EXPENSE_ADDED, title, desc, lat, lon, speed, json.toString(), callback);
    }

    public void recordEvent(String tripId, String eventType, String title, String description,
                            double lat, double lon, double speed, @Nullable String extraDataJson,
                            @Nullable TimelineCallback callback) {

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                String resolvedAddress = resolveAddress(lat, lon);

                TimelineEntity entity = new TimelineEntity(tripId, userId, eventType, title, description, lat, lon, resolvedAddress, speed);
                if (extraDataJson != null && !extraDataJson.isEmpty()) {
                    entity.extraDataJson = extraDataJson;
                }

                timelineDao.insert(entity);
                saveEventToFirestore(entity);
                com.trevora.app.worker.SyncScheduler.triggerImmediateSync(context);

                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(entity));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error recording timeline event", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    // ---- Firestore Sync Methods ----------------------------------

    public void saveEventToFirestore(TimelineEntity entity) {
        if (entity == null || entity.tripId == null) return;

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : (entity.userId != null ? entity.userId : "anonymous");

        if ("anonymous".equals(uid)) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", entity.id);
        map.put("tripId", entity.tripId);
        map.put("userId", uid);
        map.put("eventType", entity.eventType != null ? entity.eventType : TimelineEntity.TYPE_NOTE_ADDED);
        map.put("title", entity.title != null ? entity.title : "");
        map.put("description", entity.description != null ? entity.description : "");
        map.put("timestampMs", entity.timestampMs);
        map.put("timeString", entity.timeString != null ? entity.timeString : TimelineEntity.formatTimeString(entity.timestampMs));
        map.put("latitude", entity.latitude);
        map.put("longitude", entity.longitude);
        map.put("address", entity.address != null ? entity.address : "");
        map.put("speed", entity.speed);
        map.put("weather", entity.weather != null ? entity.weather : "26°C Clear");
        map.put("extraDataJson", entity.extraDataJson != null ? entity.extraDataJson : "{}");
        map.put("createdAtMs", entity.createdAtMs);
        map.put("syncStatus", SyncStatus.SYNCED);

        // Path: users/{uid}/trips/{tripId}/timeline/{timelineId}
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(entity.tripId)
                .collection("timeline").document(entity.id)
                .set(map, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() -> timelineDao.updateSyncStatus(entity.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Failed to sync timeline item to Firestore", e));
    }

    public void syncTimelineFromFirestore(String tripId, @Nullable TimelineListCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || tripId == null) {
            if (callback != null) callback.onError(new Exception("User or tripId invalid"));
            return;
        }

        String uid = currentUser.getUid();
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(tripId)
                .collection("timeline")
                .get()
                .addOnSuccessListener((QuerySnapshot snapshots) -> {
                    AppDatabase.getDatabaseExecutor().execute(() -> {
                        List<TimelineEntity> restoredList = new ArrayList<>();
                        if (snapshots != null && !snapshots.isEmpty()) {
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                TimelineEntity item = parseTimelineFromSnapshot(doc, uid, tripId);
                                if (item != null) {
                                    restoredList.add(item);
                                }
                            }
                        }
                        if (!restoredList.isEmpty()) {
                            timelineDao.insertAll(restoredList);
                        }
                        if (callback != null) {
                            mainHandler.post(() -> callback.onSuccess(restoredList));
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to fetch timeline from Firestore", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(e));
                    }
                });
    }

    private TimelineEntity parseTimelineFromSnapshot(DocumentSnapshot doc, String uid, String tripId) {
        if (doc == null || !doc.exists()) return null;
        try {
            TimelineEntity entity = new TimelineEntity();
            entity.id = doc.getId();
            entity.tripId = tripId;
            entity.userId = uid;
            entity.eventType = doc.getString("eventType");
            entity.title = doc.getString("title");
            entity.description = doc.getString("description");

            Long ts = doc.getLong("timestampMs");
            entity.timestampMs = ts != null ? ts : System.currentTimeMillis();

            entity.timeString = doc.getString("timeString");
            if (entity.timeString == null) entity.timeString = TimelineEntity.formatTimeString(entity.timestampMs);

            Double lat = doc.getDouble("latitude");
            entity.latitude = lat != null ? lat : 0.0;

            Double lon = doc.getDouble("longitude");
            entity.longitude = lon != null ? lon : 0.0;

            entity.address = doc.getString("address");
            if (entity.address == null) entity.address = String.format(Locale.US, "%.4f, %.4f", entity.latitude, entity.longitude);

            Double spd = doc.getDouble("speed");
            entity.speed = spd != null ? spd : 0.0;

            entity.weather = doc.getString("weather");
            if (entity.weather == null) entity.weather = "26°C Clear";

            entity.extraDataJson = doc.getString("extraDataJson");
            if (entity.extraDataJson == null) entity.extraDataJson = "{}";

            Long cr = doc.getLong("createdAtMs");
            entity.createdAtMs = cr != null ? cr : System.currentTimeMillis();

            entity.syncStatus = SyncStatus.SYNCED;
            return entity;
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveAddress(double lat, double lon) {
        if (lat == 0.0 && lon == 0.0) return "Unknown Location";
        try {
            Geocoder geocoder = new Geocoder(context, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(lat, lon, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                StringBuilder sb = new StringBuilder();
                if (addr.getLocality() != null) {
                    sb.append(addr.getLocality());
                } else if (addr.getSubAdminArea() != null) {
                    sb.append(addr.getSubAdminArea());
                }
                if (addr.getAdminArea() != null) {
                    if (sb.length() > 0) sb.append(", ");
                    sb.append(addr.getAdminArea());
                }
                if (sb.length() > 0) return sb.toString();
                if (addr.getAddressLine(0) != null) return addr.getAddressLine(0);
            }
        } catch (Exception e) {
            Log.d(TAG, "Geocoder lookup failed, using coordinates fallback");
        }
        return String.format(Locale.US, "%.4f° N, %.4f° E", lat, lon);
    }
}
