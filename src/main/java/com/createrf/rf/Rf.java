package com.createrf.rf;

import java.util.Locale;

/** Physical constants and small helpers shared by the whole RF engine. */
public final class Rf {
    public static final double C = 299_792_458.0;
    public static final double EPS0 = 8.854187817e-12;
    public static final double MU0 = 4e-7 * Math.PI;
    public static final double EARTH_RADIUS_M = 6_371_000.0;
    /** Effective earth radius factor (standard atmosphere refraction). */
    public static final double K_FACTOR = 4.0 / 3.0;
    /** Thermal noise density at 290K in dBm/Hz. */
    public static final double THERMAL_DBM_HZ = -174.0;

    private Rf() {}

    public static double wavelength(double hz) {
        return C / hz;
    }

    public static double dbmToWatts(double dbm) {
        return Math.pow(10, (dbm - 30) / 10.0);
    }

    public static double wattsToDbm(double w) {
        return 10 * Math.log10(Math.max(w, 1e-30)) + 30;
    }

    public static double fromDb(double db) {
        return Math.pow(10, db / 10.0);
    }

    public static double toDb(double lin) {
        return 10 * Math.log10(Math.max(lin, 1e-30));
    }

    /** Free-space path loss in dB. */
    public static double fspl(double meters, double hz) {
        double d = Math.max(meters, 0.25 * wavelength(hz) / (2 * Math.PI) + 1e-3);
        return 20 * Math.log10(4 * Math.PI * d * hz / C);
    }

    public static String formatHz(double hz) {
        double a = Math.abs(hz);
        if (a >= 1e9) return String.format(Locale.ROOT, "%.4f GHz", hz / 1e9);
        if (a >= 1e6) return String.format(Locale.ROOT, "%.4f MHz", hz / 1e6);
        if (a >= 1e3) return String.format(Locale.ROOT, "%.3f kHz", hz / 1e3);
        return String.format(Locale.ROOT, "%.2f Hz", hz);
    }

    public static String formatPower(double watts) {
        if (watts >= 1) return String.format(Locale.ROOT, "%.1f W", watts);
        if (watts >= 1e-3) return String.format(Locale.ROOT, "%.1f mW", watts * 1e3);
        return String.format(Locale.ROOT, "%.0f uW", watts * 1e6);
    }

    public static String formatDistance(double meters) {
        if (meters >= 1000) return String.format(Locale.ROOT, "%.2f km", meters / 1000);
        return String.format(Locale.ROOT, "%.1f m", meters);
    }

    /**
     * Parses "146.52M", "7.1 MHz", "100k", "2.4G", "1e6" (bare numbers below 1e4 are taken as MHz) into Hz.
     * Returns NaN when unparseable.
     */
    public static double parseHz(String s) {
        if (s == null) return Double.NaN;
        String t = s.trim().toLowerCase(Locale.ROOT).replace("hz", "").replace(" ", "");
        if (t.isEmpty()) return Double.NaN;
        double mul = -1;
        char last = t.charAt(t.length() - 1);
        switch (last) {
            case 'g' -> mul = 1e9;
            case 'm' -> mul = 1e6;
            case 'k' -> mul = 1e3;
            default -> {}
        }
        if (mul > 0) t = t.substring(0, t.length() - 1);
        try {
            double v = Double.parseDouble(t);
            if (mul < 0) mul = (v < 1e4 ? 1e6 : 1.0);
            return v * mul;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
