package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.FavoriteDao;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.firebase.FirestoreManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository handling Room DB caching and Firestore cloud sync for Favorite Places
 * under users/{uid}/favorites/{favoriteId}.
 */
public class FavoriteRepository {

    private static volatile FavoriteRepository instance;
    private final FavoriteDao favoriteDao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private FavoriteRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
        this.favoriteDao = db.favoriteDao();
    }

    public static FavoriteRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (FavoriteRepository.class) {
                if (instance == null) {
                    instance = new FavoriteRepository(context);
                }
            }
        }
        return instance;
    }

    public void addFavorite(FavoriteEntity favorite, SimpleCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user != null) favorite.userId = user.getUid();

                favoriteDao.insert(favorite);
                syncFavoriteToFirestore(favorite);

                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void deleteFavorite(FavoriteEntity favorite, SimpleCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                favoriteDao.delete(favorite);
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                String uid = user != null ? user.getUid() : "anonymous";
                if (!"anonymous".equals(uid)) {
                    FirestoreManager.getInstance().deleteUserSubdocument(uid, "favorites", favorite.id);
                }

                if (callback != null) {
                    mainHandler.post(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void getFavorites(String userId, Callback<List<FavoriteEntity>> callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<FavoriteEntity> list = favoriteDao.getAllByUser(userId);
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

    private void syncFavoriteToFirestore(FavoriteEntity favorite) {
        if (favorite == null || favorite.userId == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", favorite.id);
        map.put("userId", favorite.userId);
        map.put("name", favorite.name != null ? favorite.name : "");
        map.put("latitude", favorite.latitude);
        map.put("longitude", favorite.longitude);
        map.put("category", favorite.category != null ? favorite.category : FavoriteEntity.CATEGORY_CUSTOM);
        map.put("photoUrl", favorite.photoUrl != null ? favorite.photoUrl : "");
        map.put("address", favorite.address != null ? favorite.address : "");
        map.put("dateAddedMs", favorite.dateAddedMs);
        map.put("dateAddedString", favorite.dateAddedString != null ? favorite.dateAddedString : "");
        map.put("notes", favorite.notes != null ? favorite.notes : "");
        map.put("lastUpdatedMs", favorite.lastUpdatedMs);

        FirestoreManager.getInstance().saveUserSubdocument(favorite.userId, "favorites", favorite.id, map)
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() ->
                        favoriteDao.updateSyncStatus(favorite.id, SyncStatus.SYNCED)));
    }
}
