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
import com.trevora.app.data.local.dao.ExpenseDao;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.firebase.FirestoreManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repository for managing Trip Expenses in local Room database cache
 * and synchronizing with Firebase Firestore under `users/{uid}/trips/{tripId}/expenses/{expenseId}`.
 */
public class ExpenseRepository {

    private static final String TAG = "ExpenseRepository";
    private static volatile ExpenseRepository instance;

    private final Context context;
    private final ExpenseDao expenseDao;
    private final Handler mainHandler;

    public interface ExpenseCallback {
        void onSuccess(ExpenseEntity expense);
        void onError(Exception e);
    }

    public interface ExpenseListCallback {
        void onSuccess(List<ExpenseEntity> expenses);
        void onError(Exception e);
    }

    public interface TotalCallback {
        void onSuccess(double total);
        void onError(Exception e);
    }

    private ExpenseRepository(Context context) {
        this.context = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(this.context);
        this.expenseDao = db.expenseDao();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static ExpenseRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (ExpenseRepository.class) {
                if (instance == null) {
                    instance = new ExpenseRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<List<ExpenseEntity>> getExpensesLiveData(String tripId) {
        return expenseDao.getExpensesLiveData(tripId);
    }

    public LiveData<Double> getTotalExpenseLiveData(String tripId) {
        return expenseDao.getTotalExpenseLiveData(tripId);
    }

    public void getExpensesForTrip(String tripId, ExpenseListCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<ExpenseEntity> list = expenseDao.getExpensesForTrip(tripId);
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

    public interface DuplicateCheckCallback {
        void onResult(boolean isDuplicate);
    }

    public void isDuplicateExpense(String tripId, String rawData, double amount, String description, String paymentMethod, DuplicateCheckCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                int countRaw = (rawData != null && !rawData.trim().isEmpty() && !"{}".equals(rawData))
                        ? expenseDao.countDuplicateRawData(tripId, rawData) : 0;
                int countMatch = expenseDao.countMatchingExpense(tripId, amount, description, paymentMethod);
                boolean isDuplicate = countRaw > 0 || countMatch > 0;
                if (callback != null) {
                    mainHandler.post(() -> callback.onResult(isDuplicate));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onResult(false));
                }
            }
        });
    }

    public void addExpense(String tripId, double amount, String category, String description,
                           String paymentMethod, double lat, double lon, @Nullable String receiptPhotoUrl,
                           @Nullable ExpenseCallback callback) {
        addExpense(tripId, amount, category, description, paymentMethod, lat, lon, receiptPhotoUrl, false, "{}", callback);
    }

