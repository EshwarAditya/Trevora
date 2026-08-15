package com.trevora.app.data.repository;

import android.content.Context;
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
import com.trevora.app.data.local.dao.PackingDao;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.packing.PackingTemplatesProvider;
import com.trevora.app.firebase.FirestoreManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository managing Packing Checklist items in local Room database cache
 * and Firestore subcollection `users/{uid}/trips/{tripId}/packingChecklist/{itemId}`.
 */
public class PackingRepository {

    private static final String TAG = "PackingRepository";
    private static volatile PackingRepository instance;

    private final Context context;
    private final PackingDao packingDao;
    private final Handler mainHandler;

    public interface PackingCallback {
        void onSuccess(List<PackingItemEntity> items);
        void onError(Exception e);
    }

    private PackingRepository(Context context) {
        this.context = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(this.context);
        this.packingDao = db.packingDao();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static PackingRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (PackingRepository.class) {
                if (instance == null) {
                    instance = new PackingRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<List<PackingItemEntity>> getItemsLiveData(String tripId) {
        return packingDao.getItemsLiveData(tripId);
    }

    public void applyTemplate(String tripId, String templateType, @Nullable PackingCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<PackingItemEntity> items = PackingTemplatesProvider.getTemplateItems(tripId, userId, templateType);
                if (!items.isEmpty()) {
                    packingDao.insertAll(items);
                    for (PackingItemEntity item : items) {
                        saveItemToFirestore(item);
                    }
                }
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(items));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error applying packing template", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void applySmartDurationSuggestions(String tripId, long durationMs, @Nullable PackingCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<PackingItemEntity> items = PackingTemplatesProvider.getSmartDurationSuggestions(tripId, userId, durationMs);
                if (!items.isEmpty()) {
                    packingDao.insertAll(items);
                    for (PackingItemEntity item : items) {
                        saveItemToFirestore(item);
                    }
                }
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(items));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error applying duration suggestions", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void addCustomItem(String tripId, String title, String category, String priority,
                              long reminderTimeMs, @Nullable Runnable onSuccess) {

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                PackingItemEntity item = new PackingItemEntity(tripId, userId, title, category, priority, PackingItemEntity.TEMPLATE_CUSTOM);
                if (reminderTimeMs > 0) {
                    item.reminderTimeMs = reminderTimeMs;
                    item.reminderString = PackingItemEntity.formatReminderString(reminderTimeMs);
                }

                packingDao.insert(item);
                saveItemToFirestore(item);

                if (onSuccess != null) {
                    mainHandler.post(onSuccess);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error adding custom packing item", e);
            }
        });
    }

    public void toggleItemCompletion(String id, boolean isCompleted) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                packingDao.updateCompletionStatus(id, isCompleted, SyncStatus.PENDING_UPDATE);
                PackingItemEntity item = packingDao.getById(id);
                if (item != null) {
                    item.isCompleted = isCompleted;
                    saveItemToFirestore(item);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error toggling packing item completion", e);
            }
        });
    }

    public void deleteItem(String tripId, String id) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                packingDao.deleteById(id);
                if (!"anonymous".equals(uid) && tripId != null) {
                    FirestoreManager.getInstance().getDb()
                            .collection("users").document(uid)
                            .collection("trips").document(tripId)
                            .collection("packingChecklist").document(id)
                            .delete();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error deleting packing item", e);
            }
        });
    }

    // ---- Firestore Sync ------------------------------------------

    public void saveItemToFirestore(PackingItemEntity item) {
        if (item == null || item.tripId == null) return;

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : (item.userId != null ? item.userId : "anonymous");

        if ("anonymous".equals(uid)) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", item.id);
        map.put("tripId", item.tripId);
        map.put("userId", uid);
        map.put("title", item.title != null ? item.title : "");
        map.put("category", item.category != null ? item.category : PackingItemEntity.CAT_ESSENTIALS);
        map.put("priority", item.priority != null ? item.priority : PackingItemEntity.PRIORITY_MEDIUM);
        map.put("isCompleted", item.isCompleted);
        map.put("reminderTimeMs", item.reminderTimeMs);
        map.put("reminderString", item.reminderString != null ? item.reminderString : "");
        map.put("templateType", item.templateType != null ? item.templateType : PackingItemEntity.TEMPLATE_CUSTOM);
        map.put("isAutoSuggested", item.isAutoSuggested);
        map.put("createdAtMs", item.createdAtMs);
        map.put("syncStatus", SyncStatus.SYNCED);

        // Path: users/{uid}/trips/{tripId}/packingChecklist/{itemId}
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(item.tripId)
                .collection("packingChecklist").document(item.id)
                .set(map, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() -> packingDao.updateSyncStatus(item.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Failed to sync packing item to Firestore", e));
    }

    public void syncChecklistFromFirestore(String tripId) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || tripId == null) return;

        String uid = currentUser.getUid();
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(tripId)
                .collection("packingChecklist")
                .get()
                .addOnSuccessListener((QuerySnapshot snapshots) -> {
                    AppDatabase.getDatabaseExecutor().execute(() -> {
                        List<PackingItemEntity> restoredList = new ArrayList<>();
                        if (snapshots != null && !snapshots.isEmpty()) {
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                PackingItemEntity item = parseItemFromSnapshot(doc, uid, tripId);
                                if (item != null) {
                                    restoredList.add(item);
                                }
                            }
                        }
                        if (!restoredList.isEmpty()) {
                            packingDao.insertAll(restoredList);
                        }
                    });
                })
                .addOnFailureListener(e -> Log.w(TAG, "Failed to fetch packing checklist from Firestore", e));
    }

    private PackingItemEntity parseItemFromSnapshot(DocumentSnapshot doc, String uid, String tripId) {
        if (doc == null || !doc.exists()) return null;
        try {
            PackingItemEntity item = new PackingItemEntity();
            item.id = doc.getId();
            item.tripId = tripId;
            item.userId = uid;
            item.title = doc.getString("title");

            item.category = doc.getString("category");
            if (item.category == null) item.category = PackingItemEntity.CAT_ESSENTIALS;

            item.priority = doc.getString("priority");
            if (item.priority == null) item.priority = PackingItemEntity.PRIORITY_MEDIUM;

            Boolean comp = doc.getBoolean("isCompleted");
            item.isCompleted = comp != null ? comp : false;

            Long rem = doc.getLong("reminderTimeMs");
            item.reminderTimeMs = rem != null ? rem : 0L;
            item.reminderString = doc.getString("reminderString");

            item.templateType = doc.getString("templateType");
            if (item.templateType == null) item.templateType = PackingItemEntity.TEMPLATE_CUSTOM;

            Boolean auto = doc.getBoolean("isAutoSuggested");
            item.isAutoSuggested = auto != null ? auto : false;

            Long cr = doc.getLong("createdAtMs");
            item.createdAtMs = cr != null ? cr : System.currentTimeMillis();

            item.syncStatus = SyncStatus.SYNCED;
            return item;
        } catch (Exception e) {
            return null;
        }
    }
}
