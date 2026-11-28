package com.createrf.compat;

import com.createrf.CreateRF;
import com.createrf.rf.RfWorld;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sable sub-level compatibility (this is what Create: Aeronautics ships are built on). Everything goes through
 * reflection against Sable's public "companion" API, so there is no hard dependency and a missing or changed
 * API simply disables the feature instead of crashing.
 */
public final class SableCompat {
    private static boolean ok;
    private static Object companion;
    private static Method getContaining;   // (Level,int,int) -> SubLevelAccess
    private static Method getAllIntersecting; // (Level, BoundingBox3dc)
    private static Method getVelocity;     // (Level, Vec3) -> Vec3
    private static Method logicalPose, boundingBox;
    private static Method posT, posTInv, normT;
    private static Method bbMinX, bbMinY, bbMinZ, bbMaxX, bbMaxY, bbMaxZ;
    private static Constructor<?> bbCtor;
    private static Method containerGet, containerGetChunk;

    private SableCompat() {}

    public static boolean available() {
        return ok;
    }

    public static void init() {
        try {
            Class<?> comp = Class.forName("dev.ryanhcode.sable.companion.SableCompanion");
            companion = comp.getField("INSTANCE").get(null);
            getContaining = comp.getMethod("getContaining", Level.class, int.class, int.class);
            Class<?> access = Class.forName("dev.ryanhcode.sable.companion.SubLevelAccess");
            logicalPose = access.getMethod("logicalPose");
            boundingBox = access.getMethod("boundingBox");
            Class<?> pose = Class.forName("dev.ryanhcode.sable.companion.math.Pose3dc");
            posT = pose.getMethod("transformPosition", Vec3.class);
            posTInv = pose.getMethod("transformPositionInverse", Vec3.class);
            normT = pose.getMethod("transformNormal", Vec3.class);
            Class<?> bbc = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3dc");
            bbMinX = bbc.getMethod("minX");
            bbMinY = bbc.getMethod("minY");
            bbMinZ = bbc.getMethod("minZ");
            bbMaxX = bbc.getMethod("maxX");
            bbMaxY = bbc.getMethod("maxY");
            bbMaxZ = bbc.getMethod("maxZ");
            Class<?> bb = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3d");
            for (Constructor<?> c : bb.getConstructors()) {
                Class<?>[] p = c.getParameterTypes();
                if (p.length == 6 && p[0] == double.class) bbCtor = c;
            }
            getAllIntersecting = comp.getMethod("getAllIntersecting", Level.class, bbc);
            try {
                getVelocity = comp.getMethod("getVelocity", Level.class, Vec3.class);
            } catch (NoSuchMethodException ignored) {
                getVelocity = null;
            }
            try {
                Class<?> cont = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                containerGet = cont.getMethod("getContainer", Level.class);
                containerGetChunk = cont.getMethod("getChunk", ChunkPos.class);
            } catch (Throwable t) {
                containerGet = null;
            }
            ok = bbCtor != null;
            if (ok) {
                RfWorld.registerProvider(SableCompat::collect);
                CreateRF.LOGGER.info("Sable detected: RF now reflects off and is absorbed by sub-levels (Create Aeronautics ships)");
            }
        } catch (Throwable t) {
            ok = false;
            CreateRF.LOGGER.warn("Sable present but its companion API could not be bound: {}", t.toString());
        }
    }

    @Nullable
    private static Object subAt(Level level, Vec3 pos) {
        try {
            return getContaining.invoke(companion, level, ((int) Math.floor(pos.x)) >> 4, ((int) Math.floor(pos.z)) >> 4);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    public static Vec3 toWorld(Level level, Vec3 pos) {
        Object sub = subAt(level, pos);
        if (sub == null) return null;
        try {
            return (Vec3) posT.invoke(logicalPose.invoke(sub), pos);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    public static Vec3 dirToWorld(Level level, Vec3 pos, Vec3 dir) {
        Object sub = subAt(level, pos);
        if (sub == null) return null;
        try {
            return ((Vec3) normT.invoke(logicalPose.invoke(sub), dir)).normalize();
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    public static Vec3 velocity(Level level, Vec3 pos) {
        if (getVelocity == null) return null;
        try {
            return (Vec3) getVelocity.invoke(companion, level, pos);
        } catch (Throwable t) {
            return null;
        }
    }

    // ---- frames -------------------------------------------------------------------------------------------------

    private static void collect(Level level, AABB region, List<RfWorld.Frame> out) {
        try {
            Object bb = bbCtor.newInstance(region.minX, region.minY, region.minZ, region.maxX, region.maxY, region.maxZ);
            Iterable<?> subs = (Iterable<?>) getAllIntersecting.invoke(companion, level, bb);
            for (Object sub : subs) out.add(new SubFrame(level, sub));
        } catch (Throwable t) {
            // ignore: the API shape differs, features degrade gracefully
        }
    }

    private static final class SubFrame implements RfWorld.Frame {
        private final Level level;
        private final Object sub;
        private final Object pose;
        private final AABB bounds;
        private final Object container;
        private LevelChunk chunk;
        private int cx = Integer.MIN_VALUE, cz = Integer.MIN_VALUE;

        SubFrame(Level level, Object sub) throws Exception {
            this.level = level;
            this.sub = sub;
            this.pose = logicalPose.invoke(sub);
            Object bb = boundingBox.invoke(sub);
            this.bounds = new AABB((double) bbMinX.invoke(bb), (double) bbMinY.invoke(bb), (double) bbMinZ.invoke(bb),
                    (double) bbMaxX.invoke(bb), (double) bbMaxY.invoke(bb), (double) bbMaxZ.invoke(bb));
            this.container = containerGet != null ? containerGet.invoke(null, level) : null;
        }

        @Override public AABB bounds() { return bounds; }

        @Override public Vec3 toLocal(Vec3 world) {
            try { return (Vec3) posTInv.invoke(pose, world); } catch (Throwable t) { return world; }
        }

        @Override public Vec3 toWorld(Vec3 local) {
            try { return (Vec3) posT.invoke(pose, local); } catch (Throwable t) { return local; }
        }

        @Override public Vec3 normalToWorld(Vec3 n) {
            try { return (Vec3) normT.invoke(pose, n); } catch (Throwable t) { return n; }
        }

        @Override public BlockState state(int x, int y, int z) {
            try {
                int ccx = x >> 4, ccz = z >> 4;
                if (ccx != cx || ccz != cz) {
                    cx = ccx;
                    cz = ccz;
                    chunk = null;
                    if (container != null) chunk = (LevelChunk) containerGetChunk.invoke(container, new ChunkPos(ccx, ccz));
                    else if (level.hasChunkAt(new BlockPos(x, 0, z))) chunk = level.getChunk(ccx, ccz);
                }
                if (chunk == null) return Blocks.AIR.defaultBlockState();
                return chunk.getBlockState(new BlockPos(x, y, z));
            } catch (Throwable t) {
                return Blocks.AIR.defaultBlockState();
            }
        }

        @Override public String name() {
            return "ship";
        }
    }
}
