package com.createrf.rf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Full link budget of one transmitter-to-receiver path. */
public final class LinkResult {
    public enum PathMode { SPACE, GROUND, SKY, WAVEGUIDE }

    public PathMode mode = PathMode.SPACE;
    public double hz;
    public double distanceM;
    public double txDbm;
    public double txGainDb;
    public double rxGainDb;
    public double fsplDb;
    public double obstructionDb;
    public double atmosphereDb;
    public double multipathDb;
    public double extraDb;
    public double rxDbm = -300;
    public double noiseDbm = -300;
    public double snrDb = -300;
    public final List<String> notes = new ArrayList<>();

    public double lossDb() {
        return fsplDb + obstructionDb + atmosphereDb - multipathDb + extraDb;
    }

    public boolean decodable(Mode m) {
        return snrDb >= m.minSnrDb;
    }

    /** S-meter style reading: S9 = -73 dBm on HF, -93 dBm above 30 MHz, 6 dB per S unit. */
    public String sMeter() {
        double s9 = hz < 30e6 ? -73 : -93;
        double over = rxDbm - s9;
        if (over >= 0) return over < 3 ? "S9" : String.format(Locale.ROOT, "S9+%.0f", over);
        int s = (int) Math.round(9 + over / 6.0);
        return "S" + Math.max(0, s);
    }

    public List<String> describe() {
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "%s  %s  path %s  [%s]", Rf.formatHz(hz), Band.of(hz).label,
                Rf.formatDistance(distanceM), mode));
        out.add(String.format(Locale.ROOT, "TX %.1f dBm  +%.1f dBi | RX gain %+.1f dBi", txDbm, txGainDb, rxGainDb));
        out.add(String.format(Locale.ROOT, "free-space %.1f dB | obstruction %.1f dB | atmosphere %.1f dB | multipath %+.1f dB | other %.1f dB",
                fsplDb, obstructionDb, atmosphereDb, multipathDb, extraDb));
        out.add(String.format(Locale.ROOT, "RX %.1f dBm (%s) | noise %.1f dBm | SNR %.1f dB", rxDbm, sMeter(), noiseDbm, snrDb));
        out.addAll(notes);
        return out;
    }
}
