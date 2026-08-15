package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.trevora.app.data.local.AppDatabase;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.TripEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository calculating and synchronizing live Travel Statistics with Room DB & Firebase Firestore.
 * Automatically computes:
 * - Total Trips, Completed Trips, Cancelled Trips
 * - Total Distance, Average Distance, Longest Trip
 * - Average Speed, Maximum Speed
 * - Travel Days
 * - Favorite District, Favorite Tourist Place
 * - Total Photos, Total Notes, Expenses
 */
public class AnalyticsRepository {

    private static volatile AnalyticsRepository instance;

    private final Context context;
    private final ExecutorService executor;
    private final Handler mainHandler;
    private final List<AnalyticsChangeListener> listeners = new ArrayList<>();

    public interface AnalyticsChangeListener {
        void onAnalyticsUpdated(TravelStats stats);
    }

    public static class TravelStats {
        public int totalTrips = 0;
        public int completedTrips = 0;
        public int cancelledTrips = 0;

        public double monthlyDistanceKm = 0.0;
        public int monthlyTrips = 0;

        public double totalDistanceKm = 0.0;
        public double avgDistanceKm = 0.0;
        public double longestTripKm = 0.0;

        public double avgSpeedKmH = 0.0;
        public double maxSpeedKmH = 0.0;

        public int travelDays = 0;
        public String favoriteDistrict = "None";
        public String favoritePlace = "None";

        public int totalPhotos = 0;
        public int totalNotes = 0;
        public double totalExpensesInr = 0.0;

        // Tourist Notification Analytics
        public int totalNotifications = 0;
        public int openedNotifications = 0;
        public int dismissedNotifications = 0;
        public int visitedPlaces = 0;
        public int ignoredNotifications = 0;
        public String mostSuggestedPlace = "None";
        public String mostVisitedCategory = "None";
        public double avgDistanceBeforeVisit = 0.0;
    }

    public interface Callback<T> {
        void onSuccess(T data);
        void onError(Exception e);
    }

