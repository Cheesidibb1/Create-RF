package com.createrf.rf;

import com.createrf.Config;
import net.neoforged.fml.ModList;

/** World scale and earth-platform state: how many real metres a block represents, and whether the world is "Earth". */
public final class WorldScale {
    private static volatile double override = Double.NaN;
    private static volatile double compatScale = Double.NaN;
    private static volatile Boolean compatEarth = null;

    private WorldScale() {}

    public static double metersPerBlock() {
        if (!Double.isNaN(override)) return override;
        if (!Double.isNaN(compatScale)) return compatScale;
        return Config.METERS_PER_BLOCK.get();
    }

    /** Runtime override from /rf scale (not persisted). NaN clears it. */
    public static void setOverride(double mpb) {
        override = mpb;
    }

    public static void setCompatScale(double mpb) {
        compatScale = mpb;
    }

    public static void setCompatEarth(boolean e) {
        compatEarth = e;
    }

    public static boolean earth() {
        switch (Config.EARTH_MODE.get()) {
            case ON: return true;
            case OFF: return false;
            default:
                if (compatEarth != null) return compatEarth;
                for (String id : Config.EARTH_MOD_IDS.get()) {
                    if (!id.isEmpty() && ModList.get().isLoaded(id)) return true;
                }
                return false;
        }
    }

    public static boolean curvature() {
        return earth() && Config.EARTH_CURVATURE.get();
    }
}
