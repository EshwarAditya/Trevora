package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.dao.EmergencyContactDao;
import com.trevora.app.data.local.entity.EmergencyContactEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.firebase.FirestoreManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository handling Room DB caching and Firestore cloud sync for Emergency Contacts
 * under users/{uid}/emergencyContacts/{contactId}.
 */
public class EmergencyContactRepository {

    private static volatile EmergencyContactRepository instance;
    private final EmergencyContactDao contactDao;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(Exception e);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private EmergencyContactRepository(Context context) {
        AppDatabase db = AppDatabase.getInstance(context.getApplicationContext());
        this.contactDao = db.emergencyContactDao();
    }

    public static EmergencyContactRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (EmergencyContactRepository.class) {
                if (instance == null) {
                    instance = new EmergencyContactRepository(context);
                }
            }
        }
        return instance;
    }

    public void saveContact(EmergencyContactEntity contact, SimpleCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                if (user != null) contact.userId = user.getUid();

                contactDao.insert(contact);
                syncContactToFirestore(contact);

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

    public void deleteContact(EmergencyContactEntity contact, SimpleCallback callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                contactDao.delete(contact);
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                String uid = user != null ? user.getUid() : "anonymous";
                if (!"anonymous".equals(uid)) {
                    FirestoreManager.getInstance().deleteUserSubdocument(uid, "emergencyContacts", contact.id);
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

    public void getContacts(String userId, Callback<List<EmergencyContactEntity>> callback) {
        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<EmergencyContactEntity> list = contactDao.getAllByUser(userId);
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

    private void syncContactToFirestore(EmergencyContactEntity contact) {
        if (contact == null || contact.userId == null) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", contact.id);
        map.put("userId", contact.userId);
        map.put("name", contact.name != null ? contact.name : "");
        map.put("relationship", contact.relationship != null ? contact.relationship : EmergencyContactEntity.CATEGORY_FAMILY);
        map.put("phoneNumber", contact.phoneNumber != null ? contact.phoneNumber : "");
        map.put("photoUrl", contact.photoUrl != null ? contact.photoUrl : "");
        map.put("priority", contact.priority);
        map.put("lastUpdatedMs", contact.lastUpdatedMs);

        FirestoreManager.getInstance().saveUserSubdocument(contact.userId, "emergencyContacts", contact.id, map)
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() ->
                        contactDao.updateSyncStatus(contact.id, SyncStatus.SYNCED)));
    }

    public void syncContactsFromFirestore(SimpleCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (callback != null) callback.onError(new Exception("User not authenticated"));
            return;
        }
        String uid = user.getUid();
        FirestoreManager.getInstance().getUserSubcollection(uid, "emergencyContacts")
                .addOnSuccessListener(query -> AppDatabase.getDatabaseExecutor().execute(() -> {
                    if (query != null && !query.isEmpty()) {
                        for (com.google.firebase.firestore.DocumentSnapshot doc : query.getDocuments()) {
                            EmergencyContactEntity contact = new EmergencyContactEntity();
                            contact.id = doc.getId();
                            contact.userId = uid;
                            contact.name = doc.getString("name");
                            contact.relationship = doc.getString("relationship");
                            contact.phoneNumber = doc.getString("phoneNumber");
                            contact.photoUrl = doc.getString("photoUrl");
                            Long prio = doc.getLong("priority");
                            contact.priority = prio != null ? prio.intValue() : 1;
                            contact.syncStatus = SyncStatus.SYNCED;
                            contactDao.insert(contact);
                        }
                    }
                    if (callback != null) mainHandler.post(callback::onSuccess);
                }))
                .addOnFailureListener(e -> {
                    if (callback != null) mainHandler.post(() -> callback.onError(e));
                });
    }
}
