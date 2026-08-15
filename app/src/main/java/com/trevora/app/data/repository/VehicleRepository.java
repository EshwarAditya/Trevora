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
import com.trevora.app.data.local.dao.VehicleDao;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.firebase.FirestoreManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Repository managing user vehicles in local Room DB and Firebase Firestore `users/{uid}/vehicles/`.
 */
public class VehicleRepository {

    private static final String TAG = "VehicleRepository";
    private static volatile VehicleRepository instance;

    private final Context context;
    private final VehicleDao vehicleDao;
    private final Handler mainHandler;

    public interface VehicleCallback {
        void onSuccess(List<VehicleEntity> vehicles);
        void onError(Exception e);
    }

    private VehicleRepository(Context context) {
        this.context = context.getApplicationContext();
        AppDatabase db = AppDatabase.getInstance(this.context);
        this.vehicleDao = db.vehicleDao();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static VehicleRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (VehicleRepository.class) {
                if (instance == null) {
                    instance = new VehicleRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<List<VehicleEntity>> getAllVehiclesLiveData() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";
        return vehicleDao.getAllVehiclesLiveData(userId);
    }

    public void ensureDefaultVehiclesExist(@Nullable VehicleCallback callback) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                List<VehicleEntity> existing = vehicleDao.getAllVehicles(userId);
                if (existing == null || existing.isEmpty()) {
                    List<VehicleEntity> defaults = new ArrayList<>();

                    VehicleEntity car = new VehicleEntity(userId, "Personal Sedan Car", VehicleEntity.TYPE_CAR,
                            VehicleEntity.FUEL_PETROL, 16.5, 0.0, 45.0, "", true);
                    defaults.add(car);

                    VehicleEntity evCar = new VehicleEntity(userId, "Tata Nexon EV", VehicleEntity.TYPE_EV_CAR,
                            VehicleEntity.FUEL_ELECTRIC, 7.5, 40.5, 0.0, VehicleEntity.CONNECTOR_CCS2, false);
                    defaults.add(evCar);

                    VehicleEntity bike = new VehicleEntity(userId, "Royal Enfield Himalayan", VehicleEntity.TYPE_MOTORCYCLE,
                            VehicleEntity.FUEL_PETROL, 32.0, 0.0, 15.0, "", false);
                    defaults.add(bike);

                    VehicleEntity evBike = new VehicleEntity(userId, "Ather 450X EV Scooter", VehicleEntity.TYPE_EV_BIKE,
                            VehicleEntity.FUEL_ELECTRIC, 35.0, 3.7, 0.0, VehicleEntity.CONNECTOR_LEV, false);
                    defaults.add(evBike);

                    vehicleDao.insertAll(defaults);
                    for (VehicleEntity v : defaults) {
                        saveVehicleToFirestore(v);
                    }
                    existing = defaults;
                }

                if (callback != null) {
                    final List<VehicleEntity> resultList = existing;
                    mainHandler.post(() -> callback.onSuccess(resultList));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error seeding default vehicles", e);
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    public void setPreferredVehicle(String vehicleId, @Nullable Runnable onSuccess) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                vehicleDao.clearPreferredVehicle(userId);
                vehicleDao.setPreferredVehicle(vehicleId);

                VehicleEntity vehicle = vehicleDao.getById(vehicleId);
                if (vehicle != null) {
                    vehicle.isPreferred = true;
                    saveVehicleToFirestore(vehicle);
                }

                if (onSuccess != null) {
                    mainHandler.post(onSuccess);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error setting preferred vehicle", e);
            }
        });
    }

