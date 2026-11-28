package com.createrf.command;

import com.createrf.Config;
import com.createrf.item.SpectrumAnalyzerItem;
import com.createrf.registry.ModRegistry;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.Atmosphere;
import com.createrf.rf.Band;
import com.createrf.rf.LinkResult;
import com.createrf.rf.Mode;
import com.createrf.rf.Propagation;
import com.createrf.rf.Rf;
import com.createrf.rf.WorldScale;
import com.createrf.settings.RadioSettings;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** /rf: spectrum reference, link budget calculator and world-scale controls. */
public final class RfCommands {
    private RfCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("rf")
                .then(Commands.literal("bands").executes(c -> bands(c.getSource())))
                .then(Commands.literal("info")
                        .then(Commands.argument("freq", StringArgumentType.word()).executes(c -> info(c.getSource(), StringArgumentType.getString(c, "freq")))))
                .then(Commands.literal("link")
                        .then(Commands.argument("from", Vec3Argument.vec3())
                                .then(Commands.argument("to", Vec3Argument.vec3())
                                        .then(Commands.argument("freq", StringArgumentType.word())
                                                .executes(c -> link(c.getSource(), Vec3Argument.getVec3(c, "from"), Vec3Argument.getVec3(c, "to"),
                                                        StringArgumentType.getString(c, "freq"), 5))
                                                .then(Commands.argument("watts", DoubleArgumentType.doubleArg(0.001, 1_000_000))
                                                        .executes(c -> link(c.getSource(), Vec3Argument.getVec3(c, "from"), Vec3Argument.getVec3(c, "to"),
                                                                StringArgumentType.getString(c, "freq"), DoubleArgumentType.getDouble(c, "watts"))))))))
                .then(Commands.literal("scale")
                        .executes(c -> scale(c.getSource(), Double.NaN, false))
                        .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(c -> scale(c.getSource(), Double.NaN, true)))
                        .then(Commands.argument("metersPerBlock", DoubleArgumentType.doubleArg(0.001, 100000)).requires(s -> s.hasPermission(2))
                                .executes(c -> scale(c.getSource(), DoubleArgumentType.getDouble(c, "metersPerBlock"), true))))
                .then(Commands.literal("analyzer")
                        .then(Commands.argument("freq", StringArgumentType.word()).executes(c -> analyzer(c.getSource(), StringArgumentType.getString(c, "freq"))))));
    }

    private static void say(CommandSourceStack s, String m) {
        s.sendSuccess(() -> Component.literal(m), false);
    }

    private static int bands(CommandSourceStack s) {
        say(s, "RF spectrum, 3 Hz - 300 GHz:");
        for (Band b : Band.values()) {
            s.sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "%-3s %-26s lambda %-10s %s", b.label, b.range(),
                    Rf.formatDistance(b.wavelengthAtCentre()), b.description)).withStyle(st -> st.withColor(b.color)), false);
        }
        return Band.values().length;
    }

    private static int info(CommandSourceStack s, String f) {
        double hz = Rf.parseHz(f);
        if (Double.isNaN(hz) || !Band.inSpectrum(hz)) {
            s.sendFailure(Component.literal("Frequency must be 3 Hz - 300 GHz, e.g. 146.52M, 7.1M, 9.4G"));
            return 0;
        }
        Band b = Band.of(hz);
        ServerLevel lvl = s.getLevel();
        double lam = Rf.wavelength(hz);
        say(s, String.format(Locale.ROOT, "%s  %s band  lambda %s  (1/4 wave %s, 1/2 wave %s)", Rf.formatHz(hz), b.label,
                Rf.formatDistance(lam), Rf.formatDistance(lam / 4), Rf.formatDistance(lam / 2)));
        say(s, b.description);
        StringBuilder modes = new StringBuilder("Usable modes: ");
        for (Mode m : Mode.values()) if (m.fitsOn(hz)) modes.append(m.name()).append(' ');
        say(s, modes.toString());
        say(s, String.format(Locale.ROOT, "Gas absorption %.3f dB/km | rain (10 mm/h) %.2f dB/km | cloud (0.5 g/m3) %.3f dB/km",
                Atmosphere.gasDbPerKm(hz), Atmosphere.rainDbPerKm(hz, 10), Atmosphere.cloudDbPerKm(hz, 0.5)));
        say(s, String.format(Locale.ROOT, "External noise %.1f dB above kT0 | critical freq foF2 now %s", Band.externalNoiseDb(hz), Rf.formatHz(Atmosphere.foF2Hz(lvl))));
        String[] mats = {"rock", "soil", "wood", "glass", "brick", "concrete", "foliage", "fresh_water", "sea_water", "metal"};
        com.createrf.rf.RfMaterial[] ms = {com.createrf.rf.RfMaterial.ROCK, com.createrf.rf.RfMaterial.SOIL, com.createrf.rf.RfMaterial.WOOD,
                com.createrf.rf.RfMaterial.GLASS, com.createrf.rf.RfMaterial.BRICK, com.createrf.rf.RfMaterial.CONCRETE, com.createrf.rf.RfMaterial.FOLIAGE,
                com.createrf.rf.RfMaterial.FRESH_WATER, com.createrf.rf.RfMaterial.SEA_WATER, com.createrf.rf.RfMaterial.METAL};
        StringBuilder sb = new StringBuilder("Loss through 1 block: ");
        for (int i = 0; i < ms.length; i++) sb.append(String.format(Locale.ROOT, "%s %.1f dB  ", mats[i], ms[i].attenuationDbPerMetre(hz)));
        say(s, sb.toString());
        return 1;
    }

    private static int link(CommandSourceStack s, Vec3 a, Vec3 b, String f, double watts) {
        double hz = Rf.parseHz(f);
        if (Double.isNaN(hz) || !Band.inSpectrum(hz)) {
            s.sendFailure(Component.literal("Bad frequency"));
            return 0;
        }
        Mode mode = Mode.NFM;
        for (Mode m : new Mode[]{Mode.NFM, Mode.AM, Mode.SSB, Mode.DATA, Mode.CW}) if (m.fitsOn(hz)) { mode = m; break; }
        AntennaSpec ta = AntennaSpec.whip(a), ra = AntennaSpec.whip(b);
        LinkResult r = Propagation.quick(s.getLevel(), hz, watts, mode, a, ta, b, ra);
        for (String line : r.describe()) say(s, line);
        say(s, String.format(Locale.ROOT, "%s decodes on %s (needs %.0f dB): %s", mode.name(), "whip-to-whip", mode.minSnrDb,
                r.decodable(mode) ? "YES" : "NO"));
        return 1;
    }

    private static int scale(CommandSourceStack s, double v, boolean set) {
        if (set) WorldScale.setOverride(v);
        say(s, String.format(Locale.ROOT, "RF scale: %.4f m/block | earth mode %s | curvature %s", WorldScale.metersPerBlock(),
                WorldScale.earth() ? "ON" : "off", WorldScale.curvature() ? "ON" : "off"));
        return 1;
    }

    private static int analyzer(CommandSourceStack s, String f) {
        double hz = Rf.parseHz(f);
        if (Double.isNaN(hz) || !Band.inSpectrum(hz)) return 0;
        if (s.getPlayer() == null) return 0;
        for (net.minecraft.world.InteractionHand h : net.minecraft.world.InteractionHand.values()) {
            ItemStack st = s.getPlayer().getItemInHand(h);
            if (st.getItem() instanceof SpectrumAnalyzerItem) {
                st.set(ModRegistry.RADIO_SETTINGS.get(), RadioSettings.DEFAULT.withHz(hz));
                say(s, "Analyzer centred on " + Rf.formatHz(hz));
                return 1;
            }
        }
        s.sendFailure(Component.literal("Hold a spectrum analyzer"));
        return 0;
    }
}
