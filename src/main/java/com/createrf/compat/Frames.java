package com.createrf.compat;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Local-to-world transforms for blocks that live inside a Sable sub-level (Create Aeronautics ships, etc). */
public final class Frames {
    private Frames() {}

    /** World-space position of a point given in the level's block coordinates (identity unless in a sub-level). */
    public static Vec3 toWorld(Level level, Vec3 pos) {
        if (SableCompat.available()) {
            Vec3 w = SableCompat.toWorld(level, pos);
            if (w != null) return w;
        }
        return pos;
    }

    /** World-space direction for a direction given in the block coordinates at {@code pos}. */
    public static Vec3 dirToWorld(Level level, Vec3 pos, Vec3 dir) {
        if (SableCompat.available()) {
            Vec3 w = SableCompat.dirToWorld(level, pos, dir);
            if (w != null) return w;
        }
        return dir;
    }

    /** Velocity (blocks per second) of whatever carries this position, from Sable or zero. */
    public static Vec3 velocity(Level level, Vec3 pos) {
        if (SableCompat.available()) {
            Vec3 v = SableCompat.velocity(level, pos);
            if (v != null) return v;
        }
        return Vec3.ZERO;
    }
}
