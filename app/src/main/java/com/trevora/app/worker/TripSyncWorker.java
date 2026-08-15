package com.trevora.app.worker;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.WriteBatch;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.EmergencyContactEntity;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.NearbyAlertEntity;
import com.trevora.app.data.local.entity.NotificationHistoryEntity;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.local.entity.RouteEntity;
import com.trevora.app.data.local.entity.SosAlertEntity;
import com.trevora.app.data.local.entity.SyncStatus;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TouristAlertSettingsEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.UserEntity;
import com.trevora.app.data.local.entity.VehicleEntity;
import com.trevora.app.firebase.FirestoreManager;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Authoritative WorkManager worker that flushes all pending local Room DB entities
 * (Trips, Routes, Timeline, Expenses, Packing, Vehicles, Favorites, Emergency Contacts, SOS, Notifications, Nearby Alerts, Settings, User Profiles)
 * to Firestore under users/{uid}/... subcollections.
 */
public class TripSyncWorker extends Worker {

    private static final String TAG = "TripSyncWorker";

    public TripSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        if (getRunAttemptCount() > 5) {
            Log.w(TAG, "Exceeded maximum retry attempts (5). Halting worker to prevent infinite retries.");
            return Result.failure();
        }

        Log.d(TAG, "Starting comprehensive offline-first synchronization across all 13 user-owned entities");
        AppDatabase db = AppDatabase.getInstance(getApplicationContext());
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String currentUid = currentUser != null ? currentUser.getUid() : "anonymous";

        if ("anonymous".equals(currentUid)) {
            Log.d(TAG, "Guest user active — skipping cloud upload to protect user privacy");
            return Result.success();
        }

        boolean hasError = false;

