package com.trevora.app.firebase;

import android.net.Uri;
import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.trevora.app.data.model.TouristPlace;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Manager class dedicated to handling Firebase Storage image uploads for Telangana Tourist Places
 * with structured path storage:
 * - Full resolution images: tourist_places/{placeId}/hero.jpg
 * - Thumbnails: tourist_places/thumbnails/{placeId}_thumb.jpg
 * 
 * Automatically updates Firestore documents in collection "tourist_places" with:
 * imageUrl, thumbnailUrl, photoCredit, imageUpdatedAt.
 */
public class TouristImageStorageManager {

    private static final String TAG = "TouristImageStorage";
    private static TouristImageStorageManager instance;

    private final FirebaseStorage storage;
    private final FirebaseFirestore firestore;

    public interface UploadCallback {
        void onSuccess(String imageUrl, String thumbnailUrl);
        void onError(Exception e);
    }

    public interface FetchPlacesCallback {
        void onSuccess(List<TouristPlace> places);
        void onError(Exception e);
    }

    private TouristImageStorageManager() {
        storage = FirebaseStorage.getInstance();
        firestore = FirebaseFirestore.getInstance();
    }

    public static synchronized TouristImageStorageManager getInstance() {
        if (instance == null) {
            instance = new TouristImageStorageManager();
        }
        return instance;
    }

