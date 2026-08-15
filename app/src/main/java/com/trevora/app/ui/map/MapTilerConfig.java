package com.trevora.app.ui.map;

import android.content.Context;

import com.trevora.app.BuildConfig;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.ITileSource;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.views.MapView;

/**
 * Centralized MapTiler vector/raster tile service integration with high-performance
 * disk tile caching. Automatically falls back to standard OpenStreetMap (MAPNIK)
 * when no valid MapTiler key is configured.
 */
public class MapTilerConfig {

    private static String maptilerApiKey = BuildConfig.MAPTILER_API_KEY;

    public static boolean hasValidKey() {
        return maptilerApiKey != null
                && !maptilerApiKey.trim().isEmpty()
                && !maptilerApiKey.equals("YOUR_KEY");
    }

    public static ITileSource getTileSource() {
        if (hasValidKey()) {
            return new XYTileSource(
                    "MapTilerStreets",
                    0, 19, 256, ".png?key=" + maptilerApiKey,
                    new String[]{"https://api.maptiler.com/maps/streets-v2/"},
                    "© MapTiler © OpenStreetMap contributors"
            );
        } else {
            return TileSourceFactory.MAPNIK;
        }
    }

    public static void setApiKey(String key) {
        if (key != null && !key.trim().isEmpty() && !key.equals("YOUR_KEY")) {
            maptilerApiKey = key.trim();
        }
    }

    /**
     * Increases RAM and Disk tile filesystem cache so previously viewed areas load instantly on revisit.
     */
    public static void configureMapTileCaching(Context context) {
        if (context == null) return;
        try {
            Configuration.getInstance().setUserAgentValue(context.getPackageName());
            Configuration.getInstance().setCacheMapTileCount((short) 50); // Increased RAM tile cache
            Configuration.getInstance().setTileFileSystemCacheMaxBytes(250L * 1024L * 1024L); // 250 MB disk cache
            Configuration.getInstance().setTileFileSystemCacheTrimBytes(200L * 1024L * 1024L); // 200 MB trim target
        } catch (Exception ignored) {
        }
    }

    /**
     * Applies MapTiler Streets tile source (or MAPNIK fallback) and optimizes caching on the provided MapView.
     */
    public static void applyMapTiler(MapView mapView) {
        if (mapView == null) return;
        configureMapTileCaching(mapView.getContext());
        try {
            mapView.setTileSource(getTileSource());
        } catch (Exception e) {
            // Reliable fallback to standard OpenStreetMap MAPNIK
            mapView.setTileSource(TileSourceFactory.MAPNIK);
        }
    }
}
