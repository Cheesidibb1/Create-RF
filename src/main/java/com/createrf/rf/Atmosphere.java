package com.createrf.rf;

import com.createrf.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Weather, clouds, gases and the ionosphere as seen by radio waves. */
public final class Atmosphere {
    private Atmosphere() {}

    /** 0 at night, 1 at midday, smooth through dawn and dusk. */
    public static double daylight(Level level) {
        double a = level.getSunAngle(1.0F);
        double h = Math.cos(a);
        double x = Mth.clamp(h * 2.0 + 0.3, 0.0, 1.0);
        return x * x * (3 - 2 * x);
    }

    public static double foF2Hz(Level level) {
        double d = daylight(level);
        return 1e6 * Mth.lerp(d, Config.FOF2_NIGHT_MHZ.get(), Config.FOF2_DAY_MHZ.get());
    }

    public static double f2HeightM() {
        return Config.F2_HEIGHT_KM.get() * 1000.0;
    }

    /** D-layer absorption for a hop at the given secant of the incidence angle. */
    public static double dLayerAbsorptionDb(Level level, double hz, double secPhi) {
        double mhz = hz / 1e6;
        double d = daylight(level);
        double a0 = 8.0 + 140.0 * Math.pow(d, 0.75);
        return a0 * secPhi / Math.pow(mhz + 1.5, 2.0);
    }

    // ---- gases ------------------------------------------------------------------------------------------------

    /** Sea-level dry air + water vapour absorption in dB/km (simplified ITU-R P.676 line shapes). */
    public static double gasDbPerKm(double hz) {
        double f = hz / 1e9;
        if (f < 1) return 0.005;
        double o2 = 0.007 + 0.0006 * f
                + 14.5 * Math.exp(-Math.pow((f - 60.0) / 3.2, 2))
                + 1.8 * Math.exp(-Math.pow((f - 118.75) / 1.2, 2));
        double h2o = 0.0001 * f * f + 0.18 * Math.exp(-Math.pow((f - 22.235) / 2.3, 2))
                + 0.55 * Math.exp(-Math.pow((f - 183.31) / 4.0, 2));
        return o2 + h2o;
    }

    /** Rain specific attenuation, ITU-R P.838 power law, rain rate in mm/h. */
    public static double rainDbPerKm(double hz, double mmPerHour) {
        if (mmPerHour <= 0) return 0;
        double f = Math.max(hz / 1e9, 0.01);
        double k, alpha;
        if (f <= 54) {
            k = 4.21e-5 * Math.pow(f, 2.42);
            alpha = f < 25 ? 1.41 * Math.pow(f, -0.0779) : 2.63 * Math.pow(f, -0.272);
        } else {
            k = 4.09e-2 * Math.pow(f, 0.699);
            alpha = 2.63 * Math.pow(f, -0.272);
        }
        return k * Math.pow(mmPerHour, alpha);
    }

    /** Cloud liquid water specific attenuation in dB/km for the given liquid water content (g/m3). */
    public static double cloudDbPerKm(double hz, double lwcGm3) {
        double f = Math.min(hz / 1e9, 300.0);
        return 0.0012 * f * f * lwcGm3;
    }

    // ---- precipitation ----------------------------------------------------------------------------------------

    /** Rain rate at a point in mm/h (snow counts as heavily reduced equivalent rain). */
    public static double rainRate(Level level, double x, double y, double z) {
        if (!level.isRaining()) return 0;
        BlockPos p = BlockPos.containing(x, y, z);
        if (!level.hasChunkAt(p)) return 0;
        if (y > Config.CLOUD_BASE_Y.get()) return 0;
        Biome.Precipitation pr = level.getBiome(p).value().getPrecipitationAt(p);
        double thunder = level.isThundering() ? 3.5 : 1.0;
        return switch (pr) {
            case RAIN -> 10.0 * thunder;
            case SNOW -> 1.2 * thunder;
            default -> 0.0;
        };
    }

    // ---- clouds -----------------------------------------------------------------------------------------------

    private static final double CELL = 12.0;

    private static double hash(long seed, int x, int z) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * (1.0 / (1L << 53));
    }

    private static double valueNoise(long seed, double x, double z) {
        int x0 = Mth.floor(x), z0 = Mth.floor(z);
        double fx = x - x0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = hash(seed, x0, z0), b = hash(seed, x0 + 1, z0);
        double c = hash(seed, x0, z0 + 1), d = hash(seed, x0 + 1, z0 + 1);
        return Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
    }

    /** Fraction of sky covered right now (rises in rain and storms). */
    public static double cloudCoverage(Level level) {
        double c = Config.CLOUD_COVERAGE.get();
        c += 0.35 * level.getRainLevel(1.0F);
        c += 0.2 * level.getThunderLevel(1.0F);
        return Mth.clamp(c, 0.0, 1.0);
    }

    /**
     * Liquid water content (g/m3) of the cloud at a world position, 0 if clear. The cloud field is a
     * deterministic cell pattern on vanilla's 12-block grid that drifts with the vanilla scroll speed, so it
     * can be evaluated on the server with no client texture.
     */
    public static double cloudLwc(Level level, double x, double y, double z) {
        int base = Config.CLOUD_BASE_Y.get();
        if (y < base || y > base + Config.CLOUD_THICKNESS.get()) return 0;
        double drift = level.getGameTime() * 0.03;
        double cx = (x - drift) / CELL;
        double cz = z / CELL;
        int ix = Mth.floor(cx), iz = Mth.floor(cz);
        long seed = 0x5EEDL;
        double n = 0.6 * valueNoise(seed, ix * 0.22, iz * 0.22) + 0.3 * valueNoise(seed + 7, ix * 0.5, iz * 0.5)
                + 0.1 * hash(seed + 13, ix, iz);
        double cover = cloudCoverage(level);
        if (n > 1.0 - cover * 0.95) {
            double storm = level.getRainLevel(1.0F) * 0.4 + level.getThunderLevel(1.0F) * 0.4;
            return 0.3 + storm;
        }
        return 0;
    }
}
