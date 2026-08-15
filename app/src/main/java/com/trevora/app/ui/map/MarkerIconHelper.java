package com.trevora.app.ui.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.util.HashMap;
import java.util.Map;

/**
 * Factory and helper utility for creating redesigned OpenStreetMap vector markers.
 * Features 12 distinct Material Design 3 categories, soft drop shadows, rounded pinhead shape,
 * dark mode support, dynamic zoom level scaling, and selection animation support.
 */
public class MarkerIconHelper {

    public enum MarkerType {
        CURRENT_LOCATION,
        CURRENT_TRIP,
        TOURIST_PLACE,
        VISITED_TOURIST_PLACE,
        COMPLETED_TRIP,
        HOTEL,
        RESTAURANT,
        HOSPITAL,
        MEDICAL,
        FUEL,
        EV_CHARGER,
        FAVORITE,
        FAVORITE_TRIP,
        EMERGENCY,
        PARKING
    }

    private static final Map<String, Drawable> iconCache = new HashMap<>();

    public static Drawable getMarkerIcon(Context context, MarkerType type, boolean isDarkMode) {
        return getMarkerIcon(context, type, isDarkMode, 1.0f);
    }

    public static Drawable getMarkerIcon(Context context, MarkerType type, boolean isDarkMode, double zoomLevel) {
        float scaleFactor = calculateZoomScale(zoomLevel);
        return getMarkerIcon(context, type, isDarkMode, scaleFactor);
    }

    public static Drawable getMarkerIcon(Context context, MarkerType type, boolean isDarkMode, float scaleFactor) {
        if (context == null) return null;

        String cacheKey = type.name() + "_" + isDarkMode + "_" + String.format("%.1f", scaleFactor);
        if (iconCache.containsKey(cacheKey)) {
            return iconCache.get(cacheKey);
        }

        Bitmap bitmap = createCustomMarkerBitmap(type, isDarkMode, scaleFactor);
        Drawable drawable = new BitmapDrawable(context.getResources(), bitmap);
        iconCache.put(cacheKey, drawable);
        return drawable;
    }

    public static Drawable getMarkerIconForCategory(Context context, String category, boolean isDarkMode) {
        MarkerType type = parseCategoryToMarkerType(category);
        return getMarkerIcon(context, type, isDarkMode, 1.0f);
    }

    public static MarkerType parseCategoryToMarkerType(String category) {
        if (category == null) return MarkerType.TOURIST_PLACE;
        String catLower = category.toLowerCase();

        if (catLower.contains("sos") || catLower.contains("emergency") || catLower.contains("trauma")) {
            return MarkerType.EMERGENCY;
        } else if (catLower.contains("parking") || catLower.contains("garage")) {
            return MarkerType.PARKING;
        } else if (catLower.contains("completed") || catLower.contains("finish")) {
            return MarkerType.COMPLETED_TRIP;
        } else if (catLower.contains("fav") || catLower.contains("star")) {
            return MarkerType.FAVORITE;
        } else if (catLower.contains("user") || catLower.contains("location") || catLower.contains("current")) {
            return MarkerType.CURRENT_LOCATION;
        } else if (catLower.contains("hotel") || catLower.contains("lodging") || catLower.contains("stay")) {
            return MarkerType.HOTEL;
        } else if (catLower.contains("restaurant") || catLower.contains("food") || catLower.contains("dining") || catLower.contains("cafe")) {
            return MarkerType.RESTAURANT;
        } else if (catLower.contains("hospital") || catLower.contains("clinic")) {
            return MarkerType.HOSPITAL;
        } else if (catLower.contains("pharmacy") || catLower.contains("medical") || catLower.contains("chemist")) {
            return MarkerType.MEDICAL;
        } else if (catLower.contains("fuel") || catLower.contains("petrol") || catLower.contains("gas")) {
            return MarkerType.FUEL;
        } else if (catLower.contains("ev") || catLower.contains("charge")) {
            return MarkerType.EV_CHARGER;
        }

        return MarkerType.TOURIST_PLACE;
    }

    public static float calculateZoomScale(double zoomLevel) {
        if (zoomLevel <= 0) return 1.0f;
        if (zoomLevel < 11) return 0.75f;
        if (zoomLevel < 14) return 0.90f;
        if (zoomLevel < 16.5) return 1.00f;
        return 1.15f;
    }

