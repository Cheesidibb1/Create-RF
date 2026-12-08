package com.createrf.rf;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RfMaterialTest {
    @Test
    void airIsTransparent() {
        for (double hz : new double[] {1e3, 7e6, 146e6, 2.4e9, 60e9}) {
            assertEquals(0.0, RfMaterial.AIR.attenuationDbPerMetre(hz), 1e-12);
        }
    }

    @Test
    void seaWaterSkinDepthMatchesGoodConductorFormula() {
        // good conductor: alpha = sqrt(pi f mu0 sigma) Np/m; 10 kHz in sea water ~ 0.397 Np/m ~ 3.45 dB/m
        double hz = 10e3;
        double alpha = Math.sqrt(Math.PI * hz * Rf.MU0 * RfMaterial.SEA_WATER.sigma());
        assertEquals(alpha * 8.686, RfMaterial.SEA_WATER.attenuationDbPerMetre(hz), alpha * 8.686 * 0.01);
    }

    @Test
    void lowerFrequenciesPenetrateSeaWaterAndRock() {
        assertTrue(RfMaterial.SEA_WATER.attenuationDbPerMetre(100) < RfMaterial.SEA_WATER.attenuationDbPerMetre(10e3));
        assertTrue(RfMaterial.SEA_WATER.attenuationDbPerMetre(10e3) < RfMaterial.SEA_WATER.attenuationDbPerMetre(10e6));
        assertTrue(RfMaterial.ROCK.attenuationDbPerMetre(10e3) < RfMaterial.ROCK.attenuationDbPerMetre(1e9));
        assertTrue(RfMaterial.SEA_WATER.attenuationDbPerMetre(1e6) > RfMaterial.FRESH_WATER.attenuationDbPerMetre(1e6));
    }

    @Test
    void attenuationIsCapped() {
        assertEquals(400.0, RfMaterial.METAL.attenuationDbPerMetre(146e6), 1e-9);
    }

    @Test
    void scatteringAddsLossAboveAGigahertz() {
        RfMaterial noScatter = new RfMaterial("x", RfMaterial.FOLIAGE.epsR(), RfMaterial.FOLIAGE.sigma(), 0.5, 0);
        double extra = RfMaterial.FOLIAGE.attenuationDbPerMetre(4e9) - noScatter.attenuationDbPerMetre(4e9);
        assertEquals(0.3 * Math.sqrt(4.0), extra, 1e-9);
    }

    @Test
    void conductorClassification() {
        assertTrue(RfMaterial.METAL.isConductor());
        assertFalse(RfMaterial.SEA_WATER.isConductor());
        assertFalse(RfMaterial.AIR.isConductor());
    }

    @Test
    void lossTangentFallsWithFrequency() {
        double hz = 1e6;
        assertEquals(RfMaterial.SOIL.sigma() / (2 * Math.PI * hz * Rf.EPS0 * RfMaterial.SOIL.epsR()),
                RfMaterial.SOIL.lossTangent(hz), 1e-12);
        assertTrue(RfMaterial.SOIL.lossTangent(1e9) < RfMaterial.SOIL.lossTangent(1e6));
    }

    // ---- Fresnel reflection -----------------------------------------------------------------------------------

    @Test
    void grazingIncidenceReflectsAlmostEverything() {
        for (boolean vertical : new boolean[] {true, false}) {
            Cx g = RfMaterial.SOIL.reflection(146e6, 1e-4, vertical);
            assertEquals(1.0, g.abs(), 0.01, "vertical=" + vertical);
            assertEquals(Math.PI, Math.abs(g.arg()), 0.05, "grazing reflection inverts phase, vertical=" + vertical);
        }
    }

    @Test
    void metalIsAnAlmostPerfectMirror() {
        for (double graze : new double[] {0.1, 0.5, Math.PI / 2}) {
            assertEquals(1.0, RfMaterial.METAL.reflection(10e6, graze, false).abs(), 1e-3);
            assertEquals(1.0, RfMaterial.METAL.reflection(10e6, graze, true).abs(), 1e-3);
        }
    }

    @Test
    void verticalPolarisationVanishesAtTheBrewsterAngle() {
        RfMaterial glass = RfMaterial.GLASS;
        double brewster = Math.atan(1 / Math.sqrt(glass.epsR())); // grazing angle
        double vAtBrewster = glass.reflection(1e9, brewster, true).abs();
        assertTrue(vAtBrewster < 0.01, "vertical |Gamma| at Brewster was " + vAtBrewster);
        assertTrue(glass.reflection(1e9, brewster, false).abs() > 0.4, "horizontal does not have a Brewster null");
        assertTrue(glass.reflection(1e9, brewster * 0.5, true).abs() > vAtBrewster);
        assertTrue(glass.reflection(1e9, brewster * 1.5, true).abs() > vAtBrewster);
    }

    @Test
    void normalIncidenceMatchesTheDielectricFormula() {
        // |Gamma| = (sqrt(eps) - 1) / (sqrt(eps) + 1) for a low-loss dielectric at normal incidence
        RfMaterial ice = RfMaterial.ICE;
        double n = Math.sqrt(ice.epsR());
        double expected = (n - 1) / (n + 1);
        assertEquals(expected, ice.reflection(100e6, Math.PI / 2, false).abs(), 1e-3);
        assertEquals(expected, ice.reflection(100e6, Math.PI / 2, true).abs(), 1e-3);
    }

    @Test
    void roughSurfacesScatterAwayTheSpecularReflection() {
        // Rayleigh roughness: soil (0.3 m RMS) is a mirror at HF and almost diffuse at 10 GHz
        double hf = RfMaterial.SOIL.reflection(7e6, Math.PI / 2, false).abs();
        double shf = RfMaterial.SOIL.reflection(10e9, Math.PI / 2, false).abs();
        assertTrue(hf > 0.5);
        assertTrue(shf < 1e-6);
    }
}
