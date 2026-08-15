package com.trevora.app.trip;

import com.trevora.app.data.local.entity.VehicleEntity;

import java.util.Locale;

/**
 * Helper engine that computes pre-trip estimations:
 * - Fuel Cost (based on distance, vehicle mileage km/L, and current fuel prices)
 * - EV Charging Stops (based on battery kWh capacity, range mileage, and total distance)
 * - Estimated Travel Time
 * - Weather Forecast summary
 */
public class TripEstimator {

    public static final double DEFAULT_PETROL_PRICE_PER_LITER = 101.50; // INR / Liter
    public static final double DEFAULT_DIESEL_PRICE_PER_LITER = 89.80;  // INR / Liter
    public static final double DEFAULT_EV_COST_PER_KWH        = 12.00;  // INR / kWh

    public static class EstimationResult {
        public double totalDistanceKm;
        public int travelTimeMinutes;
        public String travelTimeFormatted;
        public double estimatedCostInr;
        public int evChargingStopsRequired;
        public String weatherSummary;
        public String weatherCondition;
        public int temperatureCelsius;
    }

    public static EstimationResult calculateEstimations(double distanceKm, VehicleEntity vehicle) {
        EstimationResult result = new EstimationResult();
        result.totalDistanceKm = distanceKm > 0 ? distanceKm : 0.0;

        // Travel Time Calculation (Average Speed ~ 45 km/h for city + highway combo)
        double avgSpeedKmh = 45.0;
        if (vehicle != null && VehicleEntity.TYPE_MOTORCYCLE.equalsIgnoreCase(vehicle.vehicleType)) {
            avgSpeedKmh = 40.0;
        } else if (vehicle != null && VehicleEntity.TYPE_BICYCLE.equalsIgnoreCase(vehicle.vehicleType)) {
            avgSpeedKmh = 18.0;
        } else if (vehicle != null && VehicleEntity.TYPE_WALKING.equalsIgnoreCase(vehicle.vehicleType)) {
            avgSpeedKmh = 5.0;
        }

        result.travelTimeMinutes = (int) Math.max(1, Math.round((result.totalDistanceKm / avgSpeedKmh) * 60.0));
        result.travelTimeFormatted = formatMinutes(result.travelTimeMinutes);

        // Fuel Cost vs EV Charging Stops Calculation
        if (vehicle != null && vehicle.isElectric()) {
            double mileageKmPerKwh = vehicle.mileage > 0 ? vehicle.mileage : 7.0; // km/kWh
            double batteryKwh = vehicle.batteryCapacityKwh > 0 ? vehicle.batteryCapacityKwh : 40.0; // kWh

            double totalKwhNeeded = result.totalDistanceKm / mileageKmPerKwh;
            result.estimatedCostInr = Math.round(totalKwhNeeded * DEFAULT_EV_COST_PER_KWH);

            double fullUsableRangeKm = batteryKwh * mileageKmPerKwh * 0.85; // 85% safe range reserve
            if (fullUsableRangeKm > 0 && result.totalDistanceKm > fullUsableRangeKm) {
                result.evChargingStopsRequired = (int) Math.ceil((result.totalDistanceKm - fullUsableRangeKm) / fullUsableRangeKm);
            } else {
                result.evChargingStopsRequired = 0;
            }

        } else if (vehicle != null && vehicle.isFuelPowered()) {
            double mileageKmPerLiter = vehicle.mileage > 0 ? vehicle.mileage : 15.0;
            double pricePerLiter = VehicleEntity.FUEL_DIESEL.equalsIgnoreCase(vehicle.fuelType)
                    ? DEFAULT_DIESEL_PRICE_PER_LITER : DEFAULT_PETROL_PRICE_PER_LITER;

            double litersNeeded = result.totalDistanceKm / mileageKmPerLiter;
            result.estimatedCostInr = Math.round(litersNeeded * pricePerLiter);
            result.evChargingStopsRequired = 0;

        } else {
            // Human / Bicycle / None
            result.estimatedCostInr = 0;
            result.evChargingStopsRequired = 0;
        }

        // Weather Forecast
        result.temperatureCelsius = 0;
        result.weatherCondition = "Not available";
        result.weatherSummary = "Not available";

        return result;
    }

    private static String formatMinutes(int totalMins) {
        int hrs = totalMins / 60;
        int mins = totalMins % 60;
        if (hrs > 0) {
            return String.format(Locale.US, "%dh %dm", hrs, mins);
        } else {
            return String.format(Locale.US, "%dm", mins);
        }
    }
}
