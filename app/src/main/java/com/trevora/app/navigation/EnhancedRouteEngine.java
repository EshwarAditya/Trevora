package com.trevora.app.navigation;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Asynchronous routing engine for Enhanced Navigation:
 * Calculates distance, ETA, traffic status, route polyline points (via OpenStreetMap OSRM routing with offline fallback),
 * and en-route waypoints (Fuel Stops, EV Charging Stations, Tourist Places) according to RouteProfile rules.
 */
public class EnhancedRouteEngine {

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static final String OSRM_BASE_URL = "https://router.project-osrm.org/route/v1/";

    public static class EnRouteStop {
        public String title;
        public String category; // "Fuel", "EV", "Tourist"
        public GeoPoint point;
        public double distanceKmFromStart;

        public EnRouteStop(String title, String category, GeoPoint point, double distanceKmFromStart) {
            this.title = title;
            this.category = category;
            this.point = point;
            this.distanceKmFromStart = distanceKmFromStart;
        }
    }

    public static class ManeuverStep {
        public String instruction;
        public String turnType; // "straight", "right", "left", "arrive"
        public GeoPoint point;
        public double distanceMetersFromStart;

        public ManeuverStep(String instruction, String turnType, GeoPoint point, double distanceMetersFromStart) {
            this.instruction = instruction;
            this.turnType = turnType;
            this.point = point;
            this.distanceMetersFromStart = distanceMetersFromStart;
        }
    }

    public static class RouteResult {
        public double distanceKm;
        public int etaMinutes;
        public String etaFormatted;
        public String trafficStatus;
        public List<GeoPoint> polylinePoints;
        public List<EnRouteStop> enRouteStops;
        public List<ManeuverStep> maneuvers;

        public RouteResult() {
            polylinePoints = new ArrayList<>();
            enRouteStops = new ArrayList<>();
            maneuvers = new ArrayList<>();
        }
    }

    public static class RouteCandidate {
        public String routeType; // "Fastest", "Shortest", "Scenic"
        public String title; // "⚡ Fastest Route", "📐 Shortest Route", "🏞️ Scenic Route"
        public String colorHex; // "#2563EB", "#059669", "#9333EA"
        public RouteResult result;
        public boolean isSelected;

        public RouteCandidate(String routeType, String title, String colorHex, RouteResult result, boolean isSelected) {
            this.routeType = routeType;
            this.title = title;
            this.colorHex = colorHex;
            this.result = result;
            this.isSelected = isSelected;
        }
    }

    public interface RouteCallback {
        void onSuccess(RouteResult result);
        void onError(Exception e);
    }

    public interface MultiRouteCallback {
        void onSuccess(List<RouteCandidate> candidates);
        void onError(Exception e);
    }

    public static void calculateRoute(GeoPoint origin, GeoPoint destination, RouteProfile profile, RouteCallback callback) {
        calculateRoute(origin, destination, "Destination", profile, callback);
    }

