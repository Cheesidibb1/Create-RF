package com.createrf.rf;

import java.util.Locale;

/**
 * The ITU radio-frequency spectrum, 3 Hz to 300 GHz, with the propagation character of each band.
 * All numbers here are summaries for display; the actual link maths lives in {@link Propagation}.
 */
public enum Band {
    ELF("ELF", 3, 30, 0xB00020, "Earth-ionosphere waveguide; penetrates seawater and rock. Tiny bandwidth, huge antennas."),
    SLF("SLF", 30, 300, 0xC03020, "Earth-ionosphere waveguide; global range, submarine communication."),
    ULF("ULF", 300, 3_000, 0xD05020, "Waveguide / deep ground penetration; mine and cave telemetry."),
    VLF("VLF", 3_000, 30_000, 0xE08020, "Waveguide mode with global reach; needs enormous antennas, only narrow data."),
    LF("LF", 30_000, 300_000, 0xE0B020, "Ground wave follows terrain and the sea; skywave at night."),
    MF("MF", 300_000, 3_000_000, 0xC0D020, "Ground wave by day, D-layer absorbs skywave; skywave opens at night."),
    HF("HF", 3_000_000, 30_000_000, 0x80D030, "Ionospheric skywave: skip zones, day/night band changes, NVIS over mountains."),
    VHF("VHF", 30_000_000, 300_000_000, 0x30D080, "Line of sight with knife-edge diffraction; walls and hills matter."),
    UHF("UHF", 300_000_000, 3_000_000_000L, 0x30C0D0, "Line of sight; strong multipath; foliage and buildings absorb."),
    SHF("SHF", 3_000_000_000L, 30_000_000_000L, 0x3080E0, "Narrow beams, dishes and radar; rain and cloud start to bite."),
    EHF("EHF", 30_000_000_000L, 300_000_000_000L, 0x6040E0, "Millimetre waves: oxygen absorption at 60 GHz, heavy rain and cloud loss.");

    public final String label;
    public final double minHz;
    public final double maxHz;
    public final int color;
    public final String description;

    Band(String label, double minHz, double maxHz, int color, String description) {
        this.label = label;
        this.minHz = minHz;
        this.maxHz = maxHz;
        this.color = color;
        this.description = description;
    }

    public static final double MIN_HZ = 3.0;
    public static final double MAX_HZ = 300e9;

    public static boolean inSpectrum(double hz) {
        return hz >= MIN_HZ && hz <= MAX_HZ;
    }

    public static Band of(double hz) {
        for (Band b : values()) if (hz < b.maxHz) return b;
        return EHF;
    }

    public double wavelengthAtCentre() {
        return Rf.wavelength(Math.sqrt(minHz * maxHz));
    }

    public String range() {
        return Rf.formatHz(minHz) + " - " + Rf.formatHz(maxHz);
    }

    /** Typical atmospheric/external noise figure above kT0 in dB (ITU-R P.372 style, rural), at a frequency. */
    public static double externalNoiseDb(double hz) {
        double mhz = Math.max(hz / 1e6, 1e-6);
        double manMade = 67.2 - 27.7 * Math.log10(mhz);
        double galactic = 52.0 - 23.0 * Math.log10(mhz);
        double v = Math.max(manMade, galactic);
        return Math.max(v, 0.0);
    }

    public String shortInfo(double hz) {
        return String.format(Locale.ROOT, "%s band, wavelength %s", label, Rf.formatDistance(Rf.wavelength(hz)));
    }
}