    /**
     * Uploads a main photo and optional thumbnail photo to Firebase Storage and updates
     * the corresponding Firestore document under collection "tourist_places/{placeId}".
     */
    public void uploadTouristPlaceImage(String placeId, Uri heroUri, Uri thumbUri, String photoCredit, UploadCallback callback) {
        if (placeId == null || heroUri == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Invalid placeId or image URI"));
            return;
        }

        String heroPath = "tourist_places/" + placeId + "/hero.jpg";
        String thumbPath = "tourist_places/thumbnails/" + placeId + "_thumb.jpg";

        StorageReference heroRef = storage.getReference().child(heroPath);
        StorageReference thumbRef = storage.getReference().child(thumbUri != null ? thumbPath : heroPath);

        // Upload hero image
        heroRef.putFile(heroUri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) throw task.getException();
                    return heroRef.getDownloadUrl();
                })
                .addOnSuccessListener(heroDownloadUri -> {
                    String heroUrlStr = heroDownloadUri.toString();

                    if (thumbUri != null) {
                        // Upload separate thumbnail
                        thumbRef.putFile(thumbUri)
                                .continueWithTask(task -> {
                                    if (!task.isSuccessful() && task.getException() != null) throw task.getException();
                                    return thumbRef.getDownloadUrl();
                                })
                                .addOnSuccessListener(thumbDownloadUri -> {
                                    String thumbUrlStr = thumbDownloadUri.toString();
                                    updateFirestoreDocument(placeId, heroUrlStr, thumbUrlStr, photoCredit, callback);
                                })
                                .addOnFailureListener(e -> {
                                    // Fallback using main hero URL for thumbnail
                                    updateFirestoreDocument(placeId, heroUrlStr, heroUrlStr, photoCredit, callback);
                                });
                    } else {
                        updateFirestoreDocument(placeId, heroUrlStr, heroUrlStr, photoCredit, callback);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    /**
     * Uploads image byte array data directly to Firebase Storage.
     */
    public void uploadTouristPlaceBytes(String placeId, byte[] heroBytes, byte[] thumbBytes, String photoCredit, UploadCallback callback) {
        if (placeId == null || heroBytes == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Invalid placeId or image bytes"));
            return;
        }

        String heroPath = "tourist_places/" + placeId + "/hero.jpg";
        String thumbPath = "tourist_places/thumbnails/" + placeId + "_thumb.jpg";

        StorageReference heroRef = storage.getReference().child(heroPath);

        heroRef.putBytes(heroBytes)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) throw task.getException();
                    return heroRef.getDownloadUrl();
                })
                .addOnSuccessListener(heroDownloadUri -> {
                    String heroUrlStr = heroDownloadUri.toString();

                    if (thumbBytes != null) {
                        StorageReference thumbRef = storage.getReference().child(thumbPath);
                        thumbRef.putBytes(thumbBytes)
                                .continueWithTask(task -> {
                                    if (!task.isSuccessful() && task.getException() != null) throw task.getException();
                                    return thumbRef.getDownloadUrl();
                                })
                                .addOnSuccessListener(thumbDownloadUri -> {
                                    updateFirestoreDocument(placeId, heroUrlStr, thumbDownloadUri.toString(), photoCredit, callback);
                                })
                                .addOnFailureListener(e -> updateFirestoreDocument(placeId, heroUrlStr, heroUrlStr, photoCredit, callback));
                    } else {
                        updateFirestoreDocument(placeId, heroUrlStr, heroUrlStr, photoCredit, callback);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }

    /**
     * Updates Firestore document "tourist_places/{placeId}" with image URLs, credit, and timestamp.
     */
    public void updateFirestoreDocument(String placeId, String heroUrl, String thumbUrl, String photoCredit, UploadCallback callback) {
        long now = System.currentTimeMillis();

        Map<String, Object> updates = new HashMap<>();
        updates.put("imageUrl", heroUrl);
        updates.put("thumbnailUrl", thumbUrl);
        updates.put("photoCredit", photoCredit != null ? photoCredit : "Official Tourism / Unsplash");
        updates.put("imageUpdatedAt", now);

        firestore.collection("tourist_places").document(placeId)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Successfully updated Firestore place document for " + placeId);
                    if (callback != null) callback.onSuccess(heroUrl, thumbUrl);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to update Firestore place document", e);
                    if (callback != null) callback.onSuccess(heroUrl, thumbUrl); // Still provide URLs even if metadata update failed
                });
    }

    /**
     * Publishes a complete TouristPlace object to Firestore collection "tourist_places".
     */
    public void savePlaceToFirestore(TouristPlace place) {
        if (place == null || place.getId() == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", place.getId());
        map.put("name", place.getName());
        map.put("description", place.getDescription());
        map.put("history", place.getHistory());
        map.put("interestingFacts", place.getInterestingFacts());
        map.put("latitude", place.getLatitude());
        map.put("longitude", place.getLongitude());
        map.put("category", place.getCategory());
        map.put("imageUrl", place.getImageUrl());
        map.put("thumbnailUrl", place.getThumbnailUrl());
        map.put("galleryUrls", place.getGalleryUrls());
        map.put("photoCredit", place.getPhotoCredit());
        map.put("imageUpdatedAt", place.getImageUpdatedAt() > 0 ? place.getImageUpdatedAt() : System.currentTimeMillis());
        map.put("locationName", place.getLocationName());
        map.put("district", place.getDistrict());
        map.put("rating", place.getRating());
        map.put("openingHours", place.getOpeningHours());
        map.put("entryFee", place.getEntryFee());
        map.put("website", place.getWebsite());
        map.put("contact", place.getContact());

        firestore.collection("tourist_places").document(place.getId()).set(map, com.google.firebase.firestore.SetOptions.merge());
    }

    /**
     * Synchronizes and fetches all tourist places from Firestore collection "tourist_places".
     */
    public void fetchAllPlacesFromFirestore(FetchPlacesCallback callback) {
        firestore.collection("tourist_places").get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<TouristPlace> places = new ArrayList<>();
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                            TouristPlace place = doc.toObject(TouristPlace.class);
                            if (place != null) {
                                place.setPlaceId(doc.getId());
                                places.add(place);
                            }
                        }
                    }
                    if (callback != null) callback.onSuccess(places);
                })
                .addOnFailureListener(e -> {
                    if (callback != null) callback.onError(e);
                });
    }
}