    public static void calculateRoute(GeoPoint origin, GeoPoint destination, String destinationName, RouteProfile profile, RouteCallback callback) {
        if (origin == null || destination == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Origin or Destination location unavailable"));
            return;
        }
        if (profile == null) profile = new RouteProfile();

        final GeoPoint start = origin;
        final GeoPoint end = destination;
        final String destName = destinationName != null ? destinationName : "Destination";
        final RouteProfile activeProfile = profile;

        executor.execute(() -> {
            try {
                RouteResult result = computeSingleRouteSync(start, end, destName, activeProfile);
                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(result));
                }
            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }



    public static boolean isRouteValid(GeoPoint userPoint, List<GeoPoint> routePoints, double maxDeviationMeters) {
        if (userPoint == null || routePoints == null || routePoints.isEmpty()) return false;
        double minDistance = Double.MAX_VALUE;
        for (GeoPoint pt : routePoints) {
            double dist = userPoint.distanceToAsDouble(pt);
            if (dist < minDistance) {
                minDistance = dist;
            }
        }
        return minDistance <= maxDeviationMeters;
    }

    public static class OsrmParsedRoute {
        public List<GeoPoint> points = new ArrayList<>();
        public double distanceKm = 0.0;
        public int durationMins = 0;
        public List<ManeuverStep> maneuvers = new ArrayList<>();
    }

    public static RouteResult computeSingleRouteSync(GeoPoint start, GeoPoint end, String destName, RouteProfile activeProfile) {
        List<OsrmParsedRoute> osrmRoutes = fetchOsrmRoutesDetails(start, end, activeProfile, false);
        boolean isOfflineFallback = false;
        
        OsrmParsedRoute parsed = (osrmRoutes != null && !osrmRoutes.isEmpty()) ? osrmRoutes.get(0) : null;
        List<GeoPoint> points;
        double distanceKm;
        int etaMinutes;
        List<ManeuverStep> maneuvers;

        if (parsed != null && !parsed.points.isEmpty()) {
            points = parsed.points;
            distanceKm = parsed.distanceKm;
            etaMinutes = Math.max(1, parsed.durationMins);
            maneuvers = (parsed.maneuvers != null && !parsed.maneuvers.isEmpty())
                    ? parsed.maneuvers
                    : generateManeuvers(points, destName);
        } else {
            RouteResult fallback = OfflineRouteCacheManager.getInstance().generateOfflineFallbackRoute(start, end, destName);
            if (fallback != null) {
                return fallback;
            }
            points = new ArrayList<>();
            points.add(start);
            points.add(end);
            distanceKm = start.distanceToAsDouble(end) / 1000.0;
            double speedKmH = RouteProfile.MODE_WALKING.equals(activeProfile.transportMode) ? 4.8 : 45.0;
            etaMinutes = Math.max(1, (int) Math.round((distanceKm / speedKmH) * 60.0));
            maneuvers = generateManeuvers(points, destName);
            isOfflineFallback = true;
        }

        String etaFormatted;
        if (etaMinutes >= 60) {
            int hrs = etaMinutes / 60;
            int mins = etaMinutes % 60;
            etaFormatted = String.format(Locale.US, "%d hr %d min", hrs, mins);
        } else {
            etaFormatted = String.format(Locale.US, "%d min", etaMinutes);
        }

        String trafficStatus;
        if (isOfflineFallback) {
            trafficStatus = "📶 Offline Direct Line (Emergency Fallback)";
        } else {
            trafficStatus = "Live traffic unavailable";
        }

        List<EnRouteStop> stops = generateEnRouteStops(start, end, distanceKm, activeProfile);

        RouteResult result = new RouteResult();
        result.distanceKm = Math.round(distanceKm * 10.0) / 10.0;
        result.etaMinutes = etaMinutes;
        result.etaFormatted = etaFormatted;
        result.trafficStatus = trafficStatus;
        result.polylinePoints = points;
        result.maneuvers = maneuvers;
        result.enRouteStops = stops;

        return result;
    }

    public static void calculateMultiRoutes(GeoPoint origin, GeoPoint destination, String destinationName, RouteProfile baseProfile, MultiRouteCallback callback) {
        if (origin == null || destination == null) {
            if (callback != null) callback.onError(new IllegalArgumentException("Origin or Destination location unavailable"));
            return;
        }
        if (baseProfile == null) baseProfile = new RouteProfile();

        final GeoPoint start = origin;
        final GeoPoint end = destination;
        final String destName = destinationName != null ? destinationName : "Destination";
        final RouteProfile activeProfile = baseProfile;

        executor.execute(() -> {
            try {
                List<RouteCandidate> candidates = new ArrayList<>();
                List<OsrmParsedRoute> osrmRoutes = fetchOsrmRoutesDetails(start, end, activeProfile, true);

                if (osrmRoutes != null && !osrmRoutes.isEmpty()) {
                    String[] titles = new String[]{"⚡ Primary Route", "📐 Alternate Route 1", "🏞️ Alternate Route 2"};
                    String[] colors = new String[]{"#2563EB", "#059669", "#9333EA"};
                    String[] types = new String[]{RouteProfile.TYPE_FASTEST, RouteProfile.TYPE_SHORTEST, RouteProfile.TYPE_SCENIC};

                    for (int i = 0; i < osrmRoutes.size() && i < 3; i++) {
                        OsrmParsedRoute route = osrmRoutes.get(i);
                        RouteResult res = new RouteResult();
                        res.distanceKm = Math.round(route.distanceKm * 10.0) / 10.0;
                        res.etaMinutes = Math.max(1, route.durationMins);
                        res.etaFormatted = res.etaMinutes >= 60 ? (res.etaMinutes / 60) + " hr " + (res.etaMinutes % 60) + " min" : res.etaMinutes + " min";
                        res.trafficStatus = "Live traffic unavailable";
                        res.polylinePoints = route.points;
                        res.maneuvers = (route.maneuvers != null && !route.maneuvers.isEmpty()) ? route.maneuvers : generateManeuvers(route.points, destName);
                        res.enRouteStops = generateEnRouteStops(start, end, res.distanceKm, activeProfile);

                        boolean isSelected = (i == 0);
                        candidates.add(new RouteCandidate(types[i], titles[i], colors[i], res, isSelected));
                    }
                } else {
                    RouteResult primary = computeSingleRouteSync(start, end, destName, activeProfile);
                    candidates.add(new RouteCandidate(RouteProfile.TYPE_FASTEST, "⚡ Primary Route", "#2563EB", primary, true));
                }

                if (candidates.size() < 2) {
                    candidates.add(new RouteCandidate("UNAVAILABLE", "Alternate Route (Unavailable)", "#64748B", null, false));
                }

                if (callback != null) {
                    mainHandler.post(() -> callback.onSuccess(candidates));
                }

            } catch (Exception e) {
                if (callback != null) {
                    mainHandler.post(() -> callback.onError(e));
                }
            }
        });
    }

    private static List<OsrmParsedRoute> fetchOsrmRoutesDetails(GeoPoint start, GeoPoint end, RouteProfile profile, boolean requestAlternatives) {
        String profileMode = "driving";
        if (RouteProfile.MODE_WALKING.equals(profile.transportMode)) {
            profileMode = "foot";
        } else if (RouteProfile.MODE_CYCLING.equals(profile.transportMode)) {
            profileMode = "bike";
        }

        String urlStr = String.format(Locale.US,
                "%s%s/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true%s",
                OSRM_BASE_URL, profileMode,
                start.getLongitude(), start.getLatitude(),
                end.getLongitude(), end.getLatitude(),
                requestAlternatives ? "&alternatives=true" : "");

        try {
            URL url = new URL(urlStr);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestProperty("User-Agent", "TrevoraApp/1.0");

            if (conn.getResponseCode() == HttpURLConnection.HTTP_OK) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                reader.close();

                JSONObject response = new JSONObject(sb.toString());
                JSONArray routes = response.optJSONArray("routes");
                if (routes != null && routes.length() > 0) {
                    List<OsrmParsedRoute> parsedRoutes = new ArrayList<>();
                    for (int r = 0; r < routes.length(); r++) {
                        JSONObject routeObj = routes.getJSONObject(r);
                        OsrmParsedRoute parsed = new OsrmParsedRoute();
                        parsed.distanceKm = routeObj.optDouble("distance", 0.0) / 1000.0;
                        parsed.durationMins = (int) Math.round(routeObj.optDouble("duration", 0.0) / 60.0);

                        JSONObject geometry = routeObj.optJSONObject("geometry");
                        if (geometry != null) {
                            JSONArray coords = geometry.optJSONArray("coordinates");
                            if (coords != null) {
                                for (int i = 0; i < coords.length(); i++) {
                                    JSONArray coord = coords.getJSONArray(i);
                                    parsed.points.add(new GeoPoint(coord.getDouble(1), coord.getDouble(0)));
                                }
                            }
                        }

                        // Parse OSRM Maneuver Steps
                        JSONArray legs = routeObj.optJSONArray("legs");
                        if (legs != null && legs.length() > 0) {
                            JSONObject leg = legs.getJSONObject(0);
                            JSONArray steps = leg.optJSONArray("steps");
                            if (steps != null) {
                                double accumMeters = 0.0;
                                for (int s = 0; s < steps.length(); s++) {
                                    JSONObject stepObj = steps.getJSONObject(s);
                                    double stepDist = stepObj.optDouble("distance", 0.0);
                                    accumMeters += stepDist;

                                    JSONObject maneuverObj = stepObj.optJSONObject("maneuver");
                                    String modifier = maneuverObj != null ? maneuverObj.optString("modifier", "") : "";
                                    String turnType = "straight";
                                    if (modifier.contains("right")) turnType = "right";
                                    else if (modifier.contains("left")) turnType = "left";
                                    else if ("arrive".equals(maneuverObj != null ? maneuverObj.optString("type") : "")) turnType = "arrive";

                                    String name = stepObj.optString("name", "");
                                    String instruction = name.isEmpty() ? "Proceed on route" : "Onto " + name;

                                    GeoPoint pt = parsed.points.isEmpty() ? start : parsed.points.get(Math.min(s, parsed.points.size() - 1));
                                    if (maneuverObj != null && maneuverObj.has("location")) {
                                        JSONArray locArray = maneuverObj.getJSONArray("location");
                                        pt = new GeoPoint(locArray.getDouble(1), locArray.getDouble(0));
                                    }
                                    parsed.maneuvers.add(new ManeuverStep(instruction, turnType, pt, accumMeters));
                                }
                            }
                        }

                        if (!parsed.points.isEmpty()) {
                            parsedRoutes.add(parsed);
                        }
                    }
                    return parsedRoutes;
                }
            }
            conn.disconnect();
        } catch (Exception ignored) {}
        return null;
    }



