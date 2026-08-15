package com.trevora.app.data.utility;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.util.Log;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;
import com.trevora.app.data.model.TouristPlace;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Utility class to compress, upload tourist landmark images to Firebase Storage,
 * and sync photo metadata with the 'tourist_places' Firestore collection.
 */
public class TouristImageUploader {

    private static final String TAG = "TouristImageUploader";
    private static final String STORAGE_PATH = "tourist_places/";
    private static final String THUMBNAIL_PATH = "tourist_places/thumbnails/";

    public interface UploadCallback {
        void onSuccess(String imageUrl, String thumbnailUrl);
        void onError(Exception e);
    }

    public interface BatchUploadCallback {
        void onProgress(int current, int total);
        void onComplete(int successCount, int failedCount);
    }

    /**
     * Uploads high-res and thumbnail images for a given TouristPlace to Firebase Storage,
     * and updates the corresponding Firestore document.
     */
    public static void uploadTouristPlaceImage(Context context, TouristPlace place, Uri imageUri, UploadCallback callback) {
        if (place == null || imageUri == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Place or Image URI cannot be null"));
            return;
        }

        try {
            // Compress High-Res image (1024x768 target)
            byte[] highResData = compressImage(context, imageUri, 1024, 768, 85);
            // Compress Thumbnail image (400x300 target)
            byte[] thumbnailData = compressImage(context, imageUri, 400, 300, 75);

            FirebaseStorage storage = FirebaseStorage.getInstance();
            StorageReference mainRef = storage.getReference().child(STORAGE_PATH + place.getId() + ".jpg");
            StorageReference thumbRef = storage.getReference().child(THUMBNAIL_PATH + place.getId() + "_thumb.jpg");

            UploadTask mainTask = mainRef.putBytes(highResData);
            mainTask.addOnSuccessListener(mainSnapshot -> mainRef.getDownloadUrl().addOnSuccessListener(mainDownloadUri -> {
                String fullImageUrl = mainDownloadUri.toString();

                UploadTask thumbTask = thumbRef.putBytes(thumbnailData);
                thumbTask.addOnSuccessListener(thumbSnapshot -> thumbRef.getDownloadUrl().addOnSuccessListener(thumbDownloadUri -> {
                    String thumbUrl = thumbDownloadUri.toString();

                    place.setImageUrl(fullImageUrl);
                    place.setThumbnailUrl(thumbUrl);
                    place.setImageUpdatedAt(System.currentTimeMillis());

                    // Sync metadata to Firestore
                    updateFirestoreDocument(place, fullImageUrl, thumbUrl, callback);

                })).addOnFailureListener(e -> {
                    // Fallback to main image for thumbnail if thumb upload fails
                    updateFirestoreDocument(place, fullImageUrl, fullImageUrl, callback);
                });

            })).addOnFailureListener(e -> {
                Log.e(TAG, "Failed to upload main image", e);
                if (callback != null) callback.onError(e);
            });

        } catch (Exception e) {
            Log.e(TAG, "Error compressing or preparing image upload", e);
            if (callback != null) callback.onError(e);
        }
    }

    /**
     * Updates the Firestore collection 'tourist_places' with the newly uploaded image URLs.
     */
    private static void updateFirestoreDocument(TouristPlace place, String imageUrl, String thumbnailUrl, UploadCallback callback) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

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
        data.put("imageUrl", imageUrl);
        data.put("thumbnailUrl", thumbnailUrl);
        data.put("galleryUrls", place.getGalleryUrls());
        data.put("photoCredit", place.getPhotoCredit());
        data.put("imageUpdatedAt", System.currentTimeMillis());
        data.put("rating", place.getRating());
        data.put("openingHours", place.getOpeningHours());
        data.put("entryFee", place.getEntryFee());
        data.put("website", place.getWebsite());
        data.put("contact", place.getContact());

        db.collection("tourist_places")
                .document(place.getId())
                .set(data)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Successfully updated Firestore document for: " + place.getName());
                    if (callback != null) callback.onSuccess(imageUrl, thumbnailUrl);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update Firestore document", e);
                    if (callback != null) callback.onError(e);
                });
    }

    /**
     * Compresses bitmap image without visible quality loss for Android optimization.
     */
    public static byte[] compressImage(Context context, Uri uri, int maxW, int maxH, int quality) throws Exception {
        InputStream input = context.getContentResolver().openInputStream(uri);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeStream(input, null, options);
        if (input != null) input.close();

        int origW = options.outWidth;
        int origH = options.outHeight;

        int sampleSize = 1;
        if (origH > maxH || origW > maxW) {
            int halfH = origH / 2;
            int halfW = origW / 2;
            while ((halfH / sampleSize) >= maxH && (halfW / sampleSize) >= maxW) {
                sampleSize *= 2;
            }
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;
        decodeOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;

        InputStream input2 = context.getContentResolver().openInputStream(uri);
        Bitmap scaledBitmap = BitmapFactory.decodeStream(input2, null, decodeOpts);
        if (input2 != null) input2.close();

        if (scaledBitmap == null) {
            throw new IllegalStateException("Failed to decode bitmap from stream");
        }

        // Precise scaling if necessary
        if (scaledBitmap.getWidth() > maxW || scaledBitmap.getHeight() > maxH) {
            float aspect = (float) scaledBitmap.getWidth() / scaledBitmap.getHeight();
            int newW = maxW;
            int newH = Math.round(newW / aspect);
            if (newH > maxH) {
                newH = maxH;
                newW = Math.round(newH * aspect);
            }
            scaledBitmap = Bitmap.createScaledBitmap(scaledBitmap, newW, newH, true);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos);
        return baos.toByteArray();
    }
}
