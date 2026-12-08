package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BandTest {
    @Test
    void bandsTileTheSpectrumWithoutGaps() {
        Band[] bands = Band.values();
        assertEquals(Band.MIN_HZ, bands[0].minHz);
        assertEquals(Band.MAX_HZ, bands[bands.length - 1].maxHz);
        for (int i = 0; i < bands.length; i++) {
            assertEquals(bands[i].maxHz, bands[i].minHz * 10, 1e-6, bands[i] + " should span one decade");
            if (i > 0) assertEquals(bands[i - 1].maxHz, bands[i].minHz, 1e-6, "gap before " + bands[i]);
        }
    }

    @ParameterizedTest
    @CsvSource({
            "3, ELF", "76, SLF", "1000, ULF", "20e3, VLF", "77.5e3, LF", "1.0e6, MF",
            "7.1e6, HF", "146.52e6, VHF", "2.4e9, UHF", "10e9, SHF", "60e9, EHF", "300e9, EHF"
    })
    void ofPicksTheRightBand(double hz, Band expected) {
        assertEquals(expected, Band.of(hz));
    }

    @Test
    void bandEdgesBelongToTheUpperBand() {
        assertEquals(Band.VHF, Band.of(30e6));
        assertEquals(Band.UHF, Band.of(300e6));
        assertEquals(Band.SHF, Band.of(3e9));
        assertEquals(Band.HF, Band.of(Math.nextDown(30e6)));
    }

    @Test
    void outOfRangeFrequenciesClampToTheEnds() {
        assertEquals(Band.ELF, Band.of(0.5));
        assertEquals(Band.EHF, Band.of(1e12));
    }

    @Test
    void inSpectrum() {
        assertTrue(Band.inSpectrum(3));
        assertTrue(Band.inSpectrum(300e9));
        assertTrue(Band.inSpectrum(146e6));
        assertFalse(Band.inSpectrum(2.9));
        assertFalse(Band.inSpectrum(301e9));
        assertFalse(Band.inSpectrum(Double.NaN));
    }

    @Test
    void wavelengthAtCentreFallsInsideTheBand() {
        for (Band b : Band.values()) {
            double lam = b.wavelengthAtCentre();
            assertTrue(lam < Rf.wavelength(b.minHz) && lam > Rf.wavelength(b.maxHz), b.toString());
        }
        // HF is "decametre waves": centre ~9.5 MHz -> ~31.6 m
        assertEquals(31.6, Band.HF.wavelengthAtCentre(), 0.1);
    }

    @Test
    void externalNoiseFallsWithFrequencyAndNeverGoesNegative() {
        double prev = Double.POSITIVE_INFINITY;
        for (double hz = 10e3; hz <= 300e9; hz *= 3) {
            double n = Band.externalNoiseDb(hz);
            assertTrue(n >= 0, "noise above kT0 cannot be negative at " + hz);
            assertTrue(n <= prev, "external noise should not rise with frequency at " + hz);
            prev = n;
        }
        // man-made noise dominates at 1 MHz: 67.2 dB above kT0
        assertEquals(67.2, Band.externalNoiseDb(1e6), 1e-9);
        // above ~1 GHz the receiver's own noise figure dominates
        assertEquals(0.0, Band.externalNoiseDb(1e9), 1e-9);
        assertTrue(Double.isFinite(Band.externalNoiseDb(0)));
    }

    @Test
    void labelsAndRanges() {
        assertEquals("VHF", Band.VHF.label);
        assertEquals("30.0000 MHz - 300.0000 MHz", Band.VHF.range());
        assertEquals("HF band, wavelength 20.0 m", Band.HF.shortInfo(14.99e6));
    }
}
