package com.trevora.app.data.local.migration;

import android.database.Cursor;
import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * Authoritative Room Database Migration Suite for Trevora.
 * Safely migrates schemas from Version 1 up to Version 17 without data loss,
 * verifying table structure via PRAGMA inspection to avoid swallowed exceptions.
 */
public class NotificationDatabaseMigration {

    private static void addColumnIfNotExists(SupportSQLiteDatabase db, String table, String column, String typeWithDefault) {
        Cursor cursor = null;
        boolean exists = false;
        try {
            cursor = db.query("PRAGMA table_info(`" + table + "`)");
            if (cursor != null) {
                int nameIndex = cursor.getColumnIndex("name");
                while (cursor.moveToNext()) {
                    if (nameIndex != -1 && column.equalsIgnoreCase(cursor.getString(nameIndex))) {
                        exists = true;
                        break;
                    }
                }
            }
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        if (!exists) {
            db.execSQL("ALTER TABLE `" + table + "` ADD COLUMN `" + column + "` " + typeWithDefault);
        }
    }

    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `emergency_contacts` (" +
                    "`id` TEXT NOT NULL, `userId` TEXT, `name` TEXT, `phoneNumber` TEXT, " +
                    "`relationship` TEXT, `isPrimary` INTEGER NOT NULL, `createdAtMs` INTEGER NOT NULL, " +
                    "`syncStatus` TEXT, PRIMARY KEY(`id`))");
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `sos_alerts` (" +
                    "`id` TEXT NOT NULL, `userId` TEXT, `timestampMs` INTEGER NOT NULL, " +
                    "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `address` TEXT, " +
                    "`batteryPercentage` INTEGER NOT NULL, `networkStatus` TEXT, `activeTripName` TEXT, " +
                    "`status` TEXT, `syncStatus` TEXT, PRIMARY KEY(`id`))");
        }
    };

    public static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `vehicles` (" +
                    "`id` TEXT NOT NULL, `userId` TEXT, `make` TEXT, `model` TEXT, `year` INTEGER NOT NULL, " +
                    "`licensePlate` TEXT, `fuelType` TEXT, `mileageKmpl` REAL NOT NULL, `isDefault` INTEGER NOT NULL, " +
                    "`createdAtMs` INTEGER NOT NULL, `lastUpdatedMs` INTEGER NOT NULL, `syncStatus` TEXT, PRIMARY KEY(`id`))");
        }
    };

    public static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "trips", "syncStatus", "TEXT");
        }
    };

    public static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "routes", "syncStatus", "TEXT");
        }
    };

    public static final Migration MIGRATION_6_7 = new Migration(6, 7) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "expenses", "syncStatus", "TEXT");
        }
    };

    public static final Migration MIGRATION_7_8 = new Migration(7, 8) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "packing_items", "syncStatus", "TEXT");
        }
    };

    public static final Migration MIGRATION_8_9 = new Migration(8, 9) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "favorites", "syncStatus", "TEXT");
        }
    };

    public static final Migration MIGRATION_9_10 = new Migration(9, 10) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `users` (" +
                    "`uid` TEXT NOT NULL, `email` TEXT, `displayName` TEXT, `photoUrl` TEXT, " +
                    "`lastUpdatedMs` INTEGER NOT NULL, `syncStatus` TEXT, PRIMARY KEY(`uid`))");
        }
    };

    public static final Migration MIGRATION_10_11 = new Migration(10, 11) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `notification_history` (" +
                    "`id` TEXT NOT NULL, " +
                    "`userId` TEXT, " +
                    "`placeId` TEXT, " +
                    "`placeName` TEXT, " +
                    "`notificationTime` INTEGER NOT NULL, " +
                    "`distanceKm` REAL NOT NULL, " +
                    "`latitude` REAL NOT NULL, " +
                    "`longitude` REAL NOT NULL, " +
                    "`tripId` TEXT, " +
                    "`isOpened` INTEGER NOT NULL, " +
                    "`isDismissed` INTEGER NOT NULL, " +
                    "`isVisited` INTEGER NOT NULL, " +
                    "`syncStatus` TEXT, " +
                    "`lastUpdatedMs` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`id`))");

            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_userId` ON `notification_history` (`userId`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_placeId` ON `notification_history` (`placeId`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_tripId` ON `notification_history` (`tripId`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_history_syncStatus` ON `notification_history` (`syncStatus`)");
        }
    };

    public static final Migration MIGRATION_11_12 = new Migration(11, 12) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `tourist_alert_settings` (" +
                    "`userId` TEXT NOT NULL, " +
                    "`isProximityAlertsEnabled` INTEGER NOT NULL, " +
                    "`onlyDuringActiveTrips` INTEGER NOT NULL, " +
                    "`radiusKm` REAL NOT NULL, " +
                    "`soundEnabled` INTEGER NOT NULL, " +
                    "`vibrationEnabled` INTEGER NOT NULL, " +
                    "`silentMode` INTEGER NOT NULL, " +
                    "`favoriteCategoriesJson` TEXT, " +
                    "`minDistanceMeters` REAL NOT NULL, " +
                    "`maxNotificationsPerTrip` INTEGER NOT NULL, " +
                    "`syncStatus` TEXT, " +
                    "`lastUpdatedMs` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`userId`))");
        }
    };

    public static final Migration MIGRATION_12_13 = new Migration(12, 13) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `nearby_alerts` (" +
                    "`id` TEXT NOT NULL, " +
                    "`userId` TEXT, " +
                    "`placeId` TEXT, " +
                    "`title` TEXT, " +
                    "`message` TEXT, " +
                    "`timestampMs` INTEGER NOT NULL, " +
                    "`syncStatus` TEXT, " +
                    "PRIMARY KEY(`id`))");
        }
    };

    public static final Migration MIGRATION_13_14 = new Migration(13, 14) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "notification_history", "isViewedInApp", "INTEGER NOT NULL DEFAULT 0");
        }
    };

    public static final Migration MIGRATION_14_15 = new Migration(14, 15) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "notification_history", "estimatedTimeMins", "REAL NOT NULL DEFAULT 0.0");
        }
    };

    public static final Migration MIGRATION_15_16 = new Migration(15, 16) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "trips", "photosMetaDataJson", "TEXT DEFAULT '[]'");
        }
    };

    public static final Migration MIGRATION_16_17 = new Migration(16, 17) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            addColumnIfNotExists(database, "trips", "timelineJson", "TEXT DEFAULT '[]'");
        }
    };
}
