package com.trevora.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

import java.util.UUID;

/**
 * Room Entity representing a travel vehicle (Car, Motorcycle, EV Car, EV Bike, Bus, Train, Bicycle, Walking, Custom).
 */
@Entity(tableName = "user_vehicles")
public class VehicleEntity {

    // Vehicle Category Constants
    public static final String TYPE_CAR           = "Car";
    public static final String TYPE_MOTORCYCLE    = "Motorcycle";
    public static final String TYPE_EV_CAR        = "Electric Car";
    public static final String TYPE_EV_BIKE       = "Electric Bike";
    public static final String TYPE_BUS           = "Bus";
    public static final String TYPE_TRAIN         = "Train";
    public static final String TYPE_BICYCLE       = "Bicycle";
    public static final String TYPE_WALKING       = "Walking";
    public static final String TYPE_CUSTOM        = "Custom Vehicle";

    // Fuel Type Constants
    public static final String FUEL_PETROL        = "Petrol";
    public static final String FUEL_DIESEL        = "Diesel";
    public static final String FUEL_ELECTRIC      = "Electric";
    public static final String FUEL_HYBRID        = "Hybrid";
    public static final String FUEL_NONE          = "Human / None";

    // Charging Connector Constants
    public static final String CONNECTOR_CCS2     = "CCS2 (Fast DC)";
    public static final String CONNECTOR_TYPE2    = "Type 2 (AC)";
    public static final String CONNECTOR_CHAdeMO  = "CHAdeMO";
    public static final String CONNECTOR_LEV      = "LEV / 15A Plug";
    public static final String CONNECTOR_STANDARD = "Standard Wall Outlet";

    @PrimaryKey
    @NonNull
    public String id;

    public String userId;                 // Firebase UID of owner
    public String name;                   // Vehicle nickname e.g. "Tata Nexon EV", "Royal Enfield"
    public String vehicleType;           // Vehicle Category
    public String fuelType;              // Petrol, Diesel, Electric, Hybrid, None
    public double mileage;                // km/l or km/kWh
    public double batteryCapacityKwh;    // Battery size in kWh for EV
    public double fuelTankCapacityLiters;// Tank capacity in Liters for Fuel
    public String chargingConnector;     // Charging plug type for EV
    public boolean isPreferred;           // Preferred vehicle for future trips

    public long createdAtMs;
    public String syncStatus;             // SyncStatus constant

    public VehicleEntity() {
        this.id = UUID.randomUUID().toString();
        this.vehicleType = TYPE_CAR;
        this.fuelType = FUEL_PETROL;
        this.mileage = 15.0;
        this.batteryCapacityKwh = 0.0;
        this.fuelTankCapacityLiters = 45.0;
        this.chargingConnector = CONNECTOR_CCS2;
        this.isPreferred = false;
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    @Ignore
    public VehicleEntity(String userId, String name, String vehicleType, String fuelType,
                         double mileage, double batteryCapacityKwh, double fuelTankCapacityLiters,
                         String chargingConnector, boolean isPreferred) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.name = name;
        this.vehicleType = vehicleType != null ? vehicleType : TYPE_CAR;
        this.fuelType = fuelType != null ? fuelType : FUEL_PETROL;
        this.mileage = mileage > 0 ? mileage : 15.0;
        this.batteryCapacityKwh = batteryCapacityKwh;
        this.fuelTankCapacityLiters = fuelTankCapacityLiters;
        this.chargingConnector = chargingConnector != null ? chargingConnector : CONNECTOR_CCS2;
        this.isPreferred = isPreferred;
        this.createdAtMs = System.currentTimeMillis();
        this.syncStatus = SyncStatus.PENDING_UPDATE;
    }

    public boolean isElectric() {
        return FUEL_ELECTRIC.equalsIgnoreCase(fuelType)
                || TYPE_EV_CAR.equalsIgnoreCase(vehicleType)
                || TYPE_EV_BIKE.equalsIgnoreCase(vehicleType);
    }

    public boolean isFuelPowered() {
        return FUEL_PETROL.equalsIgnoreCase(fuelType)
                || FUEL_DIESEL.equalsIgnoreCase(fuelType)
                || FUEL_HYBRID.equalsIgnoreCase(fuelType)
                || TYPE_CAR.equalsIgnoreCase(vehicleType)
                || TYPE_MOTORCYCLE.equalsIgnoreCase(vehicleType)
                || TYPE_BUS.equalsIgnoreCase(vehicleType);
    }
}
