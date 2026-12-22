package com.fimi.fix;

import android.content.Context;
import android.util.Log;
import com.amap.api.maps.AMap;
import com.amap.api.maps.model.Tile;
import com.amap.api.maps.model.TileOverlay;
import com.amap.api.maps.model.TileOverlayOptions;
import com.amap.api.maps.model.TileProvider;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.WeakHashMap;

/**
 * Puts worldwide map tiles over the built-in Chinese map: OpenStreetMap for the
 * normal view, Esri World Imagery for the satellite view. Tiles are kept on the phone.
 */
public class MapFix implements TileProvider {
    private static final WeakHashMap<AMap, Object[]> MAPS = new WeakHashMap<AMap, Object[]>();
    private static boolean logged;
    private final boolean sat;

    private MapFix(boolean sat) {
        this.sat = sat;
    }

    /** Replaces AMap.setMapType: sets the type and the matching tile layer. */
    public static void setType(AMap map, int type) {
        if (map == null) return;
        try {
            map.setMapType(type);
        } catch (Throwable t) {
        }
        try {
            boolean sat = type == 2;
            synchronized (MAPS) {
                Object[] cur = MAPS.get(map);
                if (cur != null) {
                    if (((Boolean) cur[1]).booleanValue() == sat) return;
                    ((TileOverlay) cur[0]).remove();
                }
                TileOverlay o = map.addTileOverlay(new TileOverlayOptions()
                        .tileProvider(new MapFix(sat))
                        .diskCacheEnabled(false)
                        .memoryCacheEnabled(true)
                        .zIndex(-1f));
                MAPS.put(map, new Object[] {o, Boolean.valueOf(sat)});
                Log.i("NetFix", "map tiles: " + (sat ? "imagery" : "osm"));
            }
        } catch (Throwable t) {
            Log.w("NetFix", "map tiles failed", t);
        }
    }

    public int getTileWidth() {
        return 256;
    }

    public int getTileHeight() {
        return 256;
    }

    private static byte[] read(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream(32768);
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        in.close();
        return o.toByteArray();
    }

    public Tile getTile(int x, int y, int zoom) {
        try {
            if (zoom < 0 || zoom > 19) return NO_TILE;
            Context c = Lang.app();
            File f = null;
            if (c != null) {
                f = new File(c.getCacheDir(), "maptiles/" + (sat ? "sat" : "osm") + "/" + zoom + "/" + x + "/" + y);
                if (f.length() > 0) return new Tile(256, 256, read(new FileInputStream(f)));
            }
            String u = sat
                    ? "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/" + zoom + "/" + y + "/" + x
                    : "https://tile.openstreetmap.org/" + zoom + "/" + x + "/" + y + ".png";
            HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection();
            h.setConnectTimeout(8000);
            h.setReadTimeout(12000);
            h.setRequestProperty("User-Agent", "MiDrone4K-patched/1.0 (Android; personal use)");
            try {
                int code = h.getResponseCode();
                if (code != 200) {
                    if (!logged) {
                        logged = true;
                        Log.w("NetFix", "map tile http " + code + " " + u);
                    }
                    return NO_TILE;
                }
                byte[] d = read(h.getInputStream());
                if (d.length == 0) return NO_TILE;
                if (f != null) {
                    try {
                        f.getParentFile().mkdirs();
                        File tmp = new File(f.getPath() + ".tmp");
                        FileOutputStream o = new FileOutputStream(tmp);
                        o.write(d);
                        o.close();
                        tmp.renameTo(f);
                    } catch (Throwable t) {
                    }
                }
                return new Tile(256, 256, d);
            } finally {
                h.disconnect();
            }
        } catch (Throwable t) {
            if (!logged) {
                logged = true;
                Log.w("NetFix", "map tile failed", t);
            }
            return NO_TILE;
        }
    }
}
