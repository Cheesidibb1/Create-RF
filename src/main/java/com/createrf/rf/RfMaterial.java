package com.createrf.rf;

/**
 * Electromagnetic properties of a medium: relative permittivity, conductivity and surface roughness.
 * Attenuation and reflection are derived from first principles (lossy-dielectric propagation constant and
 * Fresnel coefficients), not from lookup tables per frequency.
 *
 * @param epsR      relative permittivity
 * @param sigma     conductivity in S/m
 * @param roughness RMS surface roughness in metres (Rayleigh criterion)
 * @param scatter   extra scattering loss in dB/m at 1 GHz (foliage, rubble, heterogeneous media), scales as sqrt(f)
 */
public record RfMaterial(String name, double epsR, double sigma, double roughness, double scatter) {
    public static final RfMaterial AIR = new RfMaterial("air", 1.0, 0.0, 0.0, 0.0);
    public static final RfMaterial METAL = new RfMaterial("metal", 1.0, 1.0e7, 0.01, 0.0);
    public static final RfMaterial ROCK = new RfMaterial("rock", 7.0, 0.004, 0.5, 1.0);
    public static final RfMaterial SOIL = new RfMaterial("soil", 15.0, 0.01, 0.3, 1.0);
    public static final RfMaterial SAND = new RfMaterial("sand", 3.0, 0.0002, 0.3, 0.3);
    public static final RfMaterial FRESH_WATER = new RfMaterial("fresh_water", 80.0, 0.01, 0.02, 0.0);
    public static final RfMaterial SEA_WATER = new RfMaterial("sea_water", 80.0, 4.0, 0.05, 0.0);
    public static final RfMaterial ICE = new RfMaterial("ice", 3.2, 1.0e-5, 0.01, 0.0);
    public static final RfMaterial SNOW = new RfMaterial("snow", 1.5, 1.0e-5, 0.1, 0.3);
    public static final RfMaterial WOOD = new RfMaterial("wood", 2.0, 0.0006, 0.05, 0.2);
    public static final RfMaterial GLASS = new RfMaterial("glass", 6.0, 1.0e-4, 0.001, 0.0);
    public static final RfMaterial BRICK = new RfMaterial("brick", 4.0, 0.003, 0.1, 0.3);
    public static final RfMaterial CONCRETE = new RfMaterial("concrete", 5.3, 0.01, 0.05, 0.5);
    public static final RfMaterial CLOTH = new RfMaterial("cloth", 1.6, 0.001, 0.05, 0.1);
    public static final RfMaterial FOLIAGE = new RfMaterial("foliage", 1.2, 0.0003, 0.5, 0.3);
    public static final RfMaterial TISSUE = new RfMaterial("tissue", 55.0, 0.9, 0.02, 0.0);
    public static final RfMaterial MAGMA = new RfMaterial("magma", 8.0, 0.5, 0.2, 0.0);

    public boolean isConductor() {
        return sigma > 1.0e5;
    }

    /** Loss tangent sigma / (omega * eps0 * epsR). */
    public double lossTangent(double hz) {
        return sigma / (2 * Math.PI * hz * Rf.EPS0 * epsR);
    }

    /** Field attenuation through the medium in dB per metre. */
    public double attenuationDbPerMetre(double hz) {
        double w = 2 * Math.PI * hz;
        double tan = lossTangent(hz);
        double alpha = w * Math.sqrt(Rf.MU0 * Rf.EPS0 * epsR / 2.0) * Math.sqrt(Math.max(Math.sqrt(1 + tan * tan) - 1, 0));
        double db = alpha * 8.686;
        if (scatter > 0) db += scatter * Math.sqrt(hz / 1e9) * (hz > 1e9 ? 1.0 : 0.6);
        return Math.min(db, 400.0);
    }

    /**
     * Fresnel reflection coefficient from vacuum for a plane wave with the given grazing angle (radians above the
     * surface), including Rayleigh roughness damping.
     */
    public Cx reflection(double hz, double grazing, boolean vertical) {
        double s = Math.sin(grazing);
        double c2 = Math.cos(grazing) * Math.cos(grazing);
        Cx eps = new Cx(epsR, -sigma / (2 * Math.PI * hz * Rf.EPS0));
        Cx root = eps.sub(new Cx(c2, 0)).sqrt();
        Cx g;
        if (vertical) {
            Cx num = eps.mul(s).sub(root);
            Cx den = eps.mul(s).add(root);
            g = num.div(den);
        } else {
            Cx num = new Cx(s, 0).sub(root);
            Cx den = new Cx(s, 0).add(root);
            g = num.div(den);
        }
        double k = 2 * Math.PI / Rf.wavelength(hz);
        double phase = 2 * k * roughness * s;
        return g.mul(Math.exp(-0.5 * phase * phase));
    }
}
