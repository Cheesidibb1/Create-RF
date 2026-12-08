package com.createrf.rf;

import com.createrf.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The propagation engine. A link is evaluated in up to four physical modes and the strongest wins:
 * <ul>
 *   <li>SPACE   - direct path: free-space loss, material absorption, knife-edge diffraction over terrain,
 *                 earth bulge, gas/rain/cloud attenuation and coherent multipath from specular reflectors.</li>
 *   <li>GROUND  - Norton surface wave over the ground/sea (below 30 MHz).</li>
 *   <li>SKY     - ionospheric hops: critical-frequency / secant law, skip distance and D-layer absorption.</li>
 *   <li>WAVEGUIDE - earth-ionosphere waveguide for ELF to VLF.</li>
 * </ul>
 */
public final class Propagation {
    public record Endpoint(Vec3 pos, AntennaSpec ant) {}

    private Propagation() {}

    // ---- noise ------------------------------------------------------------------------------------------------

    public static double noiseDbm(Level level, double hz, double bwHz) {
        double nf = Math.max(Band.externalNoiseDb(hz), Config.RX_NOISE_FIGURE_DB.get());
        if (hz < 30e6) {
            double night = 1.0 - Atmosphere.daylight(level);
            nf += 6.0 * night;
            if (level.isThundering()) nf += 15.0;
            else if (level.isRaining()) nf += 5.0;
        }
        return Rf.THERMAL_DBM_HZ + 10 * Math.log10(bwHz) + nf;
    }

    // ---- main entry --------------------------------------------------------------------------------------------

    public static LinkResult link(Level level, double hz, double txWatts, Mode mode, Endpoint tx, Endpoint rx) {
        LinkResult best = null;
        double dBlocks = tx.pos.distanceTo(rx.pos);
        List<LinkResult> cands = new ArrayList<>(4);
        if (dBlocks <= Config.MAX_PATH_BLOCKS.get()) cands.add(space(level, hz, txWatts, tx, rx));
        if (hz <= 30e6) cands.add(ground(level, hz, txWatts, tx, rx));
        if (hz >= 0.3e6 && hz <= 60e6) {
            LinkResult s = sky(level, hz, txWatts, tx, rx);
            if (s != null) cands.add(s);
        }
        if (hz <= 60e3) cands.add(waveguide(level, hz, txWatts, tx, rx));
        for (LinkResult r : cands) {
            if (best == null || r.rxDbm > best.rxDbm) best = r;
        }
        if (best == null) {
            best = new LinkResult();
            best.hz = hz;
            best.distanceM = dBlocks * WorldScale.metersPerBlock();
            best.notes.add("out of simulated range");
        }
        best.noiseDbm = noiseDbm(level, hz, Math.max(mode.bandwidthHz, 1.0));
        best.snrDb = best.rxDbm - best.noiseDbm;
        return best;
    }

    private static LinkResult base(double hz, double txWatts, double distanceM, LinkResult.PathMode pm) {
        LinkResult r = new LinkResult();
        r.hz = hz;
        r.mode = pm;
        r.distanceM = distanceM;
        r.txDbm = Rf.wattsToDbm(txWatts);
        return r;
    }

    private static void finish(LinkResult r) {
        r.rxDbm = r.txDbm + r.txGainDb + r.rxGainDb - r.lossDb();
    }

    // ---- SPACE wave -------------------------------------------------------------------------------------------

    static LinkResult space(Level level, double hz, double txWatts, Endpoint tx, Endpoint rx) {
        double mpb = WorldScale.metersPerBlock();
        Vec3 a = tx.pos, b = rx.pos;
        double dBlocks = a.distanceTo(b);
        double dM = Math.max(dBlocks * mpb, 0.5);
        LinkResult r = base(hz, txWatts, dM, LinkResult.PathMode.SPACE);
        Vec3 dir = dBlocks < 1e-6 ? new Vec3(1, 0, 0) : b.subtract(a).scale(1.0 / dBlocks);
        r.txGainDb = tx.ant.gainDbi(dir, hz);
        r.rxGainDb = rx.ant.gainDbi(dir.scale(-1), hz);
        r.fsplDb = Rf.fspl(dM, hz);

        RfWorld w = new RfWorld(level, hz, new AABB(a, b).inflate(3));
        double[] parts = w.attenuationParts(a, b);
        double diff = diffractionLossDb(w, level, hz, a, b, dM, mpb);
        double terrain = Math.min(parts[0], diff);
        r.obstructionDb = Math.min(terrain + parts[1] + parts[2], 300);
        if (diff < parts[0] && diff > 3) r.notes.add(String.format("diffraction over terrain: %.1f dB", diff));
        if (parts[1] > 1) r.notes.add(String.format("moving structures absorb %.1f dB", parts[1]));
        if (parts[2] > 1) r.notes.add(String.format("entities absorb %.1f dB", parts[2]));
        r.atmosphereDb = atmosphereDb(level, hz, a, b, dM);

        double directLoss = r.lossDb();
        if (Config.MULTIPATH.get() && dBlocks > 1.5) {
            multipath(w, level, hz, tx, rx, a, b, dir, dM, mpb, r, directLoss);
        }
        finish(r);
        return r;
    }

