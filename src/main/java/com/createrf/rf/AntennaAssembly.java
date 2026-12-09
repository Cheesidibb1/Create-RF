package com.createrf.rf;

import com.createrf.block.AntennaPartBlock;
import com.createrf.block.AntennaPartBlock.Part;
import com.createrf.block.GroundElectrodeBlockEntity;
import com.createrf.block.TunerBlockEntity;
import com.createrf.compat.Frames;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Walks the connected antenna parts next to a radio and turns them into an {@link AntennaSpec}:
 * <ul>
 *   <li>masts + loading coils = a vertical monopole, resonant at 0.95c / 4L, narrower with each coil;
 *       radials improve the ground plane;</li>
 *   <li>elements sharing a boom direction = a Yagi: gain grows with element count, resonant on element length;</li>
 *   <li>dishes = a parabolic reflector with gain 0.55 (pi D / lambda)^2 and a pencil beam;</li>
 *   <li>tuners trim resonance, coax adds feed loss.</li>
 * </ul>
 * All orientations are converted to world space so antennas on Sable ships (Create Aeronautics) track the ship.
 */
public final class AntennaAssembly {
    private static final int MAX_PARTS = 512;

    private AntennaAssembly() {}

    private static Vec3 dirOf(Level level, Vec3 origin, Direction d) {
        return Frames.dirToWorld(level, origin, new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()));
    }

    private static boolean partnerCounted(List<BlockPos> parts, BlockPos partner) {
        return parts.contains(partner);
    }

    public static AntennaSpec scan(Level level, BlockPos origin) {
        Vec3 originCentre = Vec3.atCenterOf(origin);
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> parts = new ArrayList<>();
        seen.add(origin);
        queue.add(origin);
        if (level.getBlockState(origin).getBlock() instanceof AntennaPartBlock) parts.add(origin);
        while (!queue.isEmpty() && parts.size() < MAX_PARTS) {
            BlockPos p = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                if (!com.createrf.compat.SableCompat.available() && !level.hasChunkAt(n)) continue;
                if (level.getBlockState(n).getBlock() instanceof AntennaPartBlock) {
                    seen.add(n);
                    parts.add(n);
                    queue.add(n);
                }
            }
        }

        if (parts.isEmpty()) {
            return AntennaSpec.whip(Frames.toWorld(level, originCentre.add(0, 0.5, 0)));
        }

        Map<Part, Integer> count = new EnumMap<>(Part.class);
        double trimSum = 0;
        int tuners = 0;
        Map<Direction, List<BlockState>> elements = new EnumMap<>(Direction.class);
        Map<Direction, Integer> dishes = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> helixes = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> loops = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> patches = new EnumMap<>(Direction.class);
        Map<Direction, Integer> arrays = new EnumMap<>(Direction.class);
        Map<Direction, Double> arrayF = new EnumMap<>(Direction.class);
        Map<Direction, Integer> horns = new EnumMap<>(Direction.class);
        int discones = 0;
        double groundLenM = 0;
        int groundDipoles = 0;
        int unwired = 0;
        Vec3 sum = Vec3.ZERO;
        for (BlockPos p : parts) {
            BlockState s = level.getBlockState(p);
            Part part = ((AntennaPartBlock) s.getBlock()).part;
            count.merge(part, 1, Integer::sum);
            sum = sum.add(Vec3.atCenterOf(p));
            switch (part) {
                case TUNER -> {
                    tuners++;
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof TunerBlockEntity t) trimSum += t.trim();
                }
                case ELEMENT -> elements.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case DISH -> dishes.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);
                case HELIX -> helixes.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case LOOP -> loops.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case PATCH -> patches.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case ARRAY -> {
                    arrays.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);
                    arrayF.merge(s.getValue(AntennaPartBlock.FACING), AntennaPartBlock.arrayResonanceHz(s), Double::sum);
                }
                case HORN -> horns.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);
                case DISCONE -> discones++;
                case GROUND_DIPOLE -> {
                    // a wired pair counts once, from whichever electrode touches the antenna; its length is the real
                    // distance between the two blocks, stored when the Ground Wire was connected
                    if (level.getBlockEntity(p) instanceof GroundElectrodeBlockEntity ge && ge.partner() != null
                            && (!partnerCounted(parts, ge.partner()) || p.asLong() < ge.partner().asLong())) {
                        groundDipoles++;
                        groundLenM += ge.lengthM();
                    } else if (!(level.getBlockEntity(p) instanceof GroundElectrodeBlockEntity g2 && g2.partner() != null)) {
                        unwired++;
                    }
                }
                default -> { }
            }
        }
        double trim = tuners == 0 ? 0 : trimSum / tuners;
        double trimK = 1.0 + trim / 100.0;

        AntennaSpec spec = new AntennaSpec();
        spec.coax = count.getOrDefault(Part.COAX, 0);
        spec.phaseCentre = Frames.toWorld(level, sum.scale(1.0 / parts.size()));

        int masts = count.getOrDefault(Part.MAST, 0);
        int coils = count.getOrDefault(Part.COIL, 0);
        int radials = count.getOrDefault(Part.RADIAL, 0);
        if (masts > 0) {
            double length = masts + coils; // each loading coil adds ~1 m of electrical length
            double f0 = 0.95 * Rf.C / (4 * length) * trimK;
            double bw = Math.max(0.03, 0.14 - 0.012 * coils);
            double loss = 0.5 + 6.0 / (1 + radials) + 0.3 * coils;
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.MONOPOLE, f0, bw, radials > 0 ? 5.2 : 2.5, loss,
                    null, 0, 0, masts, 1, radials));
            spec.summary.add(String.format(Locale.ROOT, "Monopole: %d m mast + %d coil, resonant %s (+3rd/5th harmonics), bandwidth %.1f%%, %d radials",
                    masts, coils, Rf.formatHz(f0), bw * 100, radials));
        }
        for (Map.Entry<Direction, List<BlockState>> e : elements.entrySet()) {
            List<BlockState> list = e.getValue();
            int n = Math.min(list.size(), 24);
            double avg = 0;
            for (BlockState s : list) avg += AntennaPartBlock.elementLengthMetres(s);
            avg /= list.size();
            double f0 = 0.95 * Rf.C / (2 * avg) * trimK;
            Vec3 axis = Frames.dirToWorld(level, originCentre, new Vec3(e.getKey().getStepX(), e.getKey().getStepY(), e.getKey().getStepZ()));
            if (n == 1) {
                spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.YAGI, f0, 0.08, 2.15, 0.5, null, 0, 0, avg, 1, 0));
                spec.summary.add(String.format(Locale.ROOT, "Dipole element %.3f m, resonant %s", avg, Rf.formatHz(f0)));
            } else {
                double peak = 2.15 + 3.4 * (Math.log(n) / Math.log(2));
                double fbr = Math.min(28, 10 + 2.0 * n);
                spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.YAGI, f0, 0.06, peak, 0.5, axis, 0, fbr, avg, n, 0));
                spec.summary.add(String.format(Locale.ROOT, "Yagi %d elements facing %s, resonant %s, gain %.1f dBi, F/B %.0f dB",
                        n, e.getKey().getName(), Rf.formatHz(f0), peak, fbr));
            }
        }
        for (Map.Entry<Direction, Integer> e : dishes.entrySet()) {
            double d = Math.sqrt(4.0 * e.getValue() / Math.PI);
            Vec3 axis = Frames.dirToWorld(level, originCentre, new Vec3(e.getKey().getStepX(), e.getKey().getStepY(), e.getKey().getStepZ()));
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.DISH, 0, 1, 0, 0.5, axis, d, 35, d, e.getValue(), 0));
            spec.summary.add(String.format(Locale.ROOT, "Dish %.2f m (%d panels) facing %s; gain %.1f dBi at 10 GHz, %.1f dBi at 1 GHz",
                    d, e.getValue(), e.getKey().getName(),
                    10 * Math.log10(0.55 * Math.pow(Math.PI * d / Rf.wavelength(10e9), 2)),
                    10 * Math.log10(0.55 * Math.pow(Math.PI * d / Rf.wavelength(1e9), 2))));
        }
        for (Map.Entry<Direction, List<BlockState>> e : helixes.entrySet()) {
            int n = Math.min(e.getValue().size(), 40);
            double c = 0;
            for (BlockState s : e.getValue()) c += AntennaPartBlock.helixCircumferenceM(s);
            c /= e.getValue().size();
            double f0 = Rf.C / c * trimK;
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.HELIX, f0, 0.6, 0, 0.6, axis, 0, 18, c, n, 0));
            spec.summary.add(String.format(Locale.ROOT, "Helix, %d turns facing %s, circumference %.2f m, resonant %s (about 1.6:1 bandwidth), gain %.1f dBi, circular polarisation",
                    n, e.getKey().getName(), c, Rf.formatHz(f0), spec.radiators.get(spec.radiators.size() - 1).peakAt(f0)));
        }
        if (discones > 0) {
            double f0 = 0.95 * Rf.C / (4.0 * discones) * trimK;
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.DISCONE, f0, 1, 2.0, 1.0, null, 0, 0, discones, 1, 0));
            spec.summary.add(String.format(Locale.ROOT, "Discone %d m tall: usable %s to %s (10:1), about 2 dBi omnidirectional",
                    discones, Rf.formatHz(f0), Rf.formatHz(f0 * 10)));
        }
        if (groundDipoles > 0) {
            // electrodes in series along the same buried line: the lengths add; resonance is irrelevant (it is a wire in the ground)
            double lim = 30e3 * trimK;
            AntennaSpec.Radiator r = new AntennaSpec.Radiator(AntennaSpec.Kind.GROUND_DIPOLE, lim, 1, 0, 3.0, null, 0, 0,
                    groundLenM, groundDipoles, 0);
            spec.radiators.add(r);
            spec.summary.add(String.format(Locale.ROOT, "Ground dipole, %d electrode pair(s), %s of buried line: gain %.1f dBi at 100 Hz (rises 20 dB per decade of frequency and of length), efficient up to about %s; the only practical antenna for ELF to VLF",
                    groundDipoles, Rf.formatDistance(groundLenM), r.gainDbi(new Vec3(1, 0, 0), 100) , Rf.formatHz(lim)));
        }
        if (unwired > 0) {
            spec.summary.add(String.format(Locale.ROOT, "%d ground electrode(s) not wired: join two electrodes with a Ground Wire to make a buried line", unwired));
        }
        for (Map.Entry<Direction, List<BlockState>> e : loops.entrySet()) {
            double f0 = 0;
            for (BlockState s : e.getValue()) f0 += AntennaPartBlock.loopResonanceHz(s);
            f0 = f0 / e.getValue().size() * trimK;
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.LOOP, f0, 0.012, -4.0 + 2.0 * Math.log(e.getValue().size()) / Math.log(2),
                    1.0, axis, 0, 25, 1, e.getValue().size(), 0));
            spec.summary.add(String.format(Locale.ROOT, "Magnetic loop tuned to %s, very narrow (%.1f%%), figure-eight, weak but quiet; nulls along its axis (%s)",
                    Rf.formatHz(f0), 1.2, e.getKey().getName()));
        }
        for (Map.Entry<Direction, List<BlockState>> e : patches.entrySet()) {
            double f0 = 0;
            for (BlockState s : e.getValue()) f0 += AntennaPartBlock.patchResonanceHz(s);
            f0 = f0 / e.getValue().size() * trimK;
            int n = Math.min(e.getValue().size(), 64);
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            double peak = 7.0 + 3.0 * Math.log(n) / Math.log(2);
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.PATCH, f0, 0.05, 7.0, 0.5, axis, 0, 22, 0.1, n, 0));
            spec.summary.add(String.format(Locale.ROOT, "Patch array of %d facing %s, resonant %s, gain %.1f dBi, wide beam, 5%% bandwidth",
                    n, e.getKey().getName(), Rf.formatHz(f0), peak));
        }
        for (Map.Entry<Direction, Integer> e : arrays.entrySet()) {
            int n = Math.min(e.getValue(), 400);
            double f0 = arrayF.get(e.getKey()) / e.getValue() * trimK;
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            AntennaSpec.Radiator r = new AntennaSpec.Radiator(AntennaSpec.Kind.ARRAY, f0, 0.15, 0, 0.6, axis, 0, 40, 0.9, n, 0);
            spec.radiators.add(r);
            spec.summary.add(String.format(Locale.ROOT, "Phased array of %d panels facing %s, tuned %s (15%% bandwidth), gain %.1f dBi, beamwidth %.1f deg: a pencil beam; can run radar",
                    n, e.getKey().getName(), Rf.formatHz(f0), r.peakAt(f0), r.beamwidthDeg(f0)));
        }
        for (Map.Entry<Direction, Integer> e : horns.entrySet()) {
            int n = Math.min(e.getValue(), 100);
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            AntennaSpec.Radiator r = new AntennaSpec.Radiator(AntennaSpec.Kind.HORN, 0, 1, 0, 0.5, axis, 0, 30, 1.0, n, 0);
            spec.radiators.add(r);
            spec.summary.add(String.format(Locale.ROOT, "Surveillance horn x%d facing %s: broadband (no tuning), %.1f dBi and %.1f deg beam at 10 GHz; radar can detect everything in the beam with detectAll()",
                    n, e.getKey().getName(), r.peakAt(10e9), r.beamwidthDeg(10e9)));
        }
        if (spec.radiators.isEmpty()) {
            AntennaSpec w = AntennaSpec.whip(spec.phaseCentre);
            w.coax = spec.coax;
            w.summary.add("No radiating parts connected: using the built-in whip");
            return w;
        }
        if (spec.coax > 0) spec.summary.add(spec.coax + " coax segment(s) of feedline");
        if (tuners > 0) spec.summary.add(String.format(Locale.ROOT, "Tuner trim %+.0f%%", trim));
        return spec;
    }
}
