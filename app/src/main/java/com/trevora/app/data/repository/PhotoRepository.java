package com.trevora.app.data.repository;

import android.content.Context;
import android.net.Uri;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.firebase.StorageManager;
import com.trevora.app.firebase.UserSyncManager;
import com.trevora.app.trip.TripRepository;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * PhotoRepository manages unlimited trip photo uploads to Firebase Storage,
 * attaching custom captions, and synchronizing photo metadata with Room DB and Firestore.
 */
public class PhotoRepository {

    private static PhotoRepository instance;

    public interface PhotoUploadCallback {
        void onSuccess(String photoUrl, String caption);
        void onError(Exception e);
    }

    private PhotoRepository() {}

    public static synchronized PhotoRepository getInstance() {
        if (instance == null) {
            instance = new PhotoRepository();
        }
        return instance;
    }

    /**
     * Uploads an image fileUri to Firebase Storage and appends the photo object {url, caption, timestampMs}
     * to the target TripEntity in Room DB and Firestore.
     */
    public void uploadAndAttachPhoto(Context context, String tripId, Uri fileUri, String caption, PhotoUploadCallback callback) {
        if (tripId == null || fileUri == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Invalid tripId or fileUri"));
            return;
        }

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "anonymous";

        StorageManager.getInstance().uploadTripPhoto(uid, tripId, fileUri, new StorageManager.UploadPhotoCallback() {
            @Override
            public void onSuccess(String downloadUrl) {
                attachPhotoToTrip(context, tripId, downloadUrl, caption, callback);
            }

            @Override
            public void onError(Exception e) {
                // Preserve offline Room data: attach local URI to Room DB if cloud upload fails
                attachPhotoToTrip(context, tripId, fileUri.toString(), caption, new PhotoUploadCallback() {
                    @Override
                    public void onSuccess(String photoUrl, String cap) {
                        if (callback != null) callback.onSuccess(photoUrl, cap);
                    }

                    @Override
                    public void onError(Exception ex) {
                        if (callback != null) callback.onError(e != null ? e : ex);
                    }
                });
            }
        });
    }

    /**
     * Appends a photo URL with caption to the trip in Room DB and Firestore.
     */
    public void attachPhotoToTrip(Context context, String tripId, String photoUrl, String caption, PhotoUploadCallback callback) {
        if (tripId == null || photoUrl == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Invalid tripId or photoUrl"));
            return;
        }

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
                TripEntity trip = db.tripDao().getById(tripId);
                if (trip != null) {
                    // Update simple photosJson
                    JSONArray urlsArray;
                    if (trip.photosJson != null && !trip.photosJson.isEmpty()) {
                        try {
                            urlsArray = new JSONArray(trip.photosJson);
                        } catch (Exception e) {
                            urlsArray = new JSONArray();
                        }
                    } else {
                        urlsArray = new JSONArray();
                    }
                    urlsArray.put(photoUrl);
                    trip.photosJson = urlsArray.toString();

                    // Update structured photosMetaDataJson
                    JSONArray metaArray;
                    if (trip.photosMetaDataJson != null && !trip.photosMetaDataJson.isEmpty()) {
                        try {
                            metaArray = new JSONArray(trip.photosMetaDataJson);
                        } catch (Exception e) {
                            metaArray = new JSONArray();
                        }
                    } else {
                        metaArray = new JSONArray();
                    }

                    JSONObject photoObj = new JSONObject();
                    photoObj.put("url", photoUrl);
                    photoObj.put("caption", caption != null ? caption : "");
                    photoObj.put("timestampMs", System.currentTimeMillis());
                    metaArray.put(photoObj);

                    trip.photosMetaDataJson = metaArray.toString();
                    trip.lastUpdatedMs = System.currentTimeMillis();
                    trip.syncStatus = SyncStatus.PENDING_UPDATE;

                    db.tripDao().update(trip);

                    // Sync to Firestore users/{uid}/trips/{tripId}
                    FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
                    String uid = currentUser != null ? currentUser.getUid() : (trip.userId != null ? trip.userId : "anonymous");
                    UserSyncManager.getInstance().saveTripToUserSubcollection(uid, trip);
                    com.trevora.app.worker.SyncScheduler.triggerImmediateSync(context);

                    if (callback != null) {
                        callback.onSuccess(photoUrl, caption);
                    }
                } else {
                    if (callback != null) callback.onError(new Exception("Trip not found"));
                }
            } catch (Exception e) {
                if (callback != null) callback.onError(e);
            }
        });
    }
}
