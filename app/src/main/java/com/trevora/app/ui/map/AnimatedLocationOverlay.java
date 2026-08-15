package com.trevora.app.ui.map;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;

import android.location.Location;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

/**
 * Custom OpenStreetMap location overlay rendering a modern blue location dot,
 * soft outer glow aura, animated pulse ring, heading cone, accuracy radius circle,
 * and smooth coordinate/bearing interpolation.
 */
public class AnimatedLocationOverlay extends Overlay {

    private final MapView mapView;
    private final Paint accuracyPaint;
    private final Paint pulsePaint;
    private final Paint innerDotPaint;
    private final Paint outerBorderPaint;
    private final Paint headingConePaint;

    private GeoPoint currentGeoPoint;
    private GeoPoint targetGeoPoint;

    private float currentBearing = 0f;
    private float targetBearing = 0f;

    private float accuracyRadiusMeters = 0f;
    private float pulseProgress = 0f; // 0.0 to 1.0

    private ValueAnimator pulseAnimator;
    private ValueAnimator locationAnimator;
    private ValueAnimator bearingAnimator;

    private boolean isNightMode = false;

    public AnimatedLocationOverlay(Context context, MapView mapView) {
        super();
        this.mapView = mapView;

        int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        isNightMode = (uiMode == Configuration.UI_MODE_NIGHT_YES);

        // Accuracy Circle Paint
        accuracyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        accuracyPaint.setColor(Color.parseColor(isNightMode ? "#306366F1" : "#204F46E5"));
        accuracyPaint.setStyle(Paint.Style.FILL);

        // Pulse Ring Paint
        pulsePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pulsePaint.setColor(Color.parseColor("#404F46E5"));
        pulsePaint.setStyle(Paint.Style.FILL);

        // Inner Core Dot Paint
        innerDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        innerDotPaint.setColor(Color.parseColor("#4F46E5"));
        innerDotPaint.setStyle(Paint.Style.FILL);

        // Outer White Border Paint
        outerBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        outerBorderPaint.setColor(Color.WHITE);
        outerBorderPaint.setStyle(Paint.Style.FILL);

        // Heading Cone Paint
        headingConePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        headingConePaint.setColor(Color.parseColor("#806366F1"));
        headingConePaint.setStyle(Paint.Style.FILL);

        startPulseAnimation();
    }

    private void startPulseAnimation() {
        pulseAnimator = ValueAnimator.ofFloat(0f, 1f);
        pulseAnimator.setDuration(1800);
        pulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnimator.addUpdateListener(animation -> {
            pulseProgress = (float) animation.getAnimatedValue();
            if (mapView != null) {
                mapView.postInvalidate();
            }
        });
        pulseAnimator.start();
    }

    public void updateLocation(Location location) {
        if (location == null) return;

        double newLat = location.getLatitude();
        double newLng = location.getLongitude();
        GeoPoint newPoint = new GeoPoint(newLat, newLng);

        if (location.hasAccuracy()) {
            accuracyRadiusMeters = location.getAccuracy();
        }

        if (currentGeoPoint == null) {
            currentGeoPoint = newPoint;
            targetGeoPoint = newPoint;
            if (mapView != null) mapView.postInvalidate();
            return;
        }

        // Animate smooth position movement
        if (locationAnimator != null && locationAnimator.isRunning()) {
            locationAnimator.cancel();
        }

        final double startLat = currentGeoPoint.getLatitude();
        final double startLng = currentGeoPoint.getLongitude();

        targetGeoPoint = newPoint;
        locationAnimator = ValueAnimator.ofFloat(0f, 1f);
        locationAnimator.setDuration(500);
        locationAnimator.addUpdateListener(animation -> {
            float fraction = (float) animation.getAnimatedValue();
            double curLat = startLat + (newLat - startLat) * fraction;
            double curLng = startLng + (newLng - startLng) * fraction;
            currentGeoPoint = new GeoPoint(curLat, curLng);
            if (mapView != null) mapView.postInvalidate();
        });
        locationAnimator.start();

        // Animate smooth bearing rotation
        if (location.hasBearing()) {
            float newBearing = location.getBearing();
            if (bearingAnimator != null && bearingAnimator.isRunning()) {
                bearingAnimator.cancel();
            }

            final float startBearing = currentBearing;
            targetBearing = newBearing;
            bearingAnimator = ValueAnimator.ofFloat(0f, 1f);
            bearingAnimator.setDuration(350);
            bearingAnimator.addUpdateListener(animation -> {
                float fraction = (float) animation.getAnimatedValue();
                currentBearing = startBearing + (targetBearing - startBearing) * fraction;
            });
            bearingAnimator.start();
        }
    }

    @Override
    public void draw(Canvas canvas, MapView mapView, boolean shadow) {
        if (shadow || currentGeoPoint == null) return;

        Point screenPoint = new Point();
        mapView.getProjection().toPixels(currentGeoPoint, screenPoint);

        int cx = screenPoint.x;
        int cy = screenPoint.y;

        // 1. Draw Accuracy Radius Circle
        if (accuracyRadiusMeters > 0) {
            float accuracyRadiusPixels = mapView.getProjection().metersToEquatorPixels(accuracyRadiusMeters);
            if (accuracyRadiusPixels > 10) {
                canvas.drawCircle(cx, cy, accuracyRadiusPixels, accuracyPaint);
            }
        }

        // 2. Draw Pulse Aura Effect
        float maxPulseRadius = 60f;
        float minPulseRadius = 18f;
        float currentPulseRadius = minPulseRadius + (maxPulseRadius - minPulseRadius) * pulseProgress;
        int pulseAlpha = (int) (160 * (1f - pulseProgress));
        pulsePaint.setAlpha(Math.max(0, pulseAlpha));
        canvas.drawCircle(cx, cy, currentPulseRadius, pulsePaint);

        // 3. Draw Heading Cone (if bearing available)
        if (targetBearing != 0f) {
            canvas.save();
            canvas.rotate(currentBearing, cx, cy);
            Path conePath = new Path();
            conePath.moveTo(cx, cy);
            conePath.lineTo(cx - 24, cy - 55);
            conePath.arcTo(cx - 24, cy - 65, cx + 24, cy - 45, 180, 180, false);
            conePath.lineTo(cx, cy);
            conePath.close();
            canvas.drawPath(conePath, headingConePaint);
            canvas.restore();
        }

        // 4. Draw Outer White Ring
        canvas.drawCircle(cx, cy, 14f, outerBorderPaint);

        // 5. Draw Inner Primary Blue Location Dot
        canvas.drawCircle(cx, cy, 10f, innerDotPaint);
    }

    public void onDestroy() {
        if (pulseAnimator != null) pulseAnimator.cancel();
        if (locationAnimator != null) locationAnimator.cancel();
        if (bearingAnimator != null) bearingAnimator.cancel();
    }
}