    private static Bitmap createCustomMarkerBitmap(MarkerType type, boolean isDarkMode, float scaleFactor) {
        int baseWidth = 96;
        int baseHeight = 112;

        int width = Math.max(48, Math.round(baseWidth * scaleFactor));
        int height = Math.max(56, Math.round(baseHeight * scaleFactor));

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float cx = width / 2f;
        float radius = (width / 2.6f);
        float cy = radius + (4f * scaleFactor);

        // 1. Soft Shadow Paint
        Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(Color.parseColor("#40000000"));
        shadowPaint.setStyle(Paint.Style.FILL);

        // 2. Outer Border / Dark Mode Luminous Stroke Paint
        Paint outerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        outerRingPaint.setColor(isDarkMode ? getNeonStrokeColorForType(type) : Color.WHITE);
        outerRingPaint.setStyle(Paint.Style.FILL);

        // 3. Primary Color Fill Paint
        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(getPrimaryColorForType(type));
        fillPaint.setStyle(Paint.Style.FILL);

        // 4. Centered Symbol Paint
        Paint symbolPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        symbolPaint.setColor(Color.WHITE);
        symbolPaint.setTextSize(34f * scaleFactor);
        symbolPaint.setTextAlign(Paint.Align.CENTER);

        // Draw Soft Drop Shadow at base
        canvas.drawCircle(cx, height - (12f * scaleFactor), 14f * scaleFactor, shadowPaint);

        // Draw Teardrop Pin Shape (Outer Ring)
        Path pinPath = new Path();
        pinPath.addCircle(cx, cy, radius, Path.Direction.CW);
        pinPath.moveTo(cx - radius + (8f * scaleFactor), cy + (18f * scaleFactor));
        pinPath.lineTo(cx, height - (14f * scaleFactor));
        pinPath.lineTo(cx + radius - (8f * scaleFactor), cy + (18f * scaleFactor));
        pinPath.close();

        canvas.drawPath(pinPath, outerRingPaint);

        // Draw Inner Inset Pin
        Path innerPath = new Path();
        float innerRadius = radius - (4f * scaleFactor);
        innerPath.addCircle(cx, cy, innerRadius, Path.Direction.CW);
        innerPath.moveTo(cx - innerRadius + (6f * scaleFactor), cy + (14f * scaleFactor));
        innerPath.lineTo(cx, height - (20f * scaleFactor));
        innerPath.lineTo(cx + innerRadius - (6f * scaleFactor), cy + (14f * scaleFactor));
        innerPath.close();

        canvas.drawPath(innerPath, fillPaint);

        // Draw Symbol Centered
        String symbol = getSymbolForType(type);
        Rect textBounds = new Rect();
        symbolPaint.getTextBounds(symbol, 0, symbol.length(), textBounds);
        float yPos = cy + (textBounds.height() / 2f) - (2f * scaleFactor);

        canvas.drawText(symbol, cx, yPos, symbolPaint);

        return bitmap;
    }

    private static int getPrimaryColorForType(MarkerType type) {
        switch (type) {
            case CURRENT_LOCATION:
            case CURRENT_TRIP:
                return Color.parseColor("#4F46E5"); // Pulse Indigo
            case TOURIST_PLACE:
            case VISITED_TOURIST_PLACE:
                return Color.parseColor("#7C3AED"); // Vibrant Purple
            case COMPLETED_TRIP:
                return Color.parseColor("#475569"); // Slate Violet
            case HOTEL:
                return Color.parseColor("#2563EB"); // Royal Blue
            case RESTAURANT:
                return Color.parseColor("#EA580C"); // Deep Orange
            case HOSPITAL:
                return Color.parseColor("#DC2626"); // Emergency Red
            case MEDICAL:
                return Color.parseColor("#059669"); // Emerald Green
            case FUEL:
                return Color.parseColor("#D97706"); // Amber Gold
            case EV_CHARGER:
                return Color.parseColor("#0284C7"); // Electric Cyan
            case FAVORITE:
            case FAVORITE_TRIP:
                return Color.parseColor("#EAB308"); // Golden Yellow
            case EMERGENCY:
                return Color.parseColor("#B91C1C"); // SOS Crimson
            case PARKING:
                return Color.parseColor("#1E293B"); // Navy Slate
            default:
                return Color.parseColor("#7C3AED");
        }
    }

    private static int getNeonStrokeColorForType(MarkerType type) {
        switch (type) {
            case CURRENT_LOCATION:
            case CURRENT_TRIP:
                return Color.parseColor("#818CF8");
            case TOURIST_PLACE:
            case VISITED_TOURIST_PLACE:
                return Color.parseColor("#C084FC");
            case COMPLETED_TRIP:
                return Color.parseColor("#94A3B8");
            case HOTEL:
                return Color.parseColor("#60A5FA");
            case RESTAURANT:
                return Color.parseColor("#FB923C");
            case HOSPITAL:
                return Color.parseColor("#F87171");
            case MEDICAL:
                return Color.parseColor("#34D399");
            case FUEL:
                return Color.parseColor("#FBBF24");
            case EV_CHARGER:
                return Color.parseColor("#38BDF8");
            case FAVORITE:
            case FAVORITE_TRIP:
                return Color.parseColor("#FACC15");
            case EMERGENCY:
                return Color.parseColor("#EF4444");
            case PARKING:
                return Color.parseColor("#64748B");
            default:
                return Color.parseColor("#38BDF8");
        }
    }

    private static String getSymbolForType(MarkerType type) {
        switch (type) {
            case CURRENT_LOCATION:
            case CURRENT_TRIP:
                return "🎯";
            case TOURIST_PLACE:
            case VISITED_TOURIST_PLACE:
                return "🏛️";
            case COMPLETED_TRIP:
                return "🏁";
            case HOTEL:
                return "🏨";
            case RESTAURANT:
                return "🍽️";
            case HOSPITAL:
                return "🏥";
            case MEDICAL:
                return "💊";
            case FUEL:
                return "⛽";
            case EV_CHARGER:
                return "⚡";
            case FAVORITE:
            case FAVORITE_TRIP:
                return "⭐";
            case EMERGENCY:
                return "🚨";
            case PARKING:
                return "🅿️";
            default:
                return "📍";
        }
    }
}
