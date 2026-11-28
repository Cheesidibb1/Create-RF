package com.createrf.rf;

/** Emission modes: occupied bandwidth and the SNR needed to decode them. */
public enum Mode {
    CW("CW (Morse)", 150, 0, false),
    SSB("SSB", 2_700, 6, true),
    AM("AM", 6_000, 12, true),
    NFM("NFM", 12_500, 10, true),
    WFM("WFM", 200_000, 15, true),
    DATA("DATA", 25_000, 8, false);

    public final String label;
    public final double bandwidthHz;
    public final double minSnrDb;
    public final boolean voice;

    Mode(String label, double bandwidthHz, double minSnrDb, boolean voice) {
        this.label = label;
        this.bandwidthHz = bandwidthHz;
        this.minSnrDb = minSnrDb;
        this.voice = voice;
    }

    /** A carrier can only host a signal if its channel is no wider than a tenth of the carrier frequency. */
    public boolean fitsOn(double hz) {
        return bandwidthHz <= hz * 0.1;
    }

    public Mode next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
