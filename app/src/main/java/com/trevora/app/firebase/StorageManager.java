package com.trevora.app.firebase;

import android.net.Uri;

import com.google.android.gms.tasks.Task;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.util.UUID;

public class StorageManager {
    private static StorageManager instance;
    private final FirebaseStorage storage;

    private StorageManager() {
        storage = FirebaseStorage.getInstance();
        try {
            storage.setMaxUploadRetryTimeMillis(15000);
            storage.setMaxOperationRetryTimeMillis(15000);
        } catch (Exception ignored) {}
    }

    public static synchronized StorageManager getInstance() {
        if (instance == null) {
            instance = new StorageManager();
        }
        return instance;
    }

    public FirebaseStorage getStorage() {
        return storage;
    }

    /**
     * Compresses a local image Uri to JPEG byte array with specified max dimension and quality.
     */
    public byte[] compressImage(android.content.Context context, Uri imageUri, int maxDimension, int quality) {
        if (context == null || imageUri == null) return null;
        try {
            android.graphics.Bitmap bitmap = android.provider.MediaStore.Images.Media.getBitmap(context.getContentResolver(), imageUri);
            if (bitmap == null) return null;

            int width = bitmap.getWidth();
            int height = bitmap.getHeight();
            if (width > maxDimension || height > maxDimension) {
                float ratio = Math.min((float) maxDimension / width, (float) maxDimension / height);
                width = Math.round(ratio * width);
                height = Math.round(ratio * height);
                bitmap = android.graphics.Bitmap.createScaledBitmap(bitmap, width, height, true);
            }

            java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, baos);
            return baos.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    public UploadTask uploadFile(String path, Uri fileUri) {
        StorageReference ref = storage.getReference().child(path);
        return ref.putFile(fileUri);
    }

    public UploadTask uploadBytes(String path, byte[] data) {
        StorageReference ref = storage.getReference().child(path);
        return ref.putBytes(data);
    }

    public Task<Uri> getDownloadUrl(String path) {
        return storage.getReference().child(path).getDownloadUrl();
    }
    
    public Task<Void> deleteFile(String path) {
        return storage.getReference().child(path).delete();
    }

    // ---- Trip Photos Storage Helper ----

    public interface UploadPhotoCallback {
        void onSuccess(String downloadUrl);
        void onError(Exception e);
    }

    /**
     * Uploads a trip photo to Firebase Storage at trip_photos/{uid}/{tripId}/{photoId}.jpg
     * and returns the public download URL.
     */
    public void uploadTripPhoto(String uid, String tripId, Uri fileUri, UploadPhotoCallback callback) {
        String photoId = UUID.randomUUID().toString();
        String path = "trip_photos/" + (uid != null ? uid : "anonymous") + "/" + tripId + "/" + photoId + ".jpg";
        StorageReference ref = storage.getReference().child(path);

        ref.putFile(fileUri)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return ref.getDownloadUrl();
                })
                .addOnSuccessListener(downloadUri -> {
                    if (callback != null) {
                        callback.onSuccess(downloadUri.toString());
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError(e);
                    }
                });
    }

    /**
     * Uploads byte array photo data to Firebase Storage at trip_photos/{uid}/{tripId}/{photoId}.jpg.
     */
    public void uploadTripPhotoBytes(String uid, String tripId, byte[] data, UploadPhotoCallback callback) {
        String photoId = UUID.randomUUID().toString();
        String path = "trip_photos/" + (uid != null ? uid : "anonymous") + "/" + tripId + "/" + photoId + ".jpg";
        StorageReference ref = storage.getReference().child(path);

        ref.putBytes(data)
                .continueWithTask(task -> {
                    if (!task.isSuccessful() && task.getException() != null) {
                        throw task.getException();
                    }
                    return ref.getDownloadUrl();
                })
                .addOnSuccessListener(downloadUri -> {
                    if (callback != null) {
                        callback.onSuccess(downloadUri.toString());
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError(e);
                    }
                });
    }
}
