package com.createrf;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.DoubleValue METERS_PER_BLOCK;
    public static final ModConfigSpec.EnumValue<EarthMode> EARTH_MODE;
    public static final ModConfigSpec.BooleanValue EARTH_CURVATURE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> EARTH_MOD_IDS;
    public static final ModConfigSpec.IntValue MAX_PATH_BLOCKS;
    public static final ModConfigSpec.BooleanValue REQUIRE_ENERGY;
    public static final ModConfigSpec.IntValue CLOUD_BASE_Y;
    public static final ModConfigSpec.IntValue CLOUD_THICKNESS;
    public static final ModConfigSpec.DoubleValue CLOUD_COVERAGE;
    public static final ModConfigSpec.DoubleValue RX_NOISE_FIGURE_DB;
    public static final ModConfigSpec.DoubleValue FOF2_DAY_MHZ;
    public static final ModConfigSpec.DoubleValue FOF2_NIGHT_MHZ;
    public static final ModConfigSpec.DoubleValue F2_HEIGHT_KM;
    public static final ModConfigSpec.BooleanValue MULTIPATH;
    public static final ModConfigSpec.BooleanValue ENTITY_INTERACTION;
    public static final ModConfigSpec.BooleanValue FRAME_INTERACTION;
    public static final ModConfigSpec.BooleanValue GARBLE_TEXT;
    public static final ModConfigSpec.IntValue MAX_RECEIVERS;
    public static final ModConfigSpec.IntValue WALKIE_MAX_WATTS;
    public static final ModConfigSpec.IntValue RADIO_MAX_WATTS;
    public static final ModConfigSpec.DoubleValue WALKIE_MIN_MHZ;
    public static final ModConfigSpec.DoubleValue WALKIE_MAX_MHZ;
    public static final ModConfigSpec.IntValue RADAR_MAX_RANGE_BLOCKS;

    public static final ModConfigSpec.BooleanValue CHAT_PROXIMITY;
    public static final ModConfigSpec.DoubleValue CHAT_CLEAR_RANGE;
    public static final ModConfigSpec.DoubleValue CHAT_MAX_RANGE;

    public enum EarthMode { AUTO, ON, OFF }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("scale");
        METERS_PER_BLOCK = b.comment("How many real metres one block of distance represents for RF purposes.",
                "1.0 = true scale. Earth-terrain mods may override this automatically.")
                .defineInRange("metersPerBlock", 1.0, 0.001, 100000.0);
        EARTH_MODE = b.comment("Earth platform mode: models earth curvature and real-distance ionospheric skywave.",
                "AUTO enables it when a known real-world-terrain mod is installed.")
                .defineEnum("earthMode", EarthMode.AUTO);
        EARTH_CURVATURE = b.comment("Apply earth bulge / radio horizon to line-of-sight links while earth mode is active.")
                .define("earthCurvature", true);
        EARTH_MOD_IDS = b.comment("Mod ids that trigger earth mode in AUTO.")
                .defineListAllowEmpty("earthModIds", List.of("tellus", "terrarium_expanded", "earthwoven", "real_earth",
                        "trueearth", "vanilla_earth", "tfc_real_world", "earthworks", "terra_vita"), () -> "", o -> o instanceof String);
        MAX_PATH_BLOCKS = b.comment("Longest straight-line distance (blocks) for which terrain is sampled. Beyond it only ground, sky and waveguide modes are evaluated.")
                .defineInRange("maxPathBlocks", 8192, 64, 65536);
        b.pop();

        b.push("sky");
        CLOUD_BASE_Y = b.defineInRange("cloudBaseY", 192, -64, 2048);
        CLOUD_THICKNESS = b.defineInRange("cloudThickness", 4, 1, 256);
        CLOUD_COVERAGE = b.comment("Fraction of sky covered by clouds in fair weather (rises with rain).")
                .defineInRange("cloudCoverage", 0.45, 0.0, 1.0);
        FOF2_DAY_MHZ = b.defineInRange("foF2DayMHz", 9.5, 1.0, 30.0);
        FOF2_NIGHT_MHZ = b.defineInRange("foF2NightMHz", 3.8, 0.5, 30.0);
        F2_HEIGHT_KM = b.defineInRange("f2HeightKm", 300.0, 100.0, 600.0);
        b.pop();

        b.push("simulation");
        MULTIPATH = b.comment("Compute coherent specular reflections (ground, walls, contraptions, entities).")
                .define("multipath", true);
        ENTITY_INTERACTION = b.comment("Entities absorb and reflect RF.").define("entityInteraction", true);
        FRAME_INTERACTION = b.comment("Sable sub-levels and Create contraptions absorb and reflect RF.").define("frameInteraction", true);
        RX_NOISE_FIGURE_DB = b.defineInRange("receiverNoiseFigureDb", 6.0, 0.0, 40.0);
        MAX_RECEIVERS = b.comment("Max receivers evaluated per transmission.").defineInRange("maxReceivers", 96, 1, 4096);
        GARBLE_TEXT = b.comment("Corrupt received text when the SNR is marginal.").define("garbleText", true);
        b.pop();

        b.push("devices");
        REQUIRE_ENERGY = b.comment("Radios and radars consume FE.").define("requireEnergy", true);
        WALKIE_MAX_WATTS = b.defineInRange("walkieMaxWatts", 5, 1, 100);
        WALKIE_MIN_MHZ = b.comment("Lowest frequency (MHz) a walkie-talkie can tune. A handheld has no room for the antenna or coil needed below this.")
                .defineInRange("walkieMinMHz", 26.0, 0.000003, 300000.0);
        WALKIE_MAX_MHZ = b.comment("Highest frequency (MHz) a walkie-talkie can tune. Must be above walkieMinMHz.")
                .defineInRange("walkieMaxMHz", 1000.0, 0.000003, 300000.0);
        RADIO_MAX_WATTS = b.defineInRange("radioMaxWatts", 1000, 1, 100000);
        RADAR_MAX_RANGE_BLOCKS = b.defineInRange("radarMaxRangeBlocks", 1024, 32, 8192);
        b.pop();

        b.push("chat");
        CHAT_PROXIMITY = b.comment("Realistic chat: normal chat only carries by voice (clear within clearRange, blurred out to maxRange, ALL CAPS shouts",
                "carry twice as far, walls blur it, wool blocks it). Beyond that players need radios and antennas to talk.")
                .define("proximityChat", true);
        CHAT_CLEAR_RANGE = b.comment("Blocks within which chat is perfectly clear.").defineInRange("clearRange", 8.0, 1.0, 256.0);
        CHAT_MAX_RANGE = b.comment("Blocks beyond which chat is not heard at all.").defineInRange("maxRange", 48.0, 2.0, 512.0);
        b.pop();

        SPEC = b.build();
    }

    private Config() {}
}