        // 1. Sync User Profile
        try {
            List<UserEntity> pendingUsers = db.userDao().getPendingSync();
            for (UserEntity user : pendingUsers) {
                if (user.uid == null || "anonymous".equals(user.uid)) continue;
                Map<String, Object> map = new HashMap<>();
                map.put("uid", user.uid);
                map.put("email", user.email != null ? user.email : "");
                map.put("displayName", user.displayName != null ? user.displayName : "");
                map.put("photoUrl", user.photoUrl != null ? user.photoUrl : "");
                map.put("lastUpdatedMs", user.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(user.uid)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.userDao().updateSyncStatus(user.uid, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing User Profile", e);
            hasError = true;
        }

        // 2. Sync Pending Trips
        try {
            List<TripEntity> pendingTrips = db.tripDao().getPendingSync();
            for (TripEntity trip : pendingTrips) {
                String uid = (trip.userId != null && !"anonymous".equals(trip.userId)) ? trip.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", trip.id);
                map.put("userId", uid);
                map.put("title", trip.title != null ? trip.title : "");
                map.put("destination", trip.destination != null ? trip.destination : "");
                map.put("description", trip.description != null ? trip.description : "");
                map.put("dateString", trip.dateString != null ? trip.dateString : TripEntity.formatDateString(trip.startDateMs));
                map.put("distanceKm", trip.distanceKm);
                map.put("durationMs", trip.durationMs);
                map.put("avgSpeed", trip.avgSpeed);
                map.put("maxSpeed", trip.maxSpeed);
                map.put("notes", trip.notes != null ? trip.notes : "");
                map.put("photosJson", trip.photosJson != null ? trip.photosJson : "[]");
                map.put("visitedPlacesJson", trip.visitedPlacesJson != null ? trip.visitedPlacesJson : "[]");
                map.put("weather", trip.weather != null ? trip.weather : "Not recorded");
                map.put("isFavorite", trip.isFavorite);
                map.put("coordinatesJson", trip.coordinatesJson != null ? trip.coordinatesJson : "[]");
                map.put("startDateMs", trip.startDateMs);
                map.put("endDateMs", trip.endDateMs);
                map.put("createdAtMs", trip.createdAtMs);
                map.put("lastUpdatedMs", trip.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("trips").document(trip.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.tripDao().updateSyncStatus(trip.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Trips", e);
            hasError = true;
        }

        // 3. Sync Pending Routes
        try {
            List<RouteEntity> pendingRoutes = db.routeDao().getPendingSync();
            for (RouteEntity route : pendingRoutes) {
                String uid = (route.userId != null && !"anonymous".equals(route.userId)) ? route.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", route.id);
                map.put("userId", uid);
                map.put("tripId", route.tripId != null ? route.tripId : "");
                map.put("name", route.name != null ? route.name : "");
                map.put("distanceKm", route.distanceKm);
                map.put("durationMs", route.durationMs);
                map.put("coordinatesJson", route.coordinatesJson != null ? route.coordinatesJson : "[]");
                map.put("recordedAtMs", route.recordedAtMs);
                map.put("lastUpdatedMs", route.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("routes").document(route.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.routeDao().updateSyncStatus(route.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Routes", e);
            hasError = true;
        }

        // 4. Sync Pending Timeline Events
        try {
            List<TimelineEntity> pendingTimeline = db.timelineDao().getPendingSync();
            for (TimelineEntity item : pendingTimeline) {
                String uid = (item.userId != null && !"anonymous".equals(item.userId)) ? item.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", item.id);
                map.put("tripId", item.tripId != null ? item.tripId : "");
                map.put("userId", uid);
                map.put("eventType", item.eventType != null ? item.eventType : "");
                map.put("title", item.title != null ? item.title : "");
                map.put("description", item.description != null ? item.description : "");
                map.put("timestampMs", item.timestampMs);
                map.put("timeString", item.timeString != null ? item.timeString : "");
                map.put("latitude", item.latitude);
                map.put("longitude", item.longitude);
                map.put("address", item.address != null ? item.address : "");
                map.put("speed", item.speed);
                map.put("weather", item.weather != null ? item.weather : "");
                map.put("extraDataJson", item.extraDataJson != null ? item.extraDataJson : "{}");
                map.put("createdAtMs", item.createdAtMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("timeline").document(item.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.timelineDao().updateSyncStatus(item.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Timeline", e);
            hasError = true;
        }

        // 5. Sync Pending Expenses
        try {
            List<ExpenseEntity> pendingExpenses = db.expenseDao().getPendingSync();
            for (ExpenseEntity expense : pendingExpenses) {
                String uid = (expense.userId != null && !"anonymous".equals(expense.userId)) ? expense.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", expense.id);
                map.put("tripId", expense.tripId != null ? expense.tripId : "");
                map.put("userId", uid);
                map.put("amount", expense.amount);
                map.put("category", expense.category != null ? expense.category : "");
                map.put("description", expense.description != null ? expense.description : "");
                map.put("paymentMethod", expense.paymentMethod != null ? expense.paymentMethod : "");
                map.put("receiptPhotoUrl", expense.receiptPhotoUrl != null ? expense.receiptPhotoUrl : "");
                map.put("timestampMs", expense.timestampMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("trips").document(expense.tripId)
                        .collection("expenses").document(expense.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.expenseDao().updateSyncStatus(expense.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Expenses", e);
            hasError = true;
        }

        // 6. Sync Pending Packing Items
        try {
            List<PackingItemEntity> pendingPacking = db.packingDao().getPendingSync();
            for (PackingItemEntity item : pendingPacking) {
                String uid = (item.userId != null && !"anonymous".equals(item.userId)) ? item.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", item.id);
                map.put("tripId", item.tripId != null ? item.tripId : "");
                map.put("title", item.title != null ? item.title : "");
                map.put("category", item.category != null ? item.category : "");
                map.put("isCompleted", item.isCompleted);
                map.put("createdAtMs", item.createdAtMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("trips").document(item.tripId)
                        .collection("packingChecklist").document(item.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.packingDao().updateSyncStatus(item.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Packing Items", e);
            hasError = true;
        }

        // 7. Sync Vehicles
        try {
            List<VehicleEntity> pendingVehicles = db.vehicleDao().getPendingSync();
            for (VehicleEntity v : pendingVehicles) {
                String uid = (v.userId != null && !"anonymous".equals(v.userId)) ? v.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", v.id);
                map.put("userId", uid);
                map.put("name", v.name != null ? v.name : "");
                map.put("vehicleType", v.vehicleType != null ? v.vehicleType : "");
                map.put("fuelType", v.fuelType != null ? v.fuelType : "");
                map.put("mileage", v.mileage);
                map.put("batteryCapacityKwh", v.batteryCapacityKwh);
                map.put("fuelTankCapacityLiters", v.fuelTankCapacityLiters);
                map.put("chargingConnector", v.chargingConnector != null ? v.chargingConnector : "");
                map.put("isPreferred", v.isPreferred);
                map.put("createdAtMs", v.createdAtMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("vehicles").document(v.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.vehicleDao().updateSyncStatus(v.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Vehicles", e);
            hasError = true;
        }

        // 8. Sync Favorites
        try {
            List<FavoriteEntity> pendingFavs = db.favoriteDao().getPendingSync();
            for (FavoriteEntity fav : pendingFavs) {
                String uid = (fav.userId != null && !"anonymous".equals(fav.userId)) ? fav.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", fav.id);
                map.put("userId", uid);
                map.put("name", fav.name != null ? fav.name : "");
                map.put("category", fav.category != null ? fav.category : "");
                map.put("address", fav.address != null ? fav.address : "");
                map.put("latitude", fav.latitude);
                map.put("longitude", fav.longitude);
                map.put("photoUrl", fav.photoUrl != null ? fav.photoUrl : "");
                map.put("notes", fav.notes != null ? fav.notes : "");
                map.put("dateAddedMs", fav.dateAddedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("favorites").document(fav.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.favoriteDao().updateSyncStatus(fav.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Favorites", e);
            hasError = true;
        }

        // 9. Sync Emergency Contacts
        try {
            List<EmergencyContactEntity> pendingContacts = db.emergencyContactDao().getPendingSync();
            for (EmergencyContactEntity contact : pendingContacts) {
                String uid = (contact.userId != null && !"anonymous".equals(contact.userId)) ? contact.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", contact.id);
                map.put("userId", uid);
                map.put("name", contact.name != null ? contact.name : "");
                map.put("phoneNumber", contact.phoneNumber != null ? contact.phoneNumber : "");
                map.put("relationship", contact.relationship != null ? contact.relationship : "");
                map.put("priority", contact.priority);
                map.put("photoUrl", contact.photoUrl != null ? contact.photoUrl : "");
                map.put("lastUpdatedMs", contact.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("contacts").document(contact.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.emergencyContactDao().updateSyncStatus(contact.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Emergency Contacts", e);
            hasError = true;
        }

        // 10. Sync SOS Alerts
        try {
            List<SosAlertEntity> pendingSos = db.sosAlertDao().getPendingSync();
            for (SosAlertEntity sos : pendingSos) {
                String uid = (sos.userId != null && !"anonymous".equals(sos.userId)) ? sos.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", sos.id);
                map.put("userId", uid);
                map.put("timestampMs", sos.timestampMs);
                map.put("dateString", sos.dateString != null ? sos.dateString : "");
                map.put("latitude", sos.latitude);
                map.put("longitude", sos.longitude);
                map.put("address", sos.address != null ? sos.address : "");
                map.put("osmUrl", sos.osmUrl != null ? sos.osmUrl : "");
                map.put("batteryLevel", sos.batteryLevel);
                map.put("networkType", sos.networkType != null ? sos.networkType : "");
                map.put("tripName", sos.tripName != null ? sos.tripName : "");
                map.put("contactsSent", sos.contactsSent != null ? sos.contactsSent : "");
                map.put("status", sos.status != null ? sos.status : "");

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("sos").document(sos.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.sosAlertDao().updateSyncStatus(sos.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing SOS Alerts", e);
            hasError = true;
        }

        // 11. Sync Notifications History
        try {
            List<NotificationHistoryEntity> pendingNotifs = db.notificationHistoryDao().getPendingSync();
            for (NotificationHistoryEntity notif : pendingNotifs) {
                String uid = (notif.userId != null && !"anonymous".equals(notif.userId)) ? notif.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", notif.id);
                map.put("userId", uid);
                map.put("placeId", notif.placeId != null ? notif.placeId : "");
                map.put("placeName", notif.placeName != null ? notif.placeName : "");
                map.put("notificationTime", notif.notificationTime);
                map.put("distanceKm", notif.distanceKm);
                map.put("latitude", notif.latitude);
                map.put("longitude", notif.longitude);
                map.put("tripId", notif.tripId != null ? notif.tripId : "");
                map.put("isOpened", notif.isOpened);
                map.put("isDismissed", notif.isDismissed);
                map.put("isVisited", notif.isVisited);
                map.put("isViewedInApp", notif.isViewedInApp);
                map.put("estimatedTimeMins", notif.estimatedTimeMins);
                map.put("lastUpdatedMs", notif.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("notifications").document(notif.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.notificationHistoryDao().updateSyncStatus(notif.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Notification History", e);
            hasError = true;
        }

        // 12. Sync Nearby Alerts
        try {
            List<NearbyAlertEntity> pendingAlerts = db.nearbyAlertDao().getPendingSync();
            for (NearbyAlertEntity alert : pendingAlerts) {
                String uid = (alert.userId != null && !"anonymous".equals(alert.userId)) ? alert.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("id", alert.id);
                map.put("userId", uid);
                map.put("placeId", alert.placeId != null ? alert.placeId : "");
                map.put("placeName", alert.placeName != null ? alert.placeName : "");
                map.put("category", alert.category != null ? alert.category : "");
                map.put("distanceKm", alert.distanceKm);
                map.put("estimatedTimeMins", alert.estimatedTimeMins);
                map.put("latitude", alert.latitude);
                map.put("longitude", alert.longitude);
                map.put("tripId", alert.tripId != null ? alert.tripId : "");
                map.put("detectedTimeMs", alert.detectedTimeMs);
                map.put("isActive", alert.isActive);
                map.put("lastUpdatedMs", alert.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("nearby_alerts").document(alert.id)
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.nearbyAlertDao().updateSyncStatus(alert.id, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Nearby Alerts", e);
            hasError = true;
        }

        // 13. Sync Tourist Alert Settings
        try {
            List<TouristAlertSettingsEntity> pendingSettings = db.touristAlertSettingsDao().getPendingSync();
            for (TouristAlertSettingsEntity s : pendingSettings) {
                String uid = (s.userId != null && !"anonymous".equals(s.userId)) ? s.userId : currentUid;
                if ("anonymous".equals(uid)) continue;

                Map<String, Object> map = new HashMap<>();
                map.put("userId", uid);
                map.put("isProximityAlertsEnabled", s.isProximityAlertsEnabled);
                map.put("onlyDuringActiveTrips", s.onlyDuringActiveTrips);
                map.put("radiusKm", s.radiusKm);
                map.put("soundEnabled", s.soundEnabled);
                map.put("vibrationEnabled", s.vibrationEnabled);
                map.put("silentMode", s.silentMode);
                map.put("favoriteCategoriesJson", s.favoriteCategoriesJson != null ? s.favoriteCategoriesJson : "[]");
                map.put("minDistanceMeters", s.minDistanceMeters);
                map.put("maxNotificationsPerTrip", s.maxNotificationsPerTrip);
                map.put("lastUpdatedMs", s.lastUpdatedMs);

                Task<Void> task = FirestoreManager.getInstance().getDb()
                        .collection("users").document(uid)
                        .collection("settings").document("alert_settings")
                        .set(map, com.google.firebase.firestore.SetOptions.merge());
                Tasks.await(task, 15, TimeUnit.SECONDS);
                db.touristAlertSettingsDao().updateSyncStatus(uid, SyncStatus.SYNCED);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error syncing Tourist Alert Settings", e);
            hasError = true;
        }

        if (hasError) {
            return Result.retry();
        }
        return Result.success();
    }
}
