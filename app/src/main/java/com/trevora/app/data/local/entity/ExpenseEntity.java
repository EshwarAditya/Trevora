package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

import androidx.room.Index;

/**
 * Room Entity representing a single expense item associated with a trip.
 * Supports categories: Fuel, EV Charging, Food, Hotel, Parking, Tickets, Shopping, Miscellaneous.
 */
@Entity(tableName = "trip_expenses", indices = {
        @Index("tripId"),
        @Index("userId"),
        @Index("syncStatus")
})
public class ExpenseEntity {

    // Category Constants
    public static final String CAT_FUEL          = "Fuel";
    public static final String CAT_EV_CHARGING   = "EV Charging";
    public static final String CAT_FOOD          = "Food";
    public static final String CAT_HOTEL         = "Hotel";
    public static final String CAT_PARKING       = "Parking";
    public static final String CAT_TICKETS       = "Tickets";
    public static final String CAT_SHOPPING      = "Shopping";
    public static final String CAT_MISC          = "Miscellaneous";

    // Payment Method Constants
    public static final String METHOD_CASH        = "Cash";
    public static final String METHOD_UPI         = "UPI";
    public static final String METHOD_CREDIT_CARD = "Credit Card";
    public static final String METHOD_DEBIT_CARD  = "Debit Card";
    public static final String METHOD_NET_BANKING = "Net Banking";
    public static final String METHOD_DIGITAL     = "Digital Payment";

    @PrimaryKey
    @NonNull
    public String id;

    public String tripId;               // Associated trip ID
    public String userId;               // Firebase UID of owner
    public double amount;               // Expense amount
    public String currency;             // Currency, e.g. "INR" / "₹"
    public String category;             // Expense category
    public String description;          // Details or item name
    public String paymentMethod;       // Payment method (Cash, UPI, Credit Card, etc.)
    public long timestampMs;            // Epoch timestamp in ms
    public String timeString;           // Formatted time, e.g. "10:30 AM"
    public double latitude;             // GPS Latitude
    public double longitude;            // GPS Longitude
    public String address;              // Geocoded location address
    public String receiptPhotoUrl;      // Optional receipt image URL / local URI
    public boolean isAutoImported;      // True if imported digitally
    public String rawTransactionData;  // Parsed digital transaction payload

    public long createdAtMs;
    public String syncStatus;           // SyncStatus constant

    public ExpenseEntity() {
        this.id = UUID.randomUUID().toString();
        this.currency = "INR";
        this.timestampMs = System.currentTimeMillis();
        this.timeString = formatTimeString(this.timestampMs);
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    @Ignore
    public ExpenseEntity(String tripId, String userId, double amount, String category,
                         String description, String paymentMethod, double latitude,
                         double longitude, String address) {
        this.id = UUID.randomUUID().toString();
        this.tripId = tripId;
        this.userId = userId;
        this.amount = amount;
        this.currency = "INR";
        this.category = category != null ? category : CAT_MISC;
        this.description = description != null ? description : "";
        this.paymentMethod = paymentMethod != null ? paymentMethod : METHOD_CASH;
        this.timestampMs = System.currentTimeMillis();
        this.timeString = formatTimeString(this.timestampMs);
        this.latitude = latitude;
        this.longitude = longitude;
        this.address = address != null ? address : String.format(Locale.US, "%.4f, %.4f", latitude, longitude);
        this.receiptPhotoUrl = "";
        this.isAutoImported = false;
        this.rawTransactionData = "{}";
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public static String formatTimeString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);
        return sdf.format(new Date(epochMs));
    }

    public static String formatDateString(long epochMs) {
        if (epochMs <= 0) epochMs = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.US);
        return sdf.format(new Date(epochMs));
    }
}
