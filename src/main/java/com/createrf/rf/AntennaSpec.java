package com.createrf.rf;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Electrical description of an antenna system in world space: a set of radiators sharing one feed point.
 * Gain is evaluated per-radiator (resonance mismatch, aperture, radiation pattern) and the best radiator
 * for the requested direction and frequency wins - like a feedpoint with a diplexer.
 */
public final class AntennaSpec {
    public enum Kind { WHIP, MONOPOLE, YAGI, DISH, HELIX, DISCONE, LOOP, PATCH, ARRAY, HORN, GROUND_DIPOLE }

    public record Radiator(Kind kind, double f0Hz, double bwFrac, double peakDbi, double lossDb, Vec3 boresight,
                           double dishDiameterM, double fbrDb, double lengthM, int elements, int radials) {

        private double mismatchDb(double hz) {
            switch (kind) {
                case DISCONE: {
                    // ultra wideband: usable from c/4H up to about ten times that
                    double lo = f0Hz, hi = f0Hz * 10;
                    if (hz < lo) return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * (lo / hz - 1) / 0.3, 2)));
                    if (hz > hi) return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * (hz / hi - 1), 2)));
                    return 0;
                }
                case DISH:
                case HORN:
                    return 0;
                case GROUND_DIPOLE: {
                    // buried electrodes inject current into the earth: efficient only well below ~30 kHz, and the
                    // conduction-current coupling collapses as the skin depth shrinks at higher frequencies
                    if (hz <= f0Hz) return 0;
                    return Math.min(60.0, 30 * Math.log10(hz / f0Hz));
                }
                case WHIP: {
                    // electrically short monopole: efficiency falls as (f/f0)^2 below its quarter-wave frequency
                    if (hz >= f0Hz) return 0;
                    return Math.min(40.0, 20 * Math.log10(f0Hz / hz) * 2);
                }
                case MONOPOLE: {
                    double best = Double.MAX_VALUE;
                    for (int n = 1; n <= 7; n += 2) best = Math.min(best, Math.abs(hz / (n * f0Hz) - 1));
                    return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * best / bwFrac, 2)));
                }
                default: {
                    double d = Math.abs(hz / f0Hz - 1);
                    return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * d / bwFrac, 2)));
                }
            }
        }

        public double peakAt(double hz) {
            switch (kind) {
                case DISH: {
                    double lam = Rf.wavelength(hz);
                    double g = 0.55 * Math.pow(Math.PI * dishDiameterM / lam, 2);
                    return Rf.toDb(g);
                }
                case HELIX: {
                    // axial-mode helix: G = 15 N (C/lambda)^2 (S/lambda), turn spacing S = 0.25 m, C = circumference
                    double lam = Rf.wavelength(hz);
                    double g = 15.0 * elements * Math.pow(lengthM / lam, 2) * (0.25 / lam);
                    return Rf.toDb(Math.max(1.0, Math.min(g, 100.0)));
                }
                case HORN: {
                    // pyramidal horn surveillance antenna: broadband, about 1 m^2 aperture per horn, 60% efficient
                    double lam = Rf.wavelength(hz);
                    double g = 0.6 * 4 * Math.PI * elements / (lam * lam);
                    return Rf.toDb(Math.max(1.0, Math.min(g, 1e5)));
                }
                case ARRAY: {
                    // phased array: aperture grows with the panel count (about 0.8 square metres each), 70% efficient
                    double lam = Rf.wavelength(hz);
                    double g = 0.7 * 4 * Math.PI * (0.8 * elements) / (lam * lam);
                    return Rf.toDb(Math.max(1.0, Math.min(g, 1e7)));
                }
                case GROUND_DIPOLE: {
                    // electrically short: radiated power goes as (L/lambda)^2, so gain tracks 20 log10(L) + 20 log10(f).
                    // Referenced to -42 dBi for a 1 km spacing at 100 Hz (game-scaled; free-space physics would be far
                    // lower). Longer lines and higher frequencies both help, until the 2 dBi cap (L ~ lambda/10).
                    double g = -42.0 + 20 * Math.log10(Math.max(lengthM, 1.0) / 1000.0) + 20 * Math.log10(Math.max(hz, 1.0) / 100.0);
                    return Math.min(g, 2.0);
                }
                case PATCH:
                    return peakDbi + 3.0 * (Math.log(Math.max(elements, 1)) / Math.log(2));
                case MONOPOLE: {
                    int bestN = 1;
                    double best = Double.MAX_VALUE;
                    for (int n = 1; n <= 7; n += 2) {
                        double d = Math.abs(hz / (n * f0Hz) - 1);
                        if (d < best) { best = d; bestN = n; }
                    }
                    return peakDbi + 1.6 * ((bestN - 1) / 2);
                }
                default:
                    return peakDbi;
            }
        }

        /** Gain in dBi toward the unit direction (world space) at the given frequency. */
        public double gainDbi(Vec3 dir, double hz) {
            double peak = peakAt(hz) - lossDb - mismatchDb(hz);
            double d0 = Rf.fromDb(peakAt(hz));
            if (kind == Kind.LOOP && boresight != null) {
                // small magnetic loop: figure-eight, nulls along the loop axis, maximum in the loop plane
                double c = dir.dot(boresight);
                double s = Math.sqrt(Math.max(0, 1 - c * c));
                return Math.max(peak + 20 * Math.log10(Math.max(s, 1e-3)), peak - 30);
            }
            if (boresight == null) {
                // omnidirectional in azimuth; cos^p pattern in elevation
                double el = Math.asin(Math.max(-1, Math.min(1, dir.y)));
                double cosEl = Math.max(Math.cos(el), 1e-4);
                double p = Math.max(1.0, solveElevationExponent(d0));
                double pat = p * 10 * Math.log10(cosEl);
                double g = peak + pat;
                if (kind == Kind.MONOPOLE && el < 0) g -= (radials > 0 ? 10 : 3) + 15 * Math.abs(Math.sin(el));
                return Math.max(g, peak - 40);
            }
            double c = dir.dot(boresight);
            double q = Math.max(1.0, d0 / 2.0 - 1.0);
            if (c <= 0) return peak - fbrDb;
            double g = peak + 10 * q * Math.log10(c);
            return Math.max(g, peak - fbrDb);
        }

        /** Half angle (radians) from the boresight at which the gain has fallen by {@code dbDown} dB. */
        public double halfAngleRad(double hz, double dbDown) {
            if (boresight == null) return Math.PI;
            double d0 = Rf.fromDb(peakAt(hz));
            double q = Math.max(1.0, d0 / 2.0 - 1.0);
            double c = Math.pow(10.0, -dbDown / (10.0 * q));
            return Math.acos(Math.min(1.0, Math.max(0.0, c)));
        }

        /** Half power beamwidth in degrees (directional radiators), 360 for omni. */
        public double beamwidthDeg(double hz) {
            if (boresight == null) return 360;
            if (kind == Kind.LOOP) return 90;
            double d0 = Rf.fromDb(peakAt(hz));
            double q = Math.max(1.0, d0 / 2.0 - 1.0);
            // cos^q(theta) = 0.5 at half-power angle
            return 2 * Math.toDegrees(Math.acos(Math.pow(0.5, 1.0 / q)));
        }
    }

    /** D = 2 / integral_{-pi/2}^{pi/2} cos^(p+1); find p for the requested directivity. */
    static double solveElevationExponent(double d0) {
        if (d0 <= 1.5) return 1.0;
        double lo = 1, hi = 600;
        for (int i = 0; i < 40; i++) {
            double mid = 0.5 * (lo + hi);
            double d = 2.0 / cosIntegral(mid + 1);
            if (d < d0) lo = mid; else hi = mid;
        }
        return 0.5 * (lo + hi);
    }

    private static double cosIntegral(double n) {
        // sqrt(pi) * Gamma((n+1)/2) / Gamma(n/2 + 1), via log-gamma (Lanczos)
        return Math.sqrt(Math.PI) * Math.exp(logGamma((n + 1) / 2) - logGamma(n / 2 + 1));
    }

    private static double logGamma(double x) {
        double[] c = {76.18009172947146, -86.50532032941677, 24.01409824083091, -1.231739572450155,
                0.1208650973866179e-2, -0.5395239384953e-5};
        double y = x, tmp = x + 5.5;
        tmp -= (x + 0.5) * Math.log(tmp);
        double ser = 1.000000000190015;
        for (double v : c) ser += v / ++y;
        return -tmp + Math.log(2.5066282746310005 * ser / x);
    }

    public final List<Radiator> radiators = new ArrayList<>();
    /** Phase centre in world space (block units). */
    public Vec3 phaseCentre = Vec3.ZERO;
    public boolean isFallback;
    /** Number of coax feedline segments between the radio and the radiators. */
    public int coax;
    /** Free-form lines describing the assembly for the analyzer tool. */
    public final List<String> summary = new ArrayList<>();

    public double feedLossDb(double hz) {
        return coax * 0.03 * Math.sqrt(Math.max(hz, 1e6) / 100e6);
    }

    public static AntennaSpec whip(Vec3 centre) {
        AntennaSpec s = new AntennaSpec();
        s.phaseCentre = centre;
        s.isFallback = true;
        // 0.5 m telescopic whip: quarter-wave at c/(4*0.5) = 150 MHz
        s.radiators.add(new Radiator(Kind.WHIP, 150e6, 1.5, 2.1, 2.5, null, 0, 0, 0.5, 1, 0));
        return s;
    }

    public double gainDbi(Vec3 dir, double hz) {
        double best = -90;
        for (Radiator r : radiators) best = Math.max(best, r.gainDbi(dir, hz));
        return best - feedLossDb(hz);
    }

    /** Best peak gain over all directions at a frequency (for UI/analysis). */
    public double peakGainDbi(double hz) {
        double best = -90;
        for (Radiator r : radiators) {
            Vec3 d = r.boresight != null ? r.boresight : new Vec3(1, 0, 0);
            if (r.kind == Kind.LOOP && r.boresight != null) {
                Vec3 side = r.boresight.cross(new Vec3(0, 1, 0));
                d = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
            }
            best = Math.max(best, r.gainDbi(d, hz));
        }
        return best;
    }
}