    /**
     * The dominant knife edge on a path: where it sits, its Fresnel-Kirchhoff parameter v and the loss it causes.
     * {@code pos} is the point on the straight tx-rx line closest to the obstruction (in world blocks).
     */
    public record Edge(Vec3 pos, double v, double lossDb, double fresnelRadiusM) {}

    /** ITU-R P.526 knife-edge loss approximation for Fresnel-Kirchhoff parameter v, in dB (0 below v = -0.78). */
    public static double knifeEdgeLossDb(double v) {
        if (v <= -0.78) return 0;
        double t = v - 0.1;
        return Mth.clamp(6.9 + 20 * Math.log10(Math.sqrt(t * t + 1) + t), 0, 80);
    }

    /** Bullington-style single knife-edge diffraction loss over the dominant terrain obstruction. */
    static double diffractionLossDb(RfWorld w, Level level, double hz, Vec3 a, Vec3 b, double dM, double mpb) {
        Edge e = diffractionEdge(w, level, hz, a, b, dM, mpb);
        return e == null ? 0 : e.lossDb();
    }

    /** Finds the dominant knife edge, or null if the first Fresnel-ish clearance is fine (v <= -0.78). */
    public static Edge diffractionEdge(RfWorld w, Level level, double hz, Vec3 a, Vec3 b, double dM, double mpb) {
        double dBlocks = a.distanceTo(b);
        if (dBlocks < 3) return null;
        double lam = Rf.wavelength(hz);
        int n = (int) Mth.clamp(Math.ceil(dBlocks), 3, 2048);
        boolean curve = WorldScale.curvature();
        double maxV = Double.NEGATIVE_INFINITY;
        double bestS = 0.5;
        for (int i = 1; i < n; i++) {
            double s = i / (double) n;
            Vec3 p = a.add(b.subtract(a).scale(s));
            double d1 = s * dM, d2 = (1 - s) * dM;
            int ix = Mth.floor(p.x), iy = Mth.floor(p.y), iz = Mth.floor(p.z);
            if (!w.loaded(ix, iz)) continue;
            double r1 = Math.sqrt(lam * d1 * d2 / dM);
            double bulge = curve ? d1 * d2 / (2 * Rf.K_FACTOR * Rf.EARTH_RADIUS_M) : 0;
            double h;
            BlockState st = w.state(ix, iy, iz);
            if (w.isBulk(st)) {
                int y = iy;
                int lim = iy + 256;
                while (y < lim && w.isBulk(w.state(ix, y, iz))) y++;
                h = (y - p.y) * mpb;
            } else {
                int k = (int) Math.min(64, Math.ceil(r1 / mpb) + 2);
                boolean found = false;
                h = Double.NEGATIVE_INFINITY;
                for (int j = 1; j <= k; j++) {
                    if (w.isBulk(w.state(ix, iy - j, iz))) {
                        h = -(p.y - (iy - j + 1)) * mpb;
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    if (!curve) continue;
                    h = -(p.y - level.getSeaLevel()) * mpb;
                }
            }
            h += bulge;
            double v = h * Math.sqrt(2.0 * dM / (lam * d1 * d2));
            if (v > maxV) {
                maxV = v;
                bestS = s;
            }
        }
        if (maxV <= -0.78) return null;
        double d1 = bestS * dM, d2 = (1 - bestS) * dM;
        return new Edge(a.add(b.subtract(a).scale(bestS)), maxV, knifeEdgeLossDb(maxV), Math.sqrt(lam * d1 * d2 / dM));
    }

    /** Public entry for visualisers: traces the dominant diffraction edge between two points, or null if clear. */
    public static Edge traceEdge(Level level, double hz, Vec3 a, Vec3 b) {
        double mpb = WorldScale.metersPerBlock();
        double dM = Math.max(a.distanceTo(b) * mpb, 0.5);
        RfWorld w = new RfWorld(level, hz, new AABB(a, b).inflate(3));
        return diffractionEdge(w, level, hz, a, b, dM, mpb);
    }

    /** Gas + rain + cloud attenuation along the path in dB. */
    static double atmosphereDb(Level level, double hz, Vec3 a, Vec3 b, double dM) {
        double km = dM / 1000.0;
        double db = Atmosphere.gasDbPerKm(hz) * km;
        if (hz < 1e9) return db;
        double dBlocks = a.distanceTo(b);
        int n = (int) Mth.clamp(Math.ceil(dBlocks / 4.0), 4, 128);
        double seg = km / n;
        for (int i = 0; i < n; i++) {
            Vec3 p = a.add(b.subtract(a).scale((i + 0.5) / n));
            double rr = Atmosphere.rainRate(level, p.x, p.y, p.z);
            if (rr > 0) db += Atmosphere.rainDbPerKm(hz, rr) * seg;
        }
        // clouds: only the part of the path inside the slab
        double base = Config.CLOUD_BASE_Y.get(), top = base + Config.CLOUD_THICKNESS.get();
        double dy = b.y - a.y;
        double t0 = 0, t1 = 1;
        if (Math.abs(dy) < 1e-9) {
            if (a.y < base || a.y > top) return db;
        } else {
            double ta = (base - a.y) / dy, tb = (top - a.y) / dy;
            t0 = Math.max(0, Math.min(ta, tb));
            t1 = Math.min(1, Math.max(ta, tb));
            if (t0 >= t1) return db;
        }
        double slabKm = (t1 - t0) * km;
        int m = (int) Mth.clamp(Math.ceil((t1 - t0) * dBlocks / 2.0), 2, 128);
        double per = slabKm / m;
        for (int i = 0; i < m; i++) {
            double t = t0 + (t1 - t0) * (i + 0.5) / m;
            Vec3 p = a.add(b.subtract(a).scale(t));
            double lwc = Atmosphere.cloudLwc(level, p.x, p.y, p.z);
            if (lwc > 0) db += Atmosphere.cloudDbPerKm(hz, lwc) * per;
        }
        return db;
    }

    // ---- multipath --------------------------------------------------------------------------------------------

    private static final Vec3[] PROBES = {
            new Vec3(0, -1, 0), new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1)
    };

