package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Only the level-independent parts of {@link Atmosphere}: gas, rain and cloud specific attenuation. */
class AtmosphereTest {
    @Test
    void gasAbsorptionIsNegligibleBelowAGigahertz() {
        assertEquals(0.005, Atmosphere.gasDbPerKm(146e6), 1e-12);
        assertEquals(0.005, Atmosphere.gasDbPerKm(10e3), 1e-12);
    }

    @Test
    void oxygenLineAtSixtyGigahertz() {
        double peak = Atmosphere.gasDbPerKm(60e9);
        assertTrue(peak > 14, "60 GHz oxygen absorption is ~15 dB/km, got " + peak);
        assertTrue(peak > 10 * Atmosphere.gasDbPerKm(50e9));
        assertTrue(peak > 10 * Atmosphere.gasDbPerKm(70e9));
    }

    @Test
    void waterVapourLineAtTwentyTwoGigahertz() {
        double line = Atmosphere.gasDbPerKm(22.235e9);
        assertTrue(line > Atmosphere.gasDbPerKm(18e9));
        assertTrue(line > Atmosphere.gasDbPerKm(26e9));
    }

    @Test
    void secondaryLinesShowUp() {
        assertTrue(Atmosphere.gasDbPerKm(118.75e9) > Atmosphere.gasDbPerKm(110e9));
        assertTrue(Atmosphere.gasDbPerKm(183.31e9) > Atmosphere.gasDbPerKm(170e9));
    }

    @Test
    void rainAttenuationFollowsItuPowerLaw() {
        // ITU-R P.838 at 10 GHz, 10 mm/h is roughly 0.17 dB/km
        assertEquals(0.167, Atmosphere.rainDbPerKm(10e9, 10), 0.005);
        assertEquals(0.0, Atmosphere.rainDbPerKm(10e9, 0), 1e-12);
        assertEquals(0.0, Atmosphere.rainDbPerKm(10e9, -1), 1e-12);
    }

    @Test
    void rainAttenuationRisesWithRateAndFrequency() {
        double prev = 0;
        for (double f = 1e9; f <= 54e9; f *= 1.2) {
            double a = Atmosphere.rainDbPerKm(f, 25);
            assertTrue(a > prev, "rain loss should rise with frequency at " + f);
            prev = a;
        }
        // above ~60 GHz the drops are large compared with the wavelength and the loss levels off
        double plateau = Atmosphere.rainDbPerKm(60e9, 25);
        for (double f = 60e9; f <= 150e9; f *= 1.1) {
            assertEquals(plateau, Atmosphere.rainDbPerKm(f, 25), plateau * 0.05, "rain loss should level off at " + f);
        }
        assertTrue(Atmosphere.rainDbPerKm(20e9, 50) > Atmosphere.rainDbPerKm(20e9, 5));
        assertTrue(Atmosphere.rainDbPerKm(146e6, 50) < 1e-3, "VHF is essentially immune to rain");
    }

    @Test
    void rainCoefficientsAreContinuousAtTheBreakpoints() {
        for (double f : new double[] {25e9, 54e9}) {
            double below = Atmosphere.rainDbPerKm(f * 0.999, 25);
            double above = Atmosphere.rainDbPerKm(f * 1.001, 25);
            assertEquals(below, above, below * 0.25, "jump in rain loss at " + f);
        }
    }

    @Test
    void cloudAttenuationScalesWithLiquidWaterAndFrequencySquared() {
        assertEquals(0.0, Atmosphere.cloudDbPerKm(30e9, 0), 1e-12);
        double a = Atmosphere.cloudDbPerKm(30e9, 0.5);
        assertEquals(2 * a, Atmosphere.cloudDbPerKm(30e9, 1.0), 1e-12);
        assertEquals(4 * a, Atmosphere.cloudDbPerKm(60e9, 0.5), 1e-12);
        assertEquals(Atmosphere.cloudDbPerKm(300e9, 1), Atmosphere.cloudDbPerKm(1e12, 1), 1e-12, "clamped at 300 GHz");
    }
}