    private static List<EnRouteStop> generateEnRouteStops(GeoPoint start, GeoPoint end, double distanceKm, RouteProfile profile) {
        List<EnRouteStop> stops = new ArrayList<>();
        if (start == null || end == null) return stops;

        // Bounding box of the route with padding (~5 km)
        double minLat = Math.min(start.getLatitude(), end.getLatitude()) - 0.05;
        double maxLat = Math.max(start.getLatitude(), end.getLatitude()) + 0.05;
        double minLon = Math.min(start.getLongitude(), end.getLongitude()) - 0.05;
        double maxLon = Math.max(start.getLongitude(), end.getLongitude()) + 0.05;

        // 1. Add real Tourist Places from TelanganaTouristRepository
        List<com.trevora.app.data.model.TouristPlace> touristPlaces = com.trevora.app.data.repository.TelanganaTouristRepository.getInstance().getAllPlaces();
        if (touristPlaces != null) {
            for (com.trevora.app.data.model.TouristPlace place : touristPlaces) {
                double plat = place.getLatitude();
                double plon = place.getLongitude();
                if (plat >= minLat && plat <= maxLat && plon >= minLon && plon <= maxLon) {
                    GeoPoint pt = new GeoPoint(plat, plon);
                    double distFromStartKm = start.distanceToAsDouble(pt) / 1000.0;
                    stops.add(new EnRouteStop(place.getName(), "Tourist", pt, Math.round(distFromStartKm * 10.0) / 10.0));
                }
            }
        }

        // 2. Add real nearby Energy Stations (Fuel / EV) if location is valid
        android.location.Location startLoc = new android.location.Location("gps");
        startLoc.setLatitude(start.getLatitude());
        startLoc.setLongitude(start.getLongitude());

        List<com.trevora.app.location.energy.EnergyStation> energyStations = com.trevora.app.location.energy.EnergyStationFinder.findNearbyStations(startLoc, null);
        if (energyStations != null) {
            for (com.trevora.app.location.energy.EnergyStation station : energyStations) {
                double slat = station.latitude;
                double slon = station.longitude;
                if (slat >= minLat && slat <= maxLat && slon >= minLon && slon <= maxLon) {
                    GeoPoint pt = new GeoPoint(slat, slon);
                    double distFromStartKm = start.distanceToAsDouble(pt) / 1000.0;
                    String category = station.isEVStation() ? "EV" : "Fuel";
                    stops.add(new EnRouteStop(station.name, category, pt, Math.round(distFromStartKm * 10.0) / 10.0));
                }
            }
        }

        return stops;
    }

