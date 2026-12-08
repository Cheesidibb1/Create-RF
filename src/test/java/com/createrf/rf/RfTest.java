package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RfTest {
    private static final double EPS = 1e-9;

    @Test
    void wavelengthIsSpeedOfLightOverFrequency() {
        assertEquals(Rf.C / 300e6, Rf.wavelength(300e6), EPS);
        assertEquals(2.0, Rf.wavelength(Rf.C / 2.0), EPS);
    }

    @Test
    void powerConversions() {
        assertEquals(30.0, Rf.wattsToDbm(1.0), EPS);
        assertEquals(0.0, Rf.wattsToDbm(1e-3), EPS);
        assertEquals(50.0, Rf.wattsToDbm(100.0), EPS);
        assertEquals(1.0, Rf.dbmToWatts(30.0), EPS);
        for (double dbm : new double[] {-120, -30, 0, 17, 60}) {
            assertEquals(dbm, Rf.wattsToDbm(Rf.dbmToWatts(dbm)), 1e-9);
        }
        // zero and negative power are clamped instead of producing -Infinity / NaN
        assertTrue(Double.isFinite(Rf.wattsToDbm(0)));
        assertTrue(Double.isFinite(Rf.wattsToDbm(-5)));
    }

    @Test
    void decibelConversions() {
        assertEquals(10.0, Rf.toDb(10.0), EPS);
        assertEquals(3.0103, Rf.toDb(2.0), 1e-4);
        assertEquals(100.0, Rf.fromDb(20.0), EPS);
        assertEquals(0.5, Rf.fromDb(Rf.toDb(0.5)), EPS);
        assertTrue(Double.isFinite(Rf.toDb(0)));
    }

    @Test
    void freeSpacePathLossMatchesFriis() {
        // 1 km at 1 GHz: 20 log10(4 pi d f / c) = 92.45 dB
        assertEquals(92.45, Rf.fspl(1000, 1e9), 0.01);
        // 10 km at 100 MHz: 92.45 dB as well (d*f is the same)
        assertEquals(Rf.fspl(1000, 1e9), Rf.fspl(10_000, 100e6), 1e-9);
    }

    @Test
    void freeSpacePathLossScalesSixDbPerDoubling() {
        double base = Rf.fspl(2_000, 145e6);
        assertEquals(6.0206, Rf.fspl(4_000, 145e6) - base, 1e-3);
        assertEquals(6.0206, Rf.fspl(2_000, 290e6) - base, 1e-3);
        assertEquals(20.0, Rf.fspl(20_000, 145e6) - base, 1e-9);
    }

    @Test
    void freeSpacePathLossIsClampedInTheNearField() {
        double hz = 7e6; // 43 m wavelength
        double atZero = Rf.fspl(0, hz);
        assertTrue(Double.isFinite(atZero));
        assertEquals(atZero, Rf.fspl(-10, hz), EPS);
        assertEquals(atZero, Rf.fspl(0.1, hz), EPS, "distances inside the near-field floor all give the same loss");
        assertTrue(Rf.fspl(1000, hz) > atZero);
    }

    @Test
    void parseHzUnderstandsSuffixesAndUnits() {
        assertEquals(146.52e6, Rf.parseHz("146.52M"), 1e-3);
        assertEquals(7.1e6, Rf.parseHz("7.1 MHz"), 1e-3);
        assertEquals(100e3, Rf.parseHz("100k"), 1e-6);
        assertEquals(100e3, Rf.parseHz("100 kHz"), 1e-6);
        assertEquals(2.4e9, Rf.parseHz("2.4G"), 1e-1);
        assertEquals(2.4e9, Rf.parseHz(" 2.4 ghz "), 1e-1);
        assertEquals(1e6, Rf.parseHz("1e6"), 1e-6);
        assertEquals(50_000, Rf.parseHz("50000"), 1e-6);
    }

    @Test
    void parseHzTreatsSmallBareNumbersAsMegahertz() {
        assertEquals(14.074e6, Rf.parseHz("14.074"), 1e-3);
        assertEquals(9_999e6, Rf.parseHz("9999"), 1e-3);
        assertEquals(10_000, Rf.parseHz("10000"), 1e-6);
    }

    @Test
    void parseHzRejectsGarbage() {
        assertTrue(Double.isNaN(Rf.parseHz(null)));
        assertTrue(Double.isNaN(Rf.parseHz("")));
        assertTrue(Double.isNaN(Rf.parseHz("   ")));
        assertTrue(Double.isNaN(Rf.parseHz("hz")));
        assertTrue(Double.isNaN(Rf.parseHz("abc")));
        assertTrue(Double.isNaN(Rf.parseHz("1.2.3M")));
    }

    @Test
    void formatting() {
        assertEquals("146.5200 MHz", Rf.formatHz(146.52e6));
        assertEquals("2.4000 GHz", Rf.formatHz(2.4e9));
        assertEquals("100.000 kHz", Rf.formatHz(100e3));
        assertEquals("50.00 Hz", Rf.formatHz(50));
        assertEquals("5.0 W", Rf.formatPower(5));
        assertEquals("250.0 mW", Rf.formatPower(0.25));
        assertEquals("50 uW", Rf.formatPower(50e-6));
        assertEquals("1.50 km", Rf.formatDistance(1500));
        assertEquals("12.0 m", Rf.formatDistance(12));
    }
}