    private static void multipath(RfWorld w, Level level, double hz, Endpoint tx, Endpoint rx, Vec3 a, Vec3 b,
                                  Vec3 dir, double dM, double mpb, LinkResult r, double directLossDb) {
        double lam = Rf.wavelength(hz);
        double k = 2 * Math.PI / lam;
        double gtD = Rf.fromDb(r.txGainDb), grD = Rf.fromDb(r.rxGainDb);
        double ampD = Math.sqrt(gtD * grD) * lam / (4 * Math.PI * dM) * Math.pow(10, -(r.obstructionDb + r.atmosphereDb) / 20.0);
        Cx sum = Cx.polar(ampD, -k * dM);
        Vec3 mid = a.add(b).scale(0.5);
        double span = a.distanceTo(b);
        boolean vertical = tx.ant.radiators.isEmpty() || tx.ant.radiators.get(0).kind() != AntennaSpec.Kind.YAGI;
        int used = 0;
        for (Vec3 probe : PROBES) {
            double reach = Math.min(Math.max(span, 8), 96);
            RfWorld.Hit hit = w.raycast(mid, probe, reach);
            if (hit == null) continue;
            Vec3 n = hit.normal();
            double sa = a.subtract(hit.point()).dot(n), sb = b.subtract(hit.point()).dot(n);
            if (sa <= 0.02 || sb <= 0.02) continue; // both endpoints must be on the exposed side
            Vec3 img = a.subtract(n.scale(2 * sa));
            Vec3 ray = b.subtract(img);
            double denom = ray.dot(n);
            if (Math.abs(denom) < 1e-9) continue;
            double t = img.subtract(hit.point()).dot(n) * -1.0 / denom;
            if (t <= 0 || t >= 1) continue;
            Vec3 refl = img.add(ray.scale(t));
            if (refl.distanceTo(hit.point()) > 4.0) continue; // only trust the patch we actually probed
            double legA = a.distanceTo(refl), legB = refl.distanceTo(b);
            double dr = (legA + legB) * mpb;
            double graze = Math.asin(Mth.clamp(sa / Math.max(legA, 1e-6), -1, 1));
            double lossLegs = w.attenuationDb(a, refl.add(n.scale(0.02))) + w.attenuationDb(refl.add(n.scale(0.02)), b);
            if (lossLegs > 30) continue;
            Cx gamma = hit.mat().reflection(hz, graze, vertical).mul(Math.sqrt(hit.fill()));
            Vec3 d1 = refl.subtract(a).normalize();
            Vec3 d2 = b.subtract(refl).normalize();
            double gt = Rf.fromDb(tx.ant.gainDbi(d1, hz));
            double gr = Rf.fromDb(rx.ant.gainDbi(d2.scale(-1), hz));
            double amp = Math.sqrt(gt * gr) * lam / (4 * Math.PI * dr)
                    * Math.pow(10, -(lossLegs + r.atmosphereDb) / 20.0);
            sum = sum.add(Cx.polar(amp * gamma.abs(), -k * dr + gamma.arg()));
            used++;
        }
        if (used == 0) return;
        double combined = sum.abs();
        double ratioDb = 20 * Math.log10(Math.max(combined / Math.max(ampD, 1e-30), 1e-6));
        // direct-path amplitude already carries its obstruction; clamp deep nulls and runaway gains
        r.multipathDb = Mth.clamp(ratioDb, -30, 12);
        r.notes.add(String.format("%d specular reflector%s, %+.1f dB coherent", used, used == 1 ? "" : "s", r.multipathDb));
    }

