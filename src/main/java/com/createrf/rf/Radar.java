package com.createrf.rf;

import com.createrf.Config;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Monostatic pulse radar built on the same world model as communication links. Echoes come from real
 * reflectors: terrain, blocks, Sable sub-levels and Create contraptions (ray-sampled against their actual
 * block faces), entities (frequency dependent radar cross-section, Rayleigh below the wavelength), and
 * weather (volume backscatter from rain and cloud water). Detection uses the radar equation with two-way
 * absorption.
 */
public final class Radar {
    public enum Kind { TERRAIN, STRUCTURE, ENTITY, WEATHER }

    public record Echo(Kind kind, String name, double rangeM, double bearingDeg, double elevationDeg,
                       double rcsDbsm, double snrDb, Vec3 pos) {}

    /** A resolved block or structure (Sable sub-level / Create contraption) seen by the radar. */
    public record Detection(String type, String block, String structure, double rangeM, double bearingDeg,
                            double elevationDeg, double snrDb, int hits, Vec3 pos) {}

    private Radar() {}

    /**
     * Resolution scan: a fine grid of rays across the beam, each reported per block (id, position) and per
     * structure, with its own radar-equation SNR. A narrow beam resolves individual blocks, a wide one smears.
     */
    public static List<Detection> detect(ServerLevel level, Vec3 origin, double hz, double watts, double gainDb,
                                         double beamwidthDeg, Vec3 axisIn, double maxRangeBlocks) {
        double mpb = WorldScale.metersPerBlock();
        double lam = Rf.wavelength(hz);
        double bw = Math.toRadians(Mth.clamp(beamwidthDeg, 0.1, 40.0));
        Vec3 axis = axisIn.normalize();
        double noise = Propagation.noiseDbm(level, hz, 1e6);
        double constDb = Rf.wattsToDbm(watts) + 2 * gainDb + 20 * Math.log10(lam) - 30 * Math.log10(4 * Math.PI);
        Vec3 end = origin.add(axis.scale(maxRangeBlocks));
        RfWorld w = new RfWorld(level, hz, new AABB(origin, end).inflate(maxRangeBlocks * Math.tan(Math.min(bw, 0.7)) + 6));
        Vec3 right = axis.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 upv = right.cross(axis).normalize();
        final int k = 25;
        Map<Object, Detection> found = new HashMap<>();
        Map<Object, Integer> counts = new HashMap<>();
        List<Vec3> dirs = new ArrayList<>();
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                double ox = (i - (k - 1) / 2.0) * bw / (k - 1), oy = (j - (k - 1) / 2.0) * bw / (k - 1);
                if (Math.hypot(ox, oy) > bw / 2 + 1e-9) continue;
                dirs.add(axis.add(right.scale(ox)).add(upv.scale(oy)).normalize());
            }
        }
        // a small target (one block) can slip between grid rays, so also aim straight at every moving structure
        // and entity near the beam: centre and corners of its bounds, kept only if inside the beam cone
        double cosHalf = Math.cos(bw / 2);
        List<AABB> boxes = new ArrayList<>();
        for (RfWorld.Frame f : w.frames) boxes.add(f.bounds());
        for (net.minecraft.world.entity.Entity e : w.entities) boxes.add(e.getBoundingBox());
        for (AABB b : boxes) {
            for (int c = 0; c < 9; c++) {
                Vec3 t = c == 8 ? b.getCenter() : new Vec3((c & 1) == 0 ? b.minX : b.maxX, (c & 2) == 0 ? b.minY : b.maxY, (c & 4) == 0 ? b.minZ : b.maxZ);
                Vec3 v = t.subtract(origin);
                if (v.lengthSqr() < 1e-6) continue;
                Vec3 dd = v.normalize();
                if (dd.dot(axis) >= cosHalf) dirs.add(dd);
            }
        }
        {
            for (Vec3 d : dirs) {
                RfWorld.Hit h = w.raycast(origin, d, maxRangeBlocks);
                if (h == null) continue;
                boolean ent = h.source() instanceof Entity;
                double r = Math.max(h.dist() * mpb, 1.0);
                double cosI = Math.max(0.05, -d.dot(h.normal()));
                double gamma = h.mat().reflection(hz, Math.asin(Mth.clamp(cosI, 0, 1)), true).abs();
                double area = mpb * mpb;
                // flat-plate return of one block face, limited to a modest multiple of its optical cross-section
                double sigma = Math.min(4 * Math.PI * area * area / (lam * lam), area * 400) * gamma * gamma * h.fill() * (Math.pow(cosI, 4) + 0.03);
                if (sigma <= 0) continue;
                double atten = w.attenuationDb(origin, h.point().subtract(d.scale(0.6))) + Propagation.atmosphereDb(level, hz, origin, h.point(), r);
                double snr = constDb + 10 * Math.log10(sigma) - 40 * Math.log10(r) - 2 * atten - noise;
                if (snr < 5) continue;
                Vec3 p = h.point().add(d.scale(0.01));
                Vec3 rel = h.point().subtract(origin);
                double brg = (Math.toDegrees(Math.atan2(rel.x, -rel.z)) + 360) % 360;
                double elev = Math.toDegrees(Math.asin(Mth.clamp(rel.y / Math.max(rel.length(), 1e-6), -1, 1)));
                boolean frame = h.source() instanceof RfWorld.Frame;
                Object key = ent ? h.source() : frame ? h.source() : (Object) List.of(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
                counts.merge(key, 1, Integer::sum);
                Detection old = found.get(key);
                if (old == null || r < old.rangeM()) {
                    if (ent) {
                        found.put(key, new Detection("ENTITY", h.what(), null, r, brg, elev, snr, 1, h.point()));
                    } else if (frame) {
                        RfWorld.Frame f = (RfWorld.Frame) h.source();
                        found.put(key, new Detection("STRUCTURE", h.block(), f.name(), r, brg, elev, snr, 1, f.toWorld(f.bounds().getCenter())));
                    } else {
                        found.put(key, new Detection("BLOCK", h.block(), null, r, brg, elev, snr, 1, h.point()));
                    }
                }
            }
        }
        List<Detection> out = new ArrayList<>();
        for (Map.Entry<Object, Detection> e : found.entrySet()) {
            Detection d = e.getValue();
            out.add(new Detection(d.type(), d.block(), d.structure(), d.rangeM(), d.bearingDeg(), d.elevationDeg(), d.snrDb(), counts.get(e.getKey()), d.pos()));
        }
        out.sort(Comparator.comparingDouble(Detection::rangeM));
        return out.size() > 64 ? out.subList(0, 64) : out;
    }

    public static double gainLinear(double dishM, double hz) {
        double lam = Rf.wavelength(hz);
        return 0.55 * Math.pow(Math.PI * dishM / lam, 2);
    }

    public static double beamwidthDeg(double dishM, double hz) {
        return Mth.clamp(70.0 * Rf.wavelength(hz) / dishM, 0.5, 40.0);
    }

    public static Vec3 direction(double azimuthDeg, double elevationDeg) {
        double az = Math.toRadians(azimuthDeg), el = Math.toRadians(elevationDeg);
        return new Vec3(Math.sin(az) * Math.cos(el), Math.sin(el), -Math.cos(az) * Math.cos(el));
    }

    private static final class Acc {
        double sigma;
        double minRange = Double.MAX_VALUE;
        Vec3 pos;
        String name;
        Kind kind;
        double cap = Double.MAX_VALUE;
        double atten;
        int hits;
    }

    /** One pulse at the given azimuth. */
    public static List<Echo> pulse(ServerLevel level, Vec3 origin, double hz, double watts, double gainDb,
                                   double beamwidthDeg, Vec3 axisIn, double maxRangeBlocks) {
        double mpb = WorldScale.metersPerBlock();
        double lam = Rf.wavelength(hz);
        double gDb = gainDb;
        double bw = Math.toRadians(Mth.clamp(beamwidthDeg, 0.5, 40.0));
        Vec3 axis = axisIn.normalize();
        double azimuthDeg = (Math.toDegrees(Math.atan2(axis.x, -axis.z)) + 360) % 360;
        double tiltDeg = Math.toDegrees(Math.asin(Mth.clamp(axis.y, -1, 1)));
        double ptDbm = Rf.wattsToDbm(watts);
        double noise = Propagation.noiseDbm(level, hz, 1e6);
        double constDb = ptDbm + 2 * gDb + 20 * Math.log10(lam) - 30 * Math.log10(4 * Math.PI);

        Vec3 end = origin.add(axis.scale(maxRangeBlocks));
        double spread = maxRangeBlocks * Math.tan(Math.min(bw, 0.7)) + 6;
        RfWorld w = new RfWorld(level, hz, new AABB(origin, end).inflate(spread));

        final int k = 3;
        double step = bw / k;
        Map<Object, Acc> accs = new HashMap<>();
        Vec3 up = new Vec3(0, 1, 0);
        Vec3 right = axis.cross(up);
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 upv = right.cross(axis).normalize();
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                double ox = (i - (k - 1) / 2.0) * step, oy = (j - (k - 1) / 2.0) * step;
                Vec3 d = axis.add(right.scale(ox)).add(upv.scale(oy)).normalize();
                RfWorld.Hit h = w.raycast(origin, d, maxRangeBlocks);
                if (h == null) continue;
                double r = Math.max(h.dist() * mpb, 1.0);
                double cosI = Math.max(0.05, -d.dot(h.normal()));
                double graze = Math.asin(Mth.clamp(cosI, 0, 1));
                double gamma = h.mat().reflection(hz, graze, true).abs();
                double cell = Math.pow(r * step, 2);
                double sigma = cell * gamma * gamma * h.fill() * (Math.pow(cosI, 4) + 0.03);
                Object key;
                Kind kind;
                String name;
                double cap = Double.MAX_VALUE;
                if (h.source() instanceof Entity e) {
                    key = e;
                    kind = Kind.ENTITY;
                    name = h.what();
                    AABB b = e.getBoundingBox();
                    double area = Math.max(b.getXsize() * b.getYsize(), b.getZsize() * b.getYsize());
                    cap = area * gamma * gamma * h.fill();
                    double ka = 2 * Math.PI * Math.sqrt(area) / lam;
                    if (ka < 1) cap *= Math.pow(ka, 4); // Rayleigh regime: tiny targets vanish at long wavelengths
                    sigma = Math.min(sigma, cap);
                } else if (h.source() instanceof RfWorld.Frame f) {
                    key = f;
                    kind = Kind.STRUCTURE;
                    name = h.what();
                    AABB b = f.bounds();
                    cap = Math.max(b.getXsize() * b.getYsize(), b.getZsize() * b.getYsize()) * 0.6;
                } else {
                    key = (int) (r / Math.max(8.0, maxRangeBlocks * mpb * 0.02));
                    kind = Kind.TERRAIN;
                    name = h.mat().name();
                }
                Acc a = accs.computeIfAbsent(key, x -> new Acc());
                a.kind = kind;
                a.name = name;
                a.cap = cap;
                a.sigma += sigma;
                a.hits++;
                if (r < a.minRange) {
                    a.minRange = r;
                    a.pos = h.point();
                    a.atten = w.attenuationDb(origin, h.point().subtract(d.scale(0.6)))
                            + Propagation.atmosphereDb(level, hz, origin, h.point(), r);
                }
            }
        }
        List<Echo> out = new ArrayList<>();
        for (Acc a : accs.values()) {
            double sigma = Math.min(a.sigma, a.cap);
            if (sigma <= 0) continue;
            double pr = constDb + 10 * Math.log10(sigma) - 40 * Math.log10(a.minRange) - 2 * a.atten;
            double snr = pr - noise;
            if (snr < 5) continue;
            out.add(new Echo(a.kind, a.name, a.minRange, azimuthDeg, tiltDeg + Math.toDegrees(Math.asin(Mth.clamp((a.pos.y - origin.y) / Math.max(origin.distanceTo(a.pos), 1e-6), -1, 1))),
                    Rf.toDb(sigma), snr, a.pos));
        }
        if (hz >= 0.9e9) weather(level, origin, axis, hz, bw, mpb, maxRangeBlocks, constDb, noise, azimuthDeg, tiltDeg, lam, out);
        out.sort(Comparator.comparingDouble(Echo::rangeM));
        return out.size() > 24 ? out.subList(0, 24) : out;
    }

    private static void weather(ServerLevel level, Vec3 origin, Vec3 axis, double hz, double bw, double mpb,
                                double maxRangeBlocks, double constDb, double noise, double az, double tilt, double lam,
                                List<Echo> out) {
        int gates = 24;
        double gate = maxRangeBlocks / gates;
        double k4 = Math.pow(Math.PI, 5) * 0.93 * 1e-18 / Math.pow(lam, 4);
        for (int g = 1; g <= gates; g++) {
            double d = (g - 0.5) * gate;
            Vec3 p = origin.add(axis.scale(d));
            double rr = Atmosphere.rainRate(level, p.x, p.y, p.z);
            double lwc = Atmosphere.cloudLwc(level, p.x, p.y, p.z);
            if (rr <= 0 && lwc <= 0) continue;
            double z = 200.0 * Math.pow(rr, 1.6) + 0.048 * lwc * lwc;
            double eta = k4 * z;
            double r = Math.max(d * mpb, 1.0);
            double vol = Math.PI * Math.pow(r * bw / 2, 2) * gate * mpb;
            double sigma = eta * vol;
            if (sigma <= 0) continue;
            double atten = Propagation.atmosphereDb(level, hz, origin, p, r);
            double pr = constDb + 10 * Math.log10(sigma) - 40 * Math.log10(r) - 2 * atten;
            double snr = pr - noise;
            if (snr >= 5) out.add(new Echo(Kind.WEATHER, rr > 0 ? "rain" : "cloud", r, az, tilt, Rf.toDb(sigma), snr, p));
        }
    }

    public static int maxRange() {
        return Config.RADAR_MAX_RANGE_BLOCKS.get();
    }
}
