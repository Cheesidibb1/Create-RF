package com.createrf.settings;

import static org.junit.jupiter.api.Assertions.*;

import com.createrf.rf.Band;
import com.createrf.rf.Mode;
import org.junit.jupiter.api.Test;

/** Tuning-range clamping used by radios and the walkie-talkie. */
class RadioSettingsTest {
    // walkie-talkie defaults from Config: 26 MHz to 1000 MHz
    private static final double WALKIE_MIN = 26e6;
    private static final double WALKIE_MAX = 1000e6;

    private static RadioSettings tuned(double hz, Mode mode) {
        return RadioSettings.DEFAULT.withHz(hz).withMode(mode);
    }

    @Test
    void frequencyInsideTheRangeIsKept() {
        RadioSettings s = tuned(146.52e6, Mode.NFM).sanitized(5, WALKIE_MIN, WALKIE_MAX);
        assertEquals(146.52e6, s.hz());
        assertEquals(Mode.NFM, s.mode());
    }

    @Test
    void frequencyOutsideTheRangeIsClampedToTheNearestEdge() {
        assertEquals(WALKIE_MIN, tuned(7.1e6, Mode.SSB).sanitized(5, WALKIE_MIN, WALKIE_MAX).hz());
        assertEquals(WALKIE_MAX, tuned(2.4e9, Mode.NFM).sanitized(5, WALKIE_MIN, WALKIE_MAX).hz());
    }

    @Test
    void swappedRangeIsTreatedAsTheSameRange() {
        assertEquals(WALKIE_MIN, tuned(7.1e6, Mode.SSB).sanitized(5, WALKIE_MAX, WALKIE_MIN).hz());
        assertEquals(WALKIE_MAX, tuned(2.4e9, Mode.NFM).sanitized(5, WALKIE_MAX, WALKIE_MIN).hz());
    }

    @Test
    void rangeCannotReachOutsideTheSpectrum() {
        assertEquals(Band.MIN_HZ, tuned(0.1, Mode.CW).sanitized(5, 0, 1e15).hz());
        assertEquals(Band.MAX_HZ, tuned(1e15, Mode.CW).sanitized(5, 0, 1e15).hz());
    }

    @Test
    void nanFrequencyFallsBackToTheDefaultInsideTheRange() {
        assertEquals(RadioSettings.DEFAULT.hz(), tuned(Double.NaN, Mode.NFM).sanitized(5, WALKIE_MIN, WALKIE_MAX).hz());
        // a 70 cm only device cannot fall back to the 2 m default: it lands on its lower edge
        assertEquals(430e6, tuned(Double.NaN, Mode.NFM).sanitized(5, 430e6, 440e6).hz());
    }

    @Test
    void modeTooWideForTheCarrierFallsBackToANarrowerOne() {
        // clamped down to 50 kHz: NFM (12.5 kHz) and AM (6 kHz) are wider than a tenth of the carrier, SSB fits
        RadioSettings s = tuned(146.52e6, Mode.NFM).sanitized(5, 3, 50e3);
        assertEquals(50e3, s.hz());
        assertEquals(Mode.SSB, s.mode());
        assertEquals(Mode.CW, tuned(146.52e6, Mode.NFM).sanitized(5, 3, 76).mode());
    }

    @Test
    void powerSquelchAndCallsignAreClamped() {
        RadioSettings raw = new RadioSettings(146.52e6, Mode.NFM, 500, true, 99, "ABCDEFGHIJKLMNOPQRSTUVWXYZ");
        RadioSettings s = raw.sanitized(5, WALKIE_MIN, WALKIE_MAX);
        assertEquals(5, s.powerW());
        assertEquals(40, s.squelchDb());
        assertEquals("ABCDEFGHIJKLMNOP", s.callsign());
        RadioSettings low = new RadioSettings(146.52e6, Mode.NFM, -3, false, -10, "").sanitized(5, WALKIE_MIN, WALKIE_MAX);
        assertEquals(1, low.powerW());
        assertEquals(0, low.squelchDb());
        assertFalse(low.listening());
    }

    @Test
    void singleArgumentSanitizeAllowsTheWholeSpectrum() {
        assertEquals(7.1e6, tuned(7.1e6, Mode.SSB).sanitized(5).hz());
        assertEquals(2.4e9, tuned(2.4e9, Mode.NFM).sanitized(5).hz());
        assertEquals(Band.MAX_HZ, tuned(1e15, Mode.CW).sanitized(5).hz());
    }
}