    private AnalyticsRepository(Context context) {
        this.context = context.getApplicationContext();
        this.executor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public static AnalyticsRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (AnalyticsRepository.class) {
                if (instance == null) {
                    instance = new AnalyticsRepository(context);
                }
            }
        }
        return instance;
    }

    public void addListener(AnalyticsChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(AnalyticsChangeListener listener) {
        listeners.remove(listener);
    }

    public void calculateAndSyncAnalytics() {
        calculateAndSyncAnalytics(null);
    }

    public void calculateAndSyncAnalytics(Callback<TravelStats> callback) {
        executor.execute(() -> {
            try {
                FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                String userId = user != null ? user.getUid() : "anonymous";

                TravelStats stats = new TravelStats();
                if ("anonymous".equals(userId) || com.trevora.app.auth.GuestSessionManager.isGuestMode(context)) {
                    mainHandler.post(() -> {
                        notifyListeners(stats);
                        if (callback != null) callback.onSuccess(stats);
                    });
                    return;
                }

                AppDatabase db = AppDatabase.getInstance(context);
                List<TripEntity> trips = db.tripDao().getAllByUser(userId);
                if (trips == null) {
                    trips = new ArrayList<>();
                }

                Double totalExpenses = db.expenseDao().getTotalExpenseAmountForUser(userId);
                List<FavoriteEntity> favorites = db.favoriteDao().getAllByUser(userId);
                if (favorites == null) {
                    favorites = new ArrayList<>();
                }

                if (trips != null && !trips.isEmpty()) {
                    stats.totalTrips = trips.size();
                    Set<String> uniqueDays = new HashSet<>();
                    Map<String, Integer> districtCounts = new HashMap<>();

                    double speedSum = 0.0;
                    long now = System.currentTimeMillis();
                    long thirtyDaysAgo = now - (30L * 24 * 60 * 60 * 1000);

                    for (TripEntity t : trips) {
                        if (t.distanceKm > 0.5 || t.durationMs > 60000) {
                            stats.completedTrips++;
                        } else {
                            stats.cancelledTrips++;
                        }

                        stats.totalDistanceKm += t.distanceKm;

                        if (t.startDateMs >= thirtyDaysAgo) {
                            stats.monthlyDistanceKm += t.distanceKm;
                            stats.monthlyTrips++;
                        }

                        if (t.distanceKm > stats.longestTripKm) {
                            stats.longestTripKm = t.distanceKm;
                        }

                        if (t.maxSpeed > stats.maxSpeedKmH) {
                            stats.maxSpeedKmH = t.maxSpeed;
                        }

                        speedSum += t.avgSpeed;

                        if (t.dateString != null && !t.dateString.isEmpty()) {
                            uniqueDays.add(t.dateString);
                        }

                        if (t.destination != null && !t.destination.trim().isEmpty() && !"Not recorded".equalsIgnoreCase(t.destination.trim())) {
                            String dest = t.destination.trim();
                            districtCounts.put(dest, districtCounts.getOrDefault(dest, 0) + 1);
                        }

                        // Parse Photos Count
                        if (t.photosJson != null && t.photosJson.startsWith("[")) {
                            int count = countMatches(t.photosJson, "http") + countMatches(t.photosJson, "file");
                            stats.totalPhotos += Math.max(0, count);
                        }

                        // Parse Notes Count
                        if (t.notes != null && !t.notes.trim().isEmpty()) {
                            stats.totalNotes++;
                        }
                    }

                    stats.travelDays = uniqueDays.size();
                    stats.avgDistanceKm = stats.totalTrips > 0 ? (stats.totalDistanceKm / stats.totalTrips) : 0.0;
                    stats.avgSpeedKmH = stats.totalTrips > 0 ? (speedSum / stats.totalTrips) : 0.0;

                    // Compute Most Visited District
                    String topDistrict = "None";
                    int maxCount = 0;
                    for (Map.Entry<String, Integer> entry : districtCounts.entrySet()) {
                        if (entry.getValue() > maxCount) {
                            maxCount = entry.getValue();
                            topDistrict = entry.getKey();
                        }
                    }
                    stats.favoriteDistrict = topDistrict;
                }

                // Compute Expenses Total
                if (totalExpenses != null) {
                    stats.totalExpensesInr = totalExpenses;
                }

                // Compute Favorite Tourist Place
                if (favorites != null && !favorites.isEmpty()) {
                    stats.favoritePlace = favorites.get(0).name;
                } else {
                    stats.favoritePlace = "None";
                }

                // Calculate Tourist Notification Analytics
                com.trevora.app.data.local.dao.NotificationHistoryDao notifDao = db.notificationHistoryDao();
                stats.totalNotifications = notifDao.getTotalNotificationsCount(userId);
                stats.openedNotifications = notifDao.getOpenedNotificationsCount(userId);
                stats.dismissedNotifications = notifDao.getDismissedNotificationsCount(userId);
                stats.visitedPlaces = notifDao.getVisitedPlacesCount(userId);
                stats.ignoredNotifications = notifDao.getIgnoredNotificationsCount(userId);

                String topSuggested = notifDao.getMostSuggestedPlace(userId);
                stats.mostSuggestedPlace = (topSuggested != null && !topSuggested.isEmpty()) ? topSuggested : "None";

                Double avgDist = notifDao.getAverageDistanceBeforeVisit(userId);
                stats.avgDistanceBeforeVisit = (avgDist != null) ? avgDist : 0.0;

                // Sync with Firestore
                syncWithFirestore(stats);

                mainHandler.post(() -> {
                    notifyListeners(stats);
                    if (callback != null) callback.onSuccess(stats);
                });

            } catch (Exception e) {
                mainHandler.post(() -> {
                    if (callback != null) callback.onError(e);
                });
            }
        });
    }

    private void syncWithFirestore(TravelStats stats) {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        Map<String, Object> data = new HashMap<>();
        data.put("totalTrips", stats.totalTrips);
        data.put("completedTrips", stats.completedTrips);
        data.put("cancelledTrips", stats.cancelledTrips);
        data.put("totalDistanceKm", stats.totalDistanceKm);
        data.put("avgDistanceKm", stats.avgDistanceKm);
        data.put("longestTripKm", stats.longestTripKm);
        data.put("avgSpeedKmH", stats.avgSpeedKmH);
        data.put("maxSpeedKmH", stats.maxSpeedKmH);
        data.put("travelDays", stats.travelDays);
        data.put("favoriteDistrict", stats.favoriteDistrict);
        data.put("favoritePlace", stats.favoritePlace);
        data.put("totalPhotos", stats.totalPhotos);
        data.put("totalNotes", stats.totalNotes);
        data.put("totalExpensesInr", stats.totalExpensesInr);

        // Tourist Notification Analytics Sync
        data.put("totalNotifications", stats.totalNotifications);
        data.put("openedNotifications", stats.openedNotifications);
        data.put("dismissedNotifications", stats.dismissedNotifications);
        data.put("visitedPlaces", stats.visitedPlaces);
        data.put("ignoredNotifications", stats.ignoredNotifications);
        data.put("mostSuggestedPlace", stats.mostSuggestedPlace);
        data.put("mostVisitedCategory", stats.mostVisitedCategory);
        data.put("avgDistanceBeforeVisit", stats.avgDistanceBeforeVisit);

        data.put("lastSyncedMs", System.currentTimeMillis());

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(currentUser.getUid())
                .collection("analytics")
                .document("travel_summary")
                .set(data, SetOptions.merge());
    }

    private void notifyListeners(TravelStats stats) {
        for (AnalyticsChangeListener listener : new ArrayList<>(listeners)) {
            listener.onAnalyticsUpdated(stats);
        }
    }

    private int countMatches(String text, String target) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(target, idx)) != -1) {
            count++;
            idx += target.length();
        }
        return count;
    }
}