    // ---- GROUND wave ------------------------------------------------------------------------------------------

    static LinkResult ground(Level level, double hz, double txWatts, Endpoint tx, Endpoint rx) {
        double mpb = WorldScale.metersPerBlock();
        Vec3 a = tx.pos, b = rx.pos;
        double dBlocks = a.distanceTo(b);
        double dM = Math.max(dBlocks * mpb, 1.0);
        LinkResult r = base(hz, txWatts, dM, LinkResult.PathMode.GROUND);
        Vec3 dir = dBlocks < 1e-6 ? new Vec3(1, 0, 0) : b.subtract(a).scale(1.0 / dBlocks);
        Vec3 horiz = new Vec3(dir.x, 0, dir.z);
        horiz = horiz.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : horiz.normalize();
        r.txGainDb = tx.ant.gainDbi(horiz, hz);
        r.rxGainDb = rx.ant.gainDbi(horiz.scale(-1), hz);

        RfMaterial g = groundBelow(level, a);
        double mhz = hz / 1e6;
        double x = Math.max(18000.0 * g.sigma() / mhz, 1e-6);
        double cosb = Math.cos(Math.atan((g.epsR() + 1) / x));
        double p = Math.PI * dM * cosb / (Rf.wavelength(hz) * x);
        double att = (2 + 0.3 * p) / (2 + p + 0.6 * p * p);
        r.fsplDb = Rf.fspl(dM, hz);
        r.extraDb = -20 * Math.log10(Math.min(1.0, Math.max(att, 1e-9)));
        // a ground wave is a surface wave: high loss unless both antennas hug the ground
        r.extraDb += 3.0;
        r.notes.add(String.format("ground wave over %s (sigma %.3g S/m)", g.name(), g.sigma()));

        if (dBlocks <= Config.MAX_PATH_BLOCKS.get()) {
            RfWorld w = new RfWorld(level, hz, new AABB(a, b).inflate(3));
            double[] parts = w.attenuationParts(a, b);
            double diff = diffractionLossDb(w, level, hz, a, b, dM, mpb);
            r.obstructionDb = Math.min(Math.min(parts[0], diff) * 0.5 + parts[1] + parts[2], 250);
        }
        finish(r);
        return r;
    }

    static RfMaterial groundBelow(Level level, Vec3 p) {
        BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
        if (!level.hasChunkAt(mp)) return RfMaterial.SOIL;
        for (int i = 0; i < 128 && mp.getY() > level.getMinBuildHeight(); i++) {
            BlockState s = level.getBlockState(mp);
            RfMaterials.Info in = RfMaterials.info(s);
            if (!in.air() && in.fill() > 0.5) {
                if (in.water()) {
                    return level.getBiome(mp).is(net.minecraft.tags.BiomeTags.IS_OCEAN) ? RfMaterial.SEA_WATER : RfMaterial.FRESH_WATER;
                }
                return in.material();
            }
            mp.move(0, -1, 0);
        }
        return RfMaterial.SOIL;
    }

    // ---- SKY wave ---------------------------------------------------------------------------------------------

