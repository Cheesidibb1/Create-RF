package com.createrf.rf;

import com.createrf.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A snapshot of the physical world around an RF path: loaded block columns (never force-loads chunks),
 * moving block frames (Sable sub-levels, Create contraptions) and entities, with the ray tools the
 * propagation and radar code need.
 */
public final class RfWorld {

    /** A rigid block structure in its own coordinate system (Sable sub-level, Create contraption). */
    public interface Frame {
        AABB bounds();
        Vec3 toLocal(Vec3 world);
        Vec3 toWorld(Vec3 local);
        Vec3 normalToWorld(Vec3 localNormal);
        BlockState state(int x, int y, int z);
        String name();
    }

    public interface FrameProvider {
        void collect(Level level, AABB region, List<Frame> out);
    }

    private static final List<FrameProvider> PROVIDERS = new CopyOnWriteArrayList<>();

    public static void registerProvider(FrameProvider p) {
        PROVIDERS.add(p);
    }

    /** Radar / reflection hit. */
    public record Hit(Vec3 point, Vec3 normal, double dist, RfMaterial mat, double fill, String what, @Nullable Object source, @Nullable String block) {}

    @FunctionalInterface
    public interface Cell {
        /** Return false to stop marching. {@code face}: -1 start cell, else direction index entered through. */
        boolean visit(int x, int y, int z, double t0, double t1, int face);
    }

    public final Level level;
    public final double hz;
    public final double mpb;
    public final List<Frame> frames = new ArrayList<>();
    public final List<Entity> entities = new ArrayList<>();

    private LevelChunk chunk;
    private int cx = Integer.MIN_VALUE, cz = Integer.MIN_VALUE;
    private final BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();

    public RfWorld(Level level, double hz, AABB region) {
        this.level = level;
        this.hz = hz;
        this.mpb = WorldScale.metersPerBlock();
        if (Config.FRAME_INTERACTION.get()) {
            for (FrameProvider p : PROVIDERS) {
                try {
                    p.collect(level, region, frames);
                } catch (Throwable t) {
                    // a compat provider must never break propagation
                }
            }
        }
        if (Config.ENTITY_INTERACTION.get()) {
            List<Entity> list = level.getEntities((Entity) null, region, e -> materialOf(e) != null);
            for (int i = 0; i < Math.min(list.size(), 256); i++) entities.add(list.get(i));
        }
    }

    // ---- block sampling ---------------------------------------------------------------------------------------

