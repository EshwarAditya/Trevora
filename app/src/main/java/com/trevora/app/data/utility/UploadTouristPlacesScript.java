package com.trevora.app.data.utility;

import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Utility script to populate the 'tourist_places' Firestore collection with
 * authentic landmark photograph links and detailed metadata for all 50 Telangana places.
 */
public class UploadTouristPlacesScript {

    private static final String TAG = "UploadTouristPlaces";
    private static final String COLLECTION_NAME = "tourist_places";

    public interface SyncCallback {
        void onSuccess(int count);
        void onError(Exception e);
    }

    /**
     * Uploads/Populates all 50 Telangana tourist place records into the Firestore database.
     */
    public static void populateFirestoreCollection(SyncCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        List<TouristPlace> list = TelanganaTouristRepository.getInstance().getAllPlaces();

        WriteBatch batch = db.batch();

        for (TouristPlace place : list) {
            Map<String, Object> data = new HashMap<>();
            data.put("placeId", place.getId());
            data.put("name", place.getName());
            data.put("district", place.getDistrict());
            data.put("category", place.getCategory());
            data.put("description", place.getDescription());
            data.put("history", place.getHistory());
            data.put("interestingFacts", place.getInterestingFacts());
            data.put("latitude", place.getLatitude());
            data.put("longitude", place.getLongitude());
            data.put("imageUrl", place.getImageUrl());
            data.put("thumbnailUrl", place.getThumbnailUrl());
            data.put("galleryUrls", place.getGalleryUrls());
            data.put("photoCredit", place.getPhotoCredit());
            data.put("imageUpdatedAt", place.getImageUpdatedAt());
            data.put("rating", place.getRating());
            data.put("openingHours", place.getOpeningHours());
            data.put("entryFee", place.getEntryFee());
            data.put("website", place.getWebsite());
            data.put("contact", place.getContact());

            batch.set(db.collection(COLLECTION_NAME).document(place.getId()), data);
        }

        batch.commit()
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Successfully populated " + list.size() + " tourist places into Firestore collection '" + COLLECTION_NAME + "'");
                    if (callback != null) callback.onSuccess(list.size());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to populate tourist places into Firestore", e);
                    if (callback != null) callback.onError(e);
                });
    }
}
