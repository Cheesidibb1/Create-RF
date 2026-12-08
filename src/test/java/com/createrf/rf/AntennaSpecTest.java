package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import com.createrf.rf.AntennaSpec.Kind;
import com.createrf.rf.AntennaSpec.Radiator;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class AntennaSpecTest {
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final Vec3 WEST = new Vec3(-1, 0, 0);
    private static final Vec3 NORTH = new Vec3(0, 0, -1);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static Radiator yagi(double f0, double bwFrac, double peakDbi, double fbrDb) {
        return new Radiator(Kind.YAGI, f0, bwFrac, peakDbi, 0, EAST, 0, fbrDb, 2.0, 6, 0);
    }

    private static Radiator dish(double diameterM) {
        return new Radiator(Kind.DISH, 10e9, 1, 0, 0, EAST, diameterM, 30, 0, 1, 0);
    }

    private static Radiator omni(Kind kind, double f0, double peakDbi, int radials) {
        return new Radiator(kind, f0, 0.1, peakDbi, 0, null, 0, 0, 0.5, 1, radials);
    }

    private static Vec3 atAngleFromEast(double deg) {
        double r = Math.toRadians(deg);
        return new Vec3(Math.cos(r), 0, Math.sin(r));
    }

    // ---- directional pattern ----------------------------------------------------------------------------------

    @Test
    void yagiPeaksOnBoresightAndFallsOffAxis() {
        Radiator y = yagi(146e6, 0.1, 10, 20);
        assertEquals(10.0, y.gainDbi(EAST, 146e6), 1e-9);
        double prev = Double.POSITIVE_INFINITY;
        for (int deg = 0; deg <= 85; deg += 5) {
            double g = y.gainDbi(atAngleFromEast(deg), 146e6);
            assertTrue(g <= prev + 1e-12, "gain should fall away from boresight at " + deg + " deg");
            prev = g;
        }
    }

    @Test
    void yagiBackLobeIsLimitedByFrontToBackRatio() {
        Radiator y = yagi(146e6, 0.1, 10, 20);
        assertEquals(-10.0, y.gainDbi(WEST, 146e6), 1e-9);
        assertEquals(-10.0, y.gainDbi(NORTH, 146e6), 1e-9, "side and back share the F/B floor");
        // the main-lobe roll-off never digs below the F/B floor either
        assertTrue(y.gainDbi(atAngleFromEast(89), 146e6) >= -10.0);
    }

    @Test
    void halfPowerAngleAndBeamwidthAgreeWithThePattern() {
        Radiator y = yagi(146e6, 0.1, 10, 30);
        double half = y.halfAngleRad(146e6, 3.0);
        double g = y.gainDbi(atAngleFromEast(Math.toDegrees(half)), 146e6);
        assertEquals(7.0, g, 1e-6);
        double bw = y.beamwidthDeg(146e6);
        assertEquals(Math.toDegrees(y.halfAngleRad(146e6, Rf.toDb(2))) * 2, bw, 1e-6);
        // cos^q pattern with q = D/2 - 1 = 4  ->  HPBW = 2 acos(0.5^(1/4)) = 65.5 deg
        assertEquals(65.5, bw, 0.1);
        // more gain -> narrower beam
        assertTrue(yagi(146e6, 0.1, 15, 30).beamwidthDeg(146e6) < bw);
    }

    @Test
    void resonantRadiatorLosesThreeDbAtTheBandEdge() {
        Radiator y = yagi(100e6, 0.1, 10, 20);
        assertEquals(10.0, y.gainDbi(EAST, 100e6), 1e-9);
        // bwFrac is the full 3 dB bandwidth, so +/- 5% is the half-power edge
        assertEquals(7.0, y.gainDbi(EAST, 105e6), 0.02);
        assertEquals(7.0, y.gainDbi(EAST, 95e6), 0.02);
        assertTrue(y.gainDbi(EAST, 200e6) < -15, "an octave off resonance is heavily mismatched");
    }

    // ---- aperture antennas ------------------------------------------------------------------------------------

    @Test
    void dishGainFollowsApertureFormula() {
        // G = 0.55 (pi D / lambda)^2: 1 m dish at 10 GHz is about 37.8 dBi
        assertEquals(37.8, dish(1.0).peakAt(10e9), 0.05);
        assertEquals(37.8, dish(1.0).gainDbi(EAST, 10e9), 0.05);
    }

    @Test
    void dishGainRisesSixDbPerDoublingOfSizeOrFrequency() {
        double g = dish(1.0).peakAt(5e9);
        assertEquals(6.0206, dish(2.0).peakAt(5e9) - g, 1e-6);
        assertEquals(6.0206, dish(1.0).peakAt(10e9) - g, 1e-6);
        // dishes are not resonant, so there is no mismatch loss far from f0
        assertEquals(dish(1.0).peakAt(2e9), dish(1.0).gainDbi(EAST, 2e9), 1e-9);
    }

    @Test
    void helixGainIsCapped() {
        Radiator small = new Radiator(Kind.HELIX, 1.2e9, 0.5, 0, 0, EAST, 0, 15, 0.25, 4, 0);
        Radiator huge = new Radiator(Kind.HELIX, 1.2e9, 0.5, 0, 0, EAST, 0, 15, 0.25, 10_000, 0);
        assertTrue(small.peakAt(1.2e9) > 0);
        assertEquals(20.0, huge.peakAt(1.2e9), 1e-9, "helix gain is clamped to 100 (20 dBi)");
    }

    @Test
    void patchArrayGainsThreeDbPerDoubling() {
        Radiator one = new Radiator(Kind.PATCH, 2.4e9, 0.05, 7, 0, EAST, 0, 15, 0, 1, 0);
        Radiator four = new Radiator(Kind.PATCH, 2.4e9, 0.05, 7, 0, EAST, 0, 15, 0, 4, 0);
        assertEquals(7.0, one.peakAt(2.4e9), 1e-9);
        assertEquals(13.0, four.peakAt(2.4e9), 1e-9);
    }

    @Test
    void phasedArrayGrowsWithPanelCount() {
        Radiator a = new Radiator(Kind.ARRAY, 3e9, 1, 0, 0, EAST, 0, 25, 0, 4, 0);
        Radiator b = new Radiator(Kind.ARRAY, 3e9, 1, 0, 0, EAST, 0, 25, 0, 16, 0);
        assertEquals(6.0206, b.peakAt(3e9) - a.peakAt(3e9), 1e-6);
    }

    // ---- omnidirectional radiators ----------------------------------------------------------------------------

    @Test
    void omniIsUniformInAzimuth() {
        Radiator m = omni(Kind.MONOPOLE, 146e6, 5.15, 4);
        double g = m.gainDbi(EAST, 146e6);
        for (int deg = 0; deg < 360; deg += 30) {
            assertEquals(g, m.gainDbi(atAngleFromEast(deg), 146e6), 1e-9);
        }
    }

    @Test
    void omniHasANullOverheadAndPeaksAtTheHorizon() {
        Radiator m = omni(Kind.MONOPOLE, 146e6, 5.15, 4);
        double horizon = m.gainDbi(EAST, 146e6);
        assertEquals(5.15, horizon, 1e-9);
        assertTrue(m.gainDbi(new Vec3(1, 1, 0).normalize(), 146e6) < horizon);
        assertEquals(horizon - 40, m.gainDbi(UP, 146e6), 1e-9, "overhead gain hits the -40 dB pattern floor");
    }

    @Test
    void monopoleRadialsReduceLossBelowTheHorizon() {
        Vec3 slightlyDown = new Vec3(1, -0.2, 0).normalize();
        double withRadials = omni(Kind.MONOPOLE, 146e6, 5.15, 4).gainDbi(slightlyDown, 146e6);
        double without = omni(Kind.MONOPOLE, 146e6, 5.15, 0).gainDbi(slightlyDown, 146e6);
        assertTrue(without > withRadials, "radials shield the ground: less gain below the horizon");
        assertEquals(7.0, without - withRadials, 1e-9);
    }

    @Test
    void monopoleResonatesOnOddHarmonics() {
        Radiator m = omni(Kind.MONOPOLE, 50e6, 5.15, 4);
        assertEquals(5.15, m.gainDbi(EAST, 50e6), 1e-9);
        // 3/4 wave at 3x f0: matched again, with a little extra gain
        assertEquals(5.15 + 1.6, m.gainDbi(EAST, 150e6), 1e-9);
        assertTrue(m.gainDbi(EAST, 100e6) < 5.15 - 10, "even harmonics are badly mismatched");
    }

    @Test
    void shortWhipLosesFortyDbPerDecadeBelowResonance() {
        AntennaSpec w = AntennaSpec.whip(Vec3.ZERO);
        assertTrue(w.isFallback);
        assertEquals(1, w.radiators.size());
        double atF0 = w.gainDbi(EAST, 150e6);
        assertEquals(2.1 - 2.5, atF0, 1e-9);
        assertEquals(atF0, w.gainDbi(EAST, 450e6), 1e-9, "no mismatch above the quarter-wave frequency");
        assertEquals(atF0 - 12.041, w.gainDbi(EAST, 75e6), 1e-3);
        assertEquals(atF0 - 40, w.gainDbi(EAST, 1e6), 1e-9, "mismatch is capped at 40 dB");
    }

    @Test
    void loopHasNullsAlongItsAxis() {
        Radiator loop = new Radiator(Kind.LOOP, 7e6, 0.05, 1.8, 0, NORTH, 0, 0, 1, 1, 0);
        assertEquals(1.8, loop.gainDbi(EAST, 7e6), 1e-9);
        assertEquals(1.8, loop.gainDbi(UP, 7e6), 1e-9);
        assertEquals(1.8 - 30, loop.gainDbi(NORTH, 7e6), 1e-9);
        assertEquals(1.8 - 30, loop.gainDbi(new Vec3(0, 0, 1), 7e6), 1e-9);
        assertEquals(90.0, loop.beamwidthDeg(7e6));
        AntennaSpec s = new AntennaSpec();
        s.radiators.add(loop);
        assertEquals(1.8, s.peakGainDbi(7e6), 1e-9, "peak gain is taken in the loop plane, not along the axis");
    }

    @Test
    void omniBeamwidthAndHalfAngle() {
        Radiator m = omni(Kind.MONOPOLE, 146e6, 5.15, 4);
        assertEquals(360.0, m.beamwidthDeg(146e6));
        assertEquals(Math.PI, m.halfAngleRad(146e6, 3));
    }

    @Test
    void elevationExponentMatchesKnownDirectivities() {
        // D = 2 / integral cos^(p+1): p = 2 -> 1.5, p = 3 -> 16/(3 pi) = 1.698, p = 4 -> 1.875
        assertEquals(1.0, AntennaSpec.solveElevationExponent(1.0), 1e-9);
        assertEquals(1.0, AntennaSpec.solveElevationExponent(1.5), 1e-9);
        assertEquals(3.0, AntennaSpec.solveElevationExponent(16 / (3 * Math.PI)), 1e-3);
        assertEquals(4.0, AntennaSpec.solveElevationExponent(1.875), 1e-3);
        assertTrue(AntennaSpec.solveElevationExponent(10) > AntennaSpec.solveElevationExponent(3));
    }

    // ---- ground dipole (ELF to VLF) ---------------------------------------------------------------------------

    private static Radiator groundDipole(double lengthM) {
        // as built by AntennaAssembly: f0 is the ~30 kHz efficiency limit, 3 dB electrode loss, omnidirectional
        return new Radiator(Kind.GROUND_DIPOLE, 30e3, 1, 0, 3.0, null, 0, 0, lengthM, 1, 0);
    }

    @Test
    void groundDipoleGainIsReferencedToAOneKilometreLine() {
        assertEquals(-42.0, groundDipole(1_000).peakAt(100), 1e-9);
        assertEquals(-42.0 - 3.0, groundDipole(1_000).gainDbi(EAST, 100), 1e-9, "electrode loss is subtracted");
        assertEquals(-2.0, groundDipole(100_000).peakAt(100), 1e-9, "a 100 km line gets close to 0 dBi");
    }

    @Test
    void groundDipoleGainRisesTwentyDbPerDecadeOfLength() {
        assertEquals(20.0, groundDipole(10_000).peakAt(76) - groundDipole(1_000).peakAt(76), 1e-9);
        assertEquals(6.0206, groundDipole(2_000).peakAt(76) - groundDipole(1_000).peakAt(76), 1e-3);
    }

    @Test
    void groundDipoleGainRisesTwentyDbPerDecadeOfFrequency() {
        assertEquals(20.0, groundDipole(1_000).peakAt(1_000) - groundDipole(1_000).peakAt(100), 1e-9);
        assertEquals(-22.0, groundDipole(1_000).peakAt(1_000), 1e-9);
    }

    @Test
    void groundDipoleGainIsClampedAtBothEnds() {
        assertEquals(2.0, groundDipole(1e6).peakAt(100), 1e-9, "very long lines are capped at 2 dBi");
        assertEquals(groundDipole(1.0).peakAt(100), groundDipole(0.0).peakAt(100), 1e-9, "length is floored at 1 m");
        assertEquals(-102.0, groundDipole(0.0).peakAt(100), 1e-9);
    }

    @Test
    void groundDipoleIsFlatBelowItsLimitAndFallsOffAbove() {
        Radiator g = groundDipole(10_000);
        double atLimit = g.gainDbi(EAST, 30e3);
        assertEquals(atLimit, g.gainDbi(EAST, 3), 1e-9, "no mismatch anywhere in ELF");
        assertEquals(atLimit, g.gainDbi(EAST, 10e3), 1e-9);
        // 30 dB per decade above the limit, capped at 60 dB
        assertEquals(atLimit - 30, g.gainDbi(EAST, 300e3), 1e-9);
        assertEquals(atLimit - 60, g.gainDbi(EAST, 3e6), 1e-9);
        assertEquals(atLimit - 60, g.gainDbi(EAST, 146e6), 1e-9);
    }

    @Test
    void groundDipoleIsOmnidirectionalInAzimuth() {
        Radiator g = groundDipole(10_000);
        double east = g.gainDbi(EAST, 100);
        for (int deg = 0; deg < 360; deg += 45) assertEquals(east, g.gainDbi(atAngleFromEast(deg), 100), 1e-9);
        assertEquals(360.0, g.beamwidthDeg(100));
        assertTrue(g.gainDbi(UP, 100) < east);
    }

    @Test
    void groundDipoleBeatsAWhipAtElf() {
        AntennaSpec ground = new AntennaSpec();
        ground.radiators.add(groundDipole(10_000));
        AntennaSpec whip = AntennaSpec.whip(Vec3.ZERO);
        assertTrue(ground.gainDbi(EAST, 76) > whip.gainDbi(EAST, 76) + 10);
        assertTrue(whip.gainDbi(EAST, 146e6) > ground.gainDbi(EAST, 146e6));
    }

    // ---- assemblies -------------------------------------------------------------------------------------------

    @Test
    void assemblyUsesTheBestRadiatorForEachFrequency() {
        AntennaSpec s = new AntennaSpec();
        s.radiators.add(yagi(146e6, 0.1, 10, 20));
        s.radiators.add(yagi(440e6, 0.1, 12, 20));
        assertEquals(10.0, s.gainDbi(EAST, 146e6), 1e-9);
        assertEquals(12.0, s.gainDbi(EAST, 440e6), 1e-9);
        assertEquals(12.0, s.peakGainDbi(440e6), 1e-9);
    }

    @Test
    void emptyAssemblyIsEffectivelyDeaf() {
        assertEquals(-90.0, new AntennaSpec().gainDbi(EAST, 146e6), 1e-9);
        assertEquals(-90.0, new AntennaSpec().peakGainDbi(146e6), 1e-9);
    }

    @Test
    void coaxLossGrowsWithLengthAndSqrtFrequency() {
        AntennaSpec s = new AntennaSpec();
        assertEquals(0.0, s.feedLossDb(146e6), 1e-12);
        s.coax = 10;
        assertEquals(0.3, s.feedLossDb(100e6), 1e-12);
        assertEquals(0.6, s.feedLossDb(400e6), 1e-12);
        assertEquals(0.03, s.feedLossDb(10e3), 1e-12, "below 1 MHz the loss is clamped to its 1 MHz value");
        s.radiators.add(yagi(100e6, 0.1, 10, 20));
        assertEquals(10.0 - 0.3, s.gainDbi(EAST, 100e6), 1e-9);
    }

    @Test
    void radiatorLossIsSubtractedFromGain() {
        Radiator lossy = new Radiator(Kind.YAGI, 146e6, 0.1, 10, 1.5, EAST, 0, 20, 2, 6, 0);
        assertEquals(8.5, lossy.gainDbi(EAST, 146e6), 1e-9);
    }
}