    public BlockState state(int x, int y, int z) {
        if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) return Blocks.AIR.defaultBlockState();
        int ccx = x >> 4, ccz = z >> 4;
        if (ccx != cx || ccz != cz) {
            chunk = level.getChunkSource().getChunkNow(ccx, ccz);
            cx = ccx;
            cz = ccz;
        }
        if (chunk == null) return Blocks.AIR.defaultBlockState();
        return chunk.getBlockState(mp.set(x, y, z));
    }

    public boolean loaded(int x, int z) {
        state(x, level.getMinBuildHeight(), z);
        return chunk != null;
    }

    /** Material for a world cell, resolving ocean water to sea water. */
    public RfMaterial worldMaterial(int x, int y, int z, RfMaterials.Info info) {
        if (info.water() && chunk != null) {
            try {
                if (chunk.getNoiseBiome(x >> 2, y >> 2, z >> 2).is(BiomeTags.IS_OCEAN)) return RfMaterial.SEA_WATER;
            } catch (Throwable ignored) {
                // biome lookup unavailable on this thread/chunk
            }
        }
        return info.material();
    }

    /** True when the block is a bulk occluder that terrain-style diffraction should consider. */
    public boolean isBulk(BlockState s) {
        if (s.isAir() || !s.canOcclude()) return false;
        RfMaterials.Info i = RfMaterials.info(s);
        return i.fill() >= 0.6;
    }

    // ---- marching ---------------------------------------------------------------------------------------------

    public static void march(Vec3 a, Vec3 b, Cell visitor) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        int x = (int) Math.floor(a.x), y = (int) Math.floor(a.y), z = (int) Math.floor(a.z);
        int ex = (int) Math.floor(b.x), ey = (int) Math.floor(b.y), ez = (int) Math.floor(b.z);
        int sx = dx > 0 ? 1 : dx < 0 ? -1 : 0, sy = dy > 0 ? 1 : dy < 0 ? -1 : 0, sz = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        double inf = Double.POSITIVE_INFINITY;
        double tdx = sx != 0 ? Math.abs(1.0 / dx) : inf, tdy = sy != 0 ? Math.abs(1.0 / dy) : inf, tdz = sz != 0 ? Math.abs(1.0 / dz) : inf;
        double tmx = sx > 0 ? (x + 1 - a.x) / dx : sx < 0 ? (a.x - x) / -dx : inf;
        double tmy = sy > 0 ? (y + 1 - a.y) / dy : sy < 0 ? (a.y - y) / -dy : inf;
        double tmz = sz > 0 ? (z + 1 - a.z) / dz : sz < 0 ? (a.z - z) / -dz : inf;
        int guard = Math.abs(ex - x) + Math.abs(ey - y) + Math.abs(ez - z) + 8;
        double t = 0;
        int face = -1;
        while (guard-- > 0) {
            double tn = Math.min(Math.min(tmx, tmy), Math.min(tmz, 1.0));
            if (!visitor.visit(x, y, z, t, tn, face)) return;
            if (tn >= 1.0) return;
            t = tn;
            if (tmx <= tmy && tmx <= tmz) { x += sx; tmx += tdx; face = sx > 0 ? 4 : 5; }
            else if (tmy <= tmz) { y += sy; tmy += tdy; face = sy > 0 ? 0 : 1; }
            else { z += sz; tmz += tdz; face = sz > 0 ? 2 : 3; }
        }
    }

    /** Outward normal of a cell face entered with the given face code (see {@link Cell}). */
    private static Vec3 faceNormal(int face) {
        // entered while stepping +y (0) => entered through the -y face => normal (0,-1,0)
        return switch (face) {
            case 0 -> new Vec3(0, -1, 0);
            case 1 -> new Vec3(0, 1, 0);
            case 2 -> new Vec3(0, 0, -1);
            case 3 -> new Vec3(0, 0, 1);
            case 4 -> new Vec3(-1, 0, 0);
            case 5 -> new Vec3(1, 0, 0);
            default -> new Vec3(0, 1, 0);
        };
    }

    // ---- attenuation ------------------------------------------------------------------------------------------

    private double cellLossDb(RfMaterial m, double fill, double chordMetres) {
        if (chordMetres <= 0 || fill <= 0) return 0;
        double solid = m.attenuationDbPerMetre(hz) * chordMetres * Math.min(1.0, fill);
        if (m.isConductor() && fill < 0.95) {
            double lam = Rf.wavelength(hz);
            double aperture = Math.max(0.05, 1.0 - Math.sqrt(fill));
            double mesh = Math.max(0, 20 * Math.log10(lam / (2 * aperture)));
            return Math.min(Math.min(solid, mesh), 120.0);
        }
        return Math.min(solid, 150.0);
    }

    /** Total attenuation (dB) of the straight segment through blocks, frames and entities. Endpoint cells are free. */
    public double attenuationDb(Vec3 a, Vec3 b) {
        double[] p = attenuationParts(a, b);
        return Math.min(p[0] + p[1] + p[2], 400);
    }

    /** {terrain/blocks, frames, entities} attenuation in dB. */
    public double[] attenuationParts(Vec3 a, Vec3 b) {
        double lenBlocks = a.distanceTo(b);
        if (lenBlocks < 1e-6) return new double[3];
        double[] parts = new double[3];
        double[] total = {0};
        march(a, b, (x, y, z, t0, t1, face) -> {
            if (t0 <= 0 || t1 >= 1.0) return true; // endpoints sit in their own housing
            BlockState s = state(x, y, z);
            RfMaterials.Info in = RfMaterials.info(s);
            if (in.air()) return true;
            total[0] += cellLossDb(worldMaterial(x, y, z, in), in.fill(), (t1 - t0) * lenBlocks);
            return total[0] < 400;
        });
        parts[0] = total[0];
        total[0] = 0;
        for (Frame f : frames) {
            if (!f.bounds().inflate(1).clip(a, b).isPresent() && !f.bounds().contains(a) && !f.bounds().contains(b)) continue;
            Vec3 la = f.toLocal(a), lb = f.toLocal(b);
            double[] ft = {0};
            march(la, lb, (x, y, z, t0, t1, face) -> {
                BlockState s = f.state(x, y, z);
                RfMaterials.Info in = RfMaterials.info(s);
                if (in.air()) return true;
                ft[0] += cellLossDb(in.material(), in.fill(), (t1 - t0) * lenBlocks);
                return ft[0] < 400;
            });
            total[0] += ft[0];
        }
        parts[1] = total[0];
        total[0] = 0;
        for (Entity e : entities) {
            RfMaterial m = materialOf(e);
            if (m == null) continue;
            AABB box = e.getBoundingBox();
            if (box.contains(a) || box.contains(b)) continue;
            double chord = chord(box, a, b);
            if (chord > 0) total[0] += cellLossDb(m, entityFill(e), chord);
        }
        parts[2] = total[0];
        return parts;
    }

    /** Length (blocks) of the segment a-b inside the box. */
    public static double chord(AABB box, Vec3 a, Vec3 b) {
        double tmin = 0, tmax = 1;
        double[] o = {a.x, a.y, a.z}, d = {b.x - a.x, b.y - a.y, b.z - a.z};
        double[] lo = {box.minX, box.minY, box.minZ}, hi = {box.maxX, box.maxY, box.maxZ};
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < lo[i] || o[i] > hi[i]) return 0;
            } else {
                double t1 = (lo[i] - o[i]) / d[i], t2 = (hi[i] - o[i]) / d[i];
                if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
                tmin = Math.max(tmin, t1);
                tmax = Math.min(tmax, t2);
                if (tmin > tmax) return 0;
            }
        }
        return (tmax - tmin) * a.distanceTo(b);
    }

    // ---- entities ---------------------------------------------------------------------------------------------

    @Nullable
    public static RfMaterial materialOf(Entity e) {
        if (e.isSpectator() || e.isRemoved()) return null;
        if (e instanceof IronGolem || e instanceof AbstractMinecart) return RfMaterial.METAL;
        if (e instanceof Boat) return RfMaterial.WOOD;
        if (e instanceof ArmorStand) return null;
        String n = e.getClass().getSimpleName();
        if (n.contains("ContraptionEntity") || n.contains("ControlledContraption")) return com.createrf.compat.CreateCompat.available() ? null : RfMaterial.METAL;
        if (e instanceof LivingEntity) return RfMaterial.TISSUE;
        return null;
    }

    public static double entityFill(Entity e) {
        if (e instanceof IronGolem) return 0.85;
        if (e instanceof AbstractMinecart) return 0.35;
        String n = e.getClass().getSimpleName();
        if (n.contains("Contraption")) return 0.3;
        return 1.0;
    }

    // ---- ray casting ------------------------------------------------------------------------------------------

    /** First reflective surface along the ray, among blocks, frames and entities. */
    @Nullable
    public Hit raycast(Vec3 from, Vec3 dir, double maxBlocks) {
        Vec3 to = from.add(dir.scale(maxBlocks));
        Hit[] best = {null};
        march(from, to, (x, y, z, t0, t1, face) -> {
            if (face < 0) return true;
            BlockState s = state(x, y, z);
            RfMaterials.Info in = RfMaterials.info(s);
            if (in.air() || in.fill() < 0.5) return true;
            double d = t0 * maxBlocks;
            best[0] = new Hit(from.add(dir.scale(d)), faceNormal(face), d, worldMaterial(x, y, z, in), in.fill(), "block", null, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
            return false;
        });
        for (Frame f : frames) {
            if (!f.bounds().inflate(1).clip(from, to).isPresent() && !f.bounds().contains(from)) continue;
            Vec3 la = f.toLocal(from), lb = f.toLocal(to);
            march(la, lb, (x, y, z, t0, t1, face) -> {
                if (face < 0) return true;
                RfMaterials.Info in = RfMaterials.info(f.state(x, y, z));
                if (in.air() || in.fill() < 0.5) return true;
                double d = t0 * maxBlocks;
                if (best[0] == null || d < best[0].dist()) {
                    best[0] = new Hit(from.add(dir.scale(d)), f.normalToWorld(faceNormal(face)).normalize(), d,
                            in.material(), in.fill(), f.name(), f,
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(f.state(x, y, z).getBlock()).toString());
                }
                return false;
            });
        }
        for (Entity e : entities) {
            RfMaterial m = materialOf(e);
            if (m == null) continue;
            AABB box = e.getBoundingBox();
            var clip = box.clip(from, to);
            if (clip.isPresent()) {
                Vec3 p = clip.get();
                double d = p.distanceTo(from);
                if (d < 1e-3) continue;
                if (best[0] == null || d < best[0].dist()) {
                    best[0] = new Hit(p, entityNormal(box, p), d, m, entityFill(e), e.getName().getString(), e, null);
                }
            }
        }
        return best[0];
    }

    private static Vec3 entityNormal(AABB b, Vec3 p) {
        double e = 1e-3;
        if (Math.abs(p.x - b.minX) < e) return new Vec3(-1, 0, 0);
        if (Math.abs(p.x - b.maxX) < e) return new Vec3(1, 0, 0);
        if (Math.abs(p.y - b.minY) < e) return new Vec3(0, -1, 0);
        if (Math.abs(p.y - b.maxY) < e) return new Vec3(0, 1, 0);
        if (Math.abs(p.z - b.minZ) < e) return new Vec3(0, 0, -1);
        return new Vec3(0, 0, 1);
    }
}