    static LinkResult sky(Level level, double hz, double txWatts, Endpoint tx, Endpoint rx) {
        double mpb = WorldScale.metersPerBlock();
        Vec3 a = tx.pos, b = rx.pos;
        double dBlocks = a.distanceTo(b);
        double dGround = Math.sqrt(Math.pow(a.x - b.x, 2) + Math.pow(a.z - b.z, 2)) * mpb;
        double h = Atmosphere.f2HeightM();
        double foF2 = Atmosphere.foF2Hz(level);
        int hops = (int) Math.max(1, Math.ceil(dGround / 3_500_000.0));
        double dHop = dGround / hops;
        double secPhi = Math.sqrt(1 + Math.pow(dHop / (2 * h), 2));
        double muf = foF2 * secPhi;
        if (hz > muf) return null; // inside the skip zone / above the MUF: the ionosphere lets it escape
        double pathLen = hops * 2 * Math.sqrt(Math.pow(dHop / 2, 2) + h * h);
        LinkResult r = base(hz, txWatts, dGround, LinkResult.PathMode.SKY);
        double el = Math.atan2(2 * h, Math.max(dHop, 1.0));
        Vec3 horiz = new Vec3(b.x - a.x, 0, b.z - a.z);
        horiz = horiz.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : horiz.normalize();
        Vec3 up1 = new Vec3(horiz.x * Math.cos(el), Math.sin(el), horiz.z * Math.cos(el));
        Vec3 up2 = new Vec3(-horiz.x * Math.cos(el), Math.sin(el), -horiz.z * Math.cos(el));
        r.txGainDb = tx.ant.gainDbi(up1, hz);
        r.rxGainDb = rx.ant.gainDbi(up2, hz);
        r.fsplDb = Rf.fspl(pathLen, hz);
        double absorb = hops * (Atmosphere.dLayerAbsorptionDb(level, hz, secPhi) + 2.0);
        // low-frequency edge: closer to the critical frequency the layer reflects with less loss
        r.atmosphereDb = absorb;
        // roofs and canopies over either antenna still apply
        double roof = 0;
        RfWorld w = new RfWorld(level, hz, new AABB(a, b).inflate(0));
        roof += w.attenuationDb(a, a.add(0, 48, 0));
        roof += w.attenuationDb(b, b.add(0, 48, 0));
        r.obstructionDb = Math.min(roof, 200);
        r.notes.add(String.format("%d ionospheric hop%s, MUF %s, foF2 %s, elevation %.0f deg",
                hops, hops == 1 ? "" : "s", Rf.formatHz(muf), Rf.formatHz(foF2), Math.toDegrees(el)));
        if (dBlocks < 1) r.notes.add("NVIS");
        finish(r);
        return r;
    }

    // ---- earth-ionosphere WAVEGUIDE ----------------------------------------------------------------------------

    static LinkResult waveguide(Level level, double hz, double txWatts, Endpoint tx, Endpoint rx) {
        double mpb = WorldScale.metersPerBlock();
        Vec3 a = tx.pos, b = rx.pos;
        double dM = Math.max(a.distanceTo(b) * mpb, 1.0);
        LinkResult r = base(hz, txWatts, dM, LinkResult.PathMode.WAVEGUIDE);
        Vec3 dir = b.subtract(a);
        Vec3 horiz = new Vec3(dir.x, 0, dir.z);
        horiz = horiz.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : horiz.normalize();
        r.txGainDb = tx.ant.gainDbi(horiz, hz);
        r.rxGainDb = rx.ant.gainDbi(horiz.scale(-1), hz);
        double hi = 90_000.0;
        r.fsplDb = Rf.fspl(Math.max(dM, hi), hz);
        double cyl = dM > hi ? 10 * Math.log10(dM / hi) : 0;
        double day = Atmosphere.daylight(level);
        double alpha = hz < 300 ? 1.0 : hz < 3000 ? 1.5 : 2.5 + 1.5 * day; // dB per megametre
        r.extraDb = cyl + alpha * dM / 1e6 + 6.0;
        // waveguide fields penetrate rock and seawater: only a sliver of the bulk attenuation applies
        RfWorld w = new RfWorld(level, hz, new AABB(a, a).inflate(2));
        r.obstructionDb = Math.min(w.attenuationDb(a, a.add(0, 24, 0)) + w.attenuationDb(b, b.add(0, 24, 0)), 200);
        r.notes.add("earth-ionosphere waveguide");
        finish(r);
        return r;
    }

    /** Convenience for UI: received power of a transmission at a point for a given tx description. */
    public static LinkResult quick(Level level, double hz, double watts, Mode mode, Vec3 txPos, AntennaSpec txAnt,
                                   Vec3 rxPos, AntennaSpec rxAnt) {
        return link(level, hz, watts, mode, new Endpoint(txPos, txAnt), new Endpoint(rxPos, rxAnt));
    }
}
