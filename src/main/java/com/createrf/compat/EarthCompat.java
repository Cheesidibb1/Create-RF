package com.createrf.compat;

import com.createrf.Config;
import com.createrf.CreateRF;
import com.createrf.rf.WorldScale;
import net.neoforged.fml.ModList;

/**
 * Earth-platform support. Real-world terrain generators (Tellus, Terrarium Expanded, Earthwoven, TFC: Real World
 * and friends) build the planet at a fixed scale, so radio must see a real planet: curvature, radio horizon,
 * real ionospheric hop geometry. Detection is by mod id (configurable) because those mods expose no common API;
 * the scale comes from {@code metersPerBlock} (or {@code /rf scale}).
 */
public final class EarthCompat {
    private static final String[] AERONAUTICS_IDS = {"aeronautics", "create_aeronautics", "createaeronautics"};

    private EarthCompat() {}

    public static void init() {
        ModList mods = ModList.get();
        for (String id : Config.EARTH_MOD_IDS.get()) {
            if (!id.isEmpty() && mods.isLoaded(id)) {
                CreateRF.LOGGER.info("Earth-terrain mod '{}' detected: earth curvature and real-scale skywave are {} (scale {} m/block)",
                        id, WorldScale.earth() ? "ACTIVE" : "available", WorldScale.metersPerBlock());
                return;
            }
        }
    }

    public static boolean aeronauticsLoaded() {
        for (String id : AERONAUTICS_IDS) if (ModList.get().isLoaded(id)) return true;
        return false;
    }
}