    private static List<ManeuverStep> generateManeuvers(List<GeoPoint> points, String destName) {
        List<ManeuverStep> steps = new ArrayList<>();
        if (points == null || points.size() < 2) return steps;

        double accumDist = 0.0;
        steps.add(new ManeuverStep("Proceed towards " + (destName != null ? destName : "destination"), "straight", points.get(0), 0.0));

        for (int i = 1; i < points.size() - 1; i++) {
            GeoPoint prev = points.get(i - 1);
            GeoPoint curr = points.get(i);
            GeoPoint next = points.get(i + 1);

            accumDist += prev.distanceToAsDouble(curr);

            double bearing1 = prev.bearingTo(curr);
            double bearing2 = curr.bearingTo(next);
            double diff = bearing2 - bearing1;
            while (diff < -180) diff += 360;
            while (diff > 180) diff -= 360;

            if (diff > 25 && diff < 155) {
                steps.add(new ManeuverStep("Turn right ahead", "right", curr, accumDist));
            } else if (diff < -25 && diff > -155) {
                steps.add(new ManeuverStep("Turn left ahead", "left", curr, accumDist));
            }
        }

        GeoPoint lastPoint = points.get(points.size() - 1);
        accumDist += points.get(points.size() - 2).distanceToAsDouble(lastPoint);
        steps.add(new ManeuverStep("Arrive at " + (destName != null ? destName : "destination"), "arrive", lastPoint, accumDist));

        return steps;
    }
}