    public void addExpense(String tripId, double amount, String category, String description,
                           String paymentMethod, double lat, double lon, @Nullable String receiptPhotoUrl,
                           boolean isAutoImported, @Nullable String rawTransactionData,
                           @Nullable ExpenseCallback callback) {

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                String resolvedAddress = resolveAddress(lat, lon);
                ExpenseEntity entity = new ExpenseEntity(tripId, userId, amount, category, description, paymentMethod, lat, lon, resolvedAddress);
                if (receiptPhotoUrl != null && !receiptPhotoUrl.isEmpty()) {
                    entity.receiptPhotoUrl = receiptPhotoUrl;
                }
                entity.isAutoImported = isAutoImported;
                entity.rawTransactionData = rawTransactionData != null ? rawTransactionData : "{}";

                expenseDao.insert(entity);
                saveExpenseToFirestore(entity);

                // Automatically synchronize recorded expense with Smart Trip Timeline Repository
                TimelineRepository.getInstance(context).recordExpenseAdded(
                        tripId, amount, "INR", category, description, lat, lon, 0, null);

                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(entity));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error adding trip expense", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void deleteExpense(String tripId, String expenseId, @Nullable Runnable onSuccess) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                expenseDao.deleteById(expenseId);
                if (!"anonymous".equals(uid) && tripId != null) {
                    FirestoreManager.getInstance().getDb()
                            .collection("users").document(uid)
                            .collection("trips").document(tripId)
                            .collection("expenses").document(expenseId)
                            .delete();
                }
                if (onSuccess != null) {
                    mainHandler.post(onSuccess);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to delete expense", e);
            }
        });
    }

    // ---- Firestore Sync ------------------------------------------

    public void saveExpenseToFirestore(ExpenseEntity entity) {
        if (entity == null || entity.tripId == null) return;

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : (entity.userId != null ? entity.userId : "anonymous");

        if ("anonymous".equals(uid)) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", entity.id);
        map.put("tripId", entity.tripId);
        map.put("userId", uid);
        map.put("amount", entity.amount);
        map.put("currency", entity.currency != null ? entity.currency : "INR");
        map.put("category", entity.category != null ? entity.category : ExpenseEntity.CAT_MISC);
        map.put("description", entity.description != null ? entity.description : "");
        map.put("paymentMethod", entity.paymentMethod != null ? entity.paymentMethod : ExpenseEntity.METHOD_CASH);
        map.put("timestampMs", entity.timestampMs);
        map.put("timeString", entity.timeString != null ? entity.timeString : ExpenseEntity.formatTimeString(entity.timestampMs));
        map.put("latitude", entity.latitude);
        map.put("longitude", entity.longitude);
        map.put("address", entity.address != null ? entity.address : "");
        map.put("receiptPhotoUrl", entity.receiptPhotoUrl != null ? entity.receiptPhotoUrl : "");
        map.put("isAutoImported", entity.isAutoImported);
        map.put("rawTransactionData", entity.rawTransactionData != null ? entity.rawTransactionData : "{}");
        map.put("createdAtMs", entity.createdAtMs);
        map.put("syncStatus", SyncStatus.SYNCED);

        // Path: users/{uid}/trips/{tripId}/expenses/{expenseId}
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(entity.tripId)
                .collection("expenses").document(entity.id)
                .set(map, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() -> expenseDao.updateSyncStatus(entity.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Failed to sync expense to Firestore", e));
    }

    public void syncExpensesFromFirestore(String tripId, @Nullable ExpenseListCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null || tripId == null) {
            if (callback != null) callback.onError(new Exception("User or tripId invalid"));
            return;
        }

        String uid = currentUser.getUid();
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("trips").document(tripId)
                .collection("expenses")
                .get()
                .addOnSuccessListener((QuerySnapshot snapshots) -> {
                    AppDatabase.getDatabaseExecutor().execute(() -> {
                        List<ExpenseEntity> restoredList = new ArrayList<>();
                        if (snapshots != null && !snapshots.isEmpty()) {
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                ExpenseEntity item = parseExpenseFromSnapshot(doc, uid, tripId);
                                if (item != null) {
                                    restoredList.add(item);
                                }
                            }
                        }
                        if (!restoredList.isEmpty()) {
                            expenseDao.insertAll(restoredList);
                        }
                        if (callback != null) {
                            mainHandler.post(() -> callback.onSuccess(restoredList));
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Failed to fetch expenses from Firestore", e);
                    if (callback != null) {
                        mainHandler.post(() -> callback.onError(e));
                    }
                });
    }

    private ExpenseEntity parseExpenseFromSnapshot(DocumentSnapshot doc, String uid, String tripId) {
        if (doc == null || !doc.exists()) return null;
        try {
            ExpenseEntity entity = new ExpenseEntity();
            entity.id = doc.getId();
            entity.tripId = tripId;
            entity.userId = uid;

            Double amt = doc.getDouble("amount");
            entity.amount = amt != null ? amt : 0.0;

            entity.currency = doc.getString("currency");
            if (entity.currency == null) entity.currency = "INR";

            entity.category = doc.getString("category");
            if (entity.category == null) entity.category = ExpenseEntity.CAT_MISC;

            entity.description = doc.getString("description");
            entity.paymentMethod = doc.getString("paymentMethod");
            if (entity.paymentMethod == null) entity.paymentMethod = ExpenseEntity.METHOD_CASH;

            Long ts = doc.getLong("timestampMs");
            entity.timestampMs = ts != null ? ts : System.currentTimeMillis();

            entity.timeString = doc.getString("timeString");
            if (entity.timeString == null) entity.timeString = ExpenseEntity.formatTimeString(entity.timestampMs);

            Double lat = doc.getDouble("latitude");
            entity.latitude = lat != null ? lat : 0.0;

            Double lon = doc.getDouble("longitude");
            entity.longitude = lon != null ? lon : 0.0;

            entity.address = doc.getString("address");
            if (entity.address == null) entity.address = String.format(Locale.US, "%.4f, %.4f", entity.latitude, entity.longitude);

            entity.receiptPhotoUrl = doc.getString("receiptPhotoUrl");

            Boolean auto = doc.getBoolean("isAutoImported");
            entity.isAutoImported = auto != null ? auto : false;

            entity.rawTransactionData = doc.getString("rawTransactionData");

            Long cr = doc.getLong("createdAtMs");
            entity.createdAtMs = cr != null ? cr : System.currentTimeMillis();

            entity.syncStatus = SyncStatus.SYNCED;
            return entity;
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveAddress(double lat, double lon) {
        if (lat == 0.0 && lon == 0.0) return "General Location";
        try {
            Geocoder geocoder = new Geocoder(context, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(lat, lon, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address addr = addresses.get(0);
                if (addr.getLocality() != null) return addr.getLocality();
                if (addr.getAddressLine(0) != null) return addr.getAddressLine(0);
            }
        } catch (Exception ignored) {}
        return String.format(Locale.US, "%.4f° N, %.4f° E", lat, lon);
    }
}
