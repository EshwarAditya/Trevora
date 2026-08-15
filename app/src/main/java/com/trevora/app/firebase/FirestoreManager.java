package com.trevora.app.firebase;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.Map;

/**
 * Centralized Firestore manager configured with unlimited offline persistence,
 * automatic offline caching, and user-scoped subcollection helpers.
 */
public class FirestoreManager {
    private static FirestoreManager instance;
    private final FirebaseFirestore db;

    private FirestoreManager() {
        db = FirebaseFirestore.getInstance();
        try {
            FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                    .build();
            db.setFirestoreSettings(settings);
        } catch (Exception ignored) {
            // Settings can only be applied once on app startup
        }
    }

    public static synchronized FirestoreManager getInstance() {
        if (instance == null) {
            instance = new FirestoreManager();
        }
        return instance;
    }

    public FirebaseFirestore getDb() {
        return db;
    }

    public Task<Void> saveDocument(String collection, String documentId, Map<String, Object> data) {
        return db.collection(collection).document(documentId).set(data, SetOptions.merge());
    }

    public Task<DocumentReference> addDocument(String collection, Map<String, Object> data) {
        return db.collection(collection).add(data);
    }

    public Task<DocumentSnapshot> getDocument(String collection, String documentId) {
        return db.collection(collection).document(documentId).get();
    }

    public Task<QuerySnapshot> getCollection(String collection) {
        return db.collection(collection).get();
    }
    
    public Task<Void> deleteDocument(String collection, String documentId) {
        return db.collection(collection).document(documentId).delete();
    }

    // ---- User-Scoped (users/{uid}) Helper Methods ----

    public Task<Void> saveUserDocument(String uid, Map<String, Object> data) {
        return db.collection("users").document(uid).set(data, SetOptions.merge());
    }

    public Task<DocumentSnapshot> getUserDocument(String uid) {
        return db.collection("users").document(uid).get();
    }

    public Task<Void> saveUserSubdocument(String uid, String subcollection, String documentId, Map<String, Object> data) {
        return db.collection("users").document(uid).collection(subcollection).document(documentId).set(data, SetOptions.merge());
    }

    public Task<DocumentSnapshot> getUserSubdocument(String uid, String subcollection, String documentId) {
        return db.collection("users").document(uid).collection(subcollection).document(documentId).get();
    }

    public Task<QuerySnapshot> getUserSubcollection(String uid, String subcollection) {
        return db.collection("users").document(uid).collection(subcollection).get();
    }

    public Task<Void> deleteUserSubdocument(String uid, String subcollection, String documentId) {
        return db.collection("users").document(uid).collection(subcollection).document(documentId).delete();
    }

    // ---- WriteBatch & Transaction Optimization Helpers ----

    public com.google.firebase.firestore.WriteBatch createBatch() {
        return db.batch();
    }

    public Task<Void> commitBatch(com.google.firebase.firestore.WriteBatch batch) {
        return batch != null ? batch.commit() : com.google.android.gms.tasks.Tasks.forResult(null);
    }

    public <T> Task<T> runTransaction(com.google.firebase.firestore.Transaction.Function<T> updateFunction) {
        return db.runTransaction(updateFunction);
    }

    // ---- Real-time Snapshot Listener & Pagination Helpers ----

    public com.google.firebase.firestore.ListenerRegistration listenToUserSubcollection(
            String uid, String subcollection, com.google.firebase.firestore.EventListener<QuerySnapshot> listener) {
        return db.collection("users").document(uid).collection(subcollection).addSnapshotListener(listener);
    }

    public com.google.firebase.firestore.Query buildPaginatedQuery(
            String collectionPath, String orderByField, int limit, DocumentSnapshot startAfterDoc) {
        com.google.firebase.firestore.Query query = db.collection(collectionPath)
                .orderBy(orderByField, com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(limit);
        if (startAfterDoc != null) {
            query = query.startAfter(startAfterDoc);
        }
        return query;
    }
}
