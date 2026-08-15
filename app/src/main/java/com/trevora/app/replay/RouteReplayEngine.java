package com.trevora.app.replay;

import android.os.Handler;
import android.os.Looper;

import com.trevora.app.data.local.entity.TimelineEntity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Playback engine for replaying a recorded GPS route frame-by-frame on OpenStreetMap.
 * Handles play/pause, seek, variable speed multipliers (1x, 2x, 4x, 8x),
 * and triggers timeline event overlays (Photos, Tourist Places, Notes).
 */
public class RouteReplayEngine {

    public static class ReplayFrame {
        public int index;
        public GeoPoint geoPoint;
        public double distanceKm;
        public double speedKmh;
        public long timestampMs;
        public String formattedTime;
        public TimelineEntity triggeredEvent;
    }

    public interface ReplayListener {
        void onReplayFrame(ReplayFrame frame, List<GeoPoint> coveredPath);
        void onTimelineEvent(TimelineEntity event);
        void onReplayStateChanged(boolean isPlaying);
        void onReplayFinished();
    }

    private final List<ReplayFrame> frames = new ArrayList<>();
    private final List<TimelineEntity> timelineEvents = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ReplayListener listener;

    private int currentIndex = 0;
    private boolean isPlaying = false;
    private float speedMultiplier = 1.0f; // 1x, 2x, 4x, 8x
    private static final long BASE_INTERVAL_MS = 1000L; // 1 second per frame

    private final Runnable replayRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isPlaying || currentIndex >= frames.size()) {
                if (currentIndex >= frames.size()) {
                    isPlaying = false;
                    if (listener != null) {
                        listener.onReplayStateChanged(false);
                        listener.onReplayFinished();
                    }
                }
                return;
            }

            ReplayFrame frame = frames.get(currentIndex);
            List<GeoPoint> covered = new ArrayList<>();
            for (int i = 0; i <= currentIndex; i++) {
                covered.add(frames.get(i).geoPoint);
            }

            if (listener != null) {
                listener.onReplayFrame(frame, covered);
                if (frame.triggeredEvent != null) {
                    listener.onTimelineEvent(frame.triggeredEvent);
                }
            }

            currentIndex++;
            long delay = Math.max(100L, (long) (BASE_INTERVAL_MS / speedMultiplier));
            handler.postDelayed(this, delay);
        }
    };

    public void setListener(ReplayListener listener) {
        this.listener = listener;
    }

    public void loadRouteData(String coordinatesJson, List<TimelineEntity> events) {
        frames.clear();
        timelineEvents.clear();
        if (events != null) timelineEvents.addAll(events);

        if (coordinatesJson == null || coordinatesJson.isEmpty()) return;

        try {
            JSONArray array = new JSONArray(coordinatesJson);
            double totalDist = 0.0;
            GeoPoint lastPoint = null;
            SimpleDateFormat sdf = new SimpleDateFormat("hh:mm a", Locale.US);

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                double lat = obj.has("latitude") ? obj.getDouble("latitude") : (obj.has("lat") ? obj.getDouble("lat") : 0.0);
                double lon = obj.has("longitude") ? obj.getDouble("longitude") : (obj.has("lon") ? obj.getDouble("lon") : 0.0);
                double speed = obj.has("speedKmh") ? obj.getDouble("speedKmh") : (obj.has("speed") ? obj.getDouble("speed") * 3.6 : 35.0);
                long timeMs = obj.has("timestampMs") ? obj.getLong("timestampMs") : (obj.has("time") ? obj.getLong("time") : System.currentTimeMillis() + (i * 5000L));

                GeoPoint currentPoint = new GeoPoint(lat, lon);
                if (lastPoint != null) {
                    totalDist += lastPoint.distanceToAsDouble(currentPoint) / 1000.0;
                }
                lastPoint = currentPoint;

                ReplayFrame frame = new ReplayFrame();
                frame.index = i;
                frame.geoPoint = currentPoint;
                frame.distanceKm = totalDist;
                frame.speedKmh = speed;
                frame.timestampMs = timeMs;
                frame.formattedTime = sdf.format(new Date(timeMs));

                // Check if any timeline event matches this frame's index/time
                frame.triggeredEvent = findMatchingEvent(i, array.length(), timeMs);

                frames.add(frame);
            }
        } catch (Exception ignored) {}
    }

    private TimelineEntity findMatchingEvent(int frameIndex, int totalFrames, long timeMs) {
        if (timelineEvents.isEmpty()) return null;
        int eventIndex = Math.min(timelineEvents.size() - 1, (frameIndex * timelineEvents.size()) / Math.max(1, totalFrames));
        return timelineEvents.get(eventIndex);
    }

    public void start() {
        if (frames.isEmpty()) return;
        if (currentIndex >= frames.size()) currentIndex = 0;
        isPlaying = true;
        handler.removeCallbacks(replayRunnable);
        handler.post(replayRunnable);
        if (listener != null) listener.onReplayStateChanged(true);
    }

    public void pause() {
        isPlaying = false;
        handler.removeCallbacks(replayRunnable);
        if (listener != null) listener.onReplayStateChanged(false);
    }

    public void seekToPercent(int percent) {
        if (frames.isEmpty()) return;
        percent = Math.max(0, Math.min(100, percent));
        currentIndex = (percent * (frames.size() - 1)) / 100;

        ReplayFrame frame = frames.get(currentIndex);
        List<GeoPoint> covered = new ArrayList<>();
        for (int i = 0; i <= currentIndex; i++) {
            covered.add(frames.get(i).geoPoint);
        }

        if (listener != null) {
            listener.onReplayFrame(frame, covered);
        }
    }

    public void setSpeedMultiplier(float multiplier) {
        this.speedMultiplier = Math.max(0.5f, multiplier);
    }

    public float getSpeedMultiplier() {
        return speedMultiplier;
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    public int TotalFrames() {
        return frames.size();
    }
}
