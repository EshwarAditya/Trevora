package com.trevora.app.data.local;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import com.trevora.app.data.local.dao.EmergencyContactDao;
import com.trevora.app.data.local.dao.ExpenseDao;
import com.trevora.app.data.local.dao.FavoriteDao;
import com.trevora.app.data.local.dao.PackingDao;
import com.trevora.app.data.local.dao.RouteDao;
import com.trevora.app.data.local.dao.SosAlertDao;
import com.trevora.app.data.local.dao.TimelineDao;
import com.trevora.app.data.local.dao.TripDao;
import com.trevora.app.data.local.dao.UserDao;
import com.trevora.app.data.local.dao.VehicleDao;
import com.trevora.app.data.local.entity.EmergencyContactEntity;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.local.entity.FavoriteEntity;
import com.trevora.app.data.local.entity.PackingItemEntity;
import com.trevora.app.data.local.entity.RouteEntity;
import com.trevora.app.data.local.entity.SosAlertEntity;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.UserEntity;
import com.trevora.app.data.local.entity.VehicleEntity;

import com.trevora.app.data.local.dao.NotificationHistoryDao;
import com.trevora.app.data.local.dao.TouristAlertSettingsDao;
import com.trevora.app.data.local.dao.NearbyAlertDao;
import com.trevora.app.data.local.entity.NotificationHistoryEntity;
import com.trevora.app.data.local.entity.TouristAlertSettingsEntity;
import com.trevora.app.data.local.entity.NearbyAlertEntity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Main Room Database class for Trevora.
 * Provides DAOs for User, Trip, Route, Timeline, Expense, Packing, Vehicle, Favorite, SOS Alert, Emergency Contact, Notification History, Tourist Alert Settings, and Nearby Alert entities.
 */
// IMPORTANT: increment version whenever any entity in the entities list below changes fields, or the app will crash on launch for existing installs.
@Database(entities = {UserEntity.class, TripEntity.class, RouteEntity.class, TimelineEntity.class, ExpenseEntity.class, PackingItemEntity.class, VehicleEntity.class, FavoriteEntity.class, SosAlertEntity.class, EmergencyContactEntity.class, NotificationHistoryEntity.class, TouristAlertSettingsEntity.class, NearbyAlertEntity.class}, version = 17, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "trevora_database";
    private static volatile AppDatabase instance;

    private static final int NUMBER_OF_THREADS = 4;
    private static final ExecutorService databaseWriteExecutor =
            Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    public abstract UserDao userDao();
    public abstract TripDao tripDao();
    public abstract RouteDao routeDao();
    public abstract TimelineDao timelineDao();
    public abstract ExpenseDao expenseDao();
    public abstract PackingDao packingDao();
    public abstract VehicleDao vehicleDao();
    public abstract FavoriteDao favoriteDao();
    public abstract SosAlertDao sosAlertDao();
    public abstract EmergencyContactDao emergencyContactDao();
    public abstract NotificationHistoryDao notificationHistoryDao();
    public abstract TouristAlertSettingsDao touristAlertSettingsDao();
    public abstract NearbyAlertDao nearbyAlertDao();

    public static AppDatabase getInstance(final Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            DATABASE_NAME
                    )
                    .addMigrations(
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_1_2,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_2_3,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_3_4,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_4_5,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_5_6,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_6_7,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_7_8,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_8_9,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_9_10,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_10_11,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_11_12,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_12_13,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_13_14,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_14_15,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_15_16,
                            com.trevora.app.data.local.migration.NotificationDatabaseMigration.MIGRATION_16_17
                    )
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build();
                }
            }
        }
        return instance;
    }

    public static ExecutorService getDatabaseExecutor() {
        return databaseWriteExecutor;
    }
}