    public void addCustomVehicle(String name, String type, String fuelType, double mileage,
                                 double batteryKwh, double fuelTankLiters, String connector,
                                 boolean isPreferred, @Nullable Runnable onSuccess) {

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String userId = currentUser != null ? currentUser.getUid() : "anonymous";

        AppDatabase.getDatabaseExecutor().execute(() -> {
            try {
                if (isPreferred) {
                    vehicleDao.clearPreferredVehicle(userId);
                }
                VehicleEntity v = new VehicleEntity(userId, name, type, fuelType, mileage, batteryKwh, fuelTankLiters, connector, isPreferred);
                vehicleDao.insert(v);
                saveVehicleToFirestore(v);

                if (onSuccess != null) {
                    mainHandler.post(onSuccess);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error adding custom vehicle", e);
            }
        });
    }

    public void saveVehicleToFirestore(VehicleEntity vehicle) {
        if (vehicle == null) return;
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String uid = currentUser != null ? currentUser.getUid() : (vehicle.userId != null ? vehicle.userId : "anonymous");

        if ("anonymous".equals(uid)) return;

        Map<String, Object> map = new HashMap<>();
        map.put("id", vehicle.id);
        map.put("userId", uid);
        map.put("name", vehicle.name != null ? vehicle.name : "Vehicle");
        map.put("vehicleType", vehicle.vehicleType != null ? vehicle.vehicleType : VehicleEntity.TYPE_CAR);
        map.put("fuelType", vehicle.fuelType != null ? vehicle.fuelType : VehicleEntity.FUEL_PETROL);
        map.put("mileage", vehicle.mileage);
        map.put("batteryCapacityKwh", vehicle.batteryCapacityKwh);
        map.put("fuelTankCapacityLiters", vehicle.fuelTankCapacityLiters);
        map.put("chargingConnector", vehicle.chargingConnector != null ? vehicle.chargingConnector : "");
        map.put("isPreferred", vehicle.isPreferred);
        map.put("createdAtMs", vehicle.createdAtMs);
        map.put("syncStatus", SyncStatus.SYNCED);

        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("vehicles").document(vehicle.id)
                .set(map, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(aVoid -> AppDatabase.getDatabaseExecutor().execute(() -> vehicleDao.updateSyncStatus(vehicle.id, SyncStatus.SYNCED)))
                .addOnFailureListener(e -> Log.w(TAG, "Failed to sync vehicle to Firestore", e));
    }

    public void syncVehiclesFromFirestore() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        String uid = currentUser.getUid();
        FirestoreManager.getInstance().getDb()
                .collection("users").document(uid)
                .collection("vehicles")
                .get()
                .addOnSuccessListener((QuerySnapshot snapshots) -> {
                    AppDatabase.getDatabaseExecutor().execute(() -> {
                        List<VehicleEntity> restoredList = new ArrayList<>();
                        if (snapshots != null && !snapshots.isEmpty()) {
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                VehicleEntity v = parseVehicleFromSnapshot(doc, uid);
                                if (v != null) restoredList.add(v);
                            }
                        }
                        if (!restoredList.isEmpty()) {
                            vehicleDao.insertAll(restoredList);
                        } else {
                            ensureDefaultVehiclesExist(null);
                        }
                    });
                })
                .addOnFailureListener(e -> Log.w(TAG, "Failed to fetch vehicles from Firestore", e));
    }

    private VehicleEntity parseVehicleFromSnapshot(DocumentSnapshot doc, String uid) {
        if (doc == null || !doc.exists()) return null;
        try {
            VehicleEntity v = new VehicleEntity();
            v.id = doc.getId();
            v.userId = uid;
            v.name = doc.getString("name");

            v.vehicleType = doc.getString("vehicleType");
            if (v.vehicleType == null) v.vehicleType = VehicleEntity.TYPE_CAR;

            v.fuelType = doc.getString("fuelType");
            if (v.fuelType == null) v.fuelType = VehicleEntity.FUEL_PETROL;

            Double m = doc.getDouble("mileage");
            v.mileage = m != null ? m : 15.0;

            Double bat = doc.getDouble("batteryCapacityKwh");
            v.batteryCapacityKwh = bat != null ? bat : 0.0;

            Double tank = doc.getDouble("fuelTankCapacityLiters");
            v.fuelTankCapacityLiters = tank != null ? tank : 45.0;

            v.chargingConnector = doc.getString("chargingConnector");

            Boolean pref = doc.getBoolean("isPreferred");
            v.isPreferred = pref != null ? pref : false;

            Long cr = doc.getLong("createdAtMs");
            v.createdAtMs = cr != null ? cr : System.currentTimeMillis();

            v.syncStatus = SyncStatus.SYNCED;
            return v;
        } catch (Exception e) {
            return null;
        }
    }
}
