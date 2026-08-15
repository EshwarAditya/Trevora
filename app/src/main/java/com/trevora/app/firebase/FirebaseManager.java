package com.trevora.app.firebase;

import android.content.Context;

import com.google.firebase.FirebaseApp;

public class FirebaseManager {
    private static FirebaseManager instance;
    private final AuthManager authManager;
    private final FirestoreManager firestoreManager;
    private final StorageManager storageManager;

    private FirebaseManager() {
        authManager = AuthManager.getInstance();
        firestoreManager = FirestoreManager.getInstance();
        storageManager = StorageManager.getInstance();
    }

    public static synchronized FirebaseManager getInstance() {
        if (instance == null) {
            instance = new FirebaseManager();
        }
        return instance;
    }
    
    public static void initialize(Context context) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context);
        }
    }

    public AuthManager getAuth() {
        return authManager;
    }

    public FirestoreManager getFirestore() {
        return firestoreManager;
    }

    public StorageManager getStorage() {
        return storageManager;
    }
}
