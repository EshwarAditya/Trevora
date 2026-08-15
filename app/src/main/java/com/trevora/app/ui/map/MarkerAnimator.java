package com.trevora.app.ui.map;

import android.animation.ValueAnimator;
import android.view.animation.OvershootInterpolator;

import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

/**
 * Utility for animating OpenStreetMap markers with smooth drop-in and bounce-on-click animations.
 */
public class MarkerAnimator {

    public static void animateMarkerDrop(Marker marker, MapView mapView) {
        if (marker == null || mapView == null) return;

        ValueAnimator dropAnimator = ValueAnimator.ofFloat(0f, 1f);
        dropAnimator.setDuration(600);
        dropAnimator.setInterpolator(new OvershootInterpolator(1.4f));

        dropAnimator.addUpdateListener(animation -> {
            float val = (float) animation.getAnimatedValue();
            marker.setAlpha(val);
            mapView.postInvalidate();
        });

        dropAnimator.start();
    }

    public static void animateMarkerBounce(Marker marker, MapView mapView) {
        if (marker == null || mapView == null) return;

        ValueAnimator bounceAnimator = ValueAnimator.ofFloat(0f, 1f);
        bounceAnimator.setDuration(450);
        bounceAnimator.setInterpolator(new OvershootInterpolator(3.0f));

        bounceAnimator.addUpdateListener(animation -> {
            float val = (float) animation.getAnimatedValue();
            float bounceOffset = (float) Math.sin(val * Math.PI) * 0.15f;
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM + bounceOffset);
            mapView.postInvalidate();
        });

        bounceAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                mapView.postInvalidate();
            }
        });

        bounceAnimator.start();
    }
}
