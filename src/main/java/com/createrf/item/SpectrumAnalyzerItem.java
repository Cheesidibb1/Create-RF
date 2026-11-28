package com.createrf.item;

import com.createrf.registry.ModRegistry;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.Band;
import com.createrf.rf.LinkResult;
import com.createrf.rf.Mode;
import com.createrf.rf.Propagation;
import com.createrf.rf.Rf;
import com.createrf.rf.RfNetwork;
import com.createrf.settings.RadioSettings;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Handheld spectrum analyzer. Right-click for a trace around its centre frequency (taken from a walkie-talkie in
 * the other hand, or /rf analyzer). Sneak + right-click for a survey of every band from ELF to EHF.
 */
public class SpectrumAnalyzerItem extends Item {
    private static final String BARS = "▁▂▃▄▅▆▇█";

    public SpectrumAnalyzerItem(Properties props) {
        super(props);
    }

    public static double centre(ItemStack stack) {
        return stack.getOrDefault(ModRegistry.RADIO_SETTINGS.get(), RadioSettings.DEFAULT).hz();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        ServerLevel sl = sp.serverLevel();
        if (player.isShiftKeyDown()) {
            survey(sp, sl);
        } else {
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            double centre = other.getItem() instanceof WalkieTalkieItem ? WalkieTalkieItem.settings(other).hz() : centre(stack);
            trace(sp, sl, centre);
        }
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    /** Use on an antenna part or a radio: draw the beam of every directional antenna in that assembly. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        net.minecraft.world.level.Level level = ctx.getLevel();
        net.minecraft.core.BlockPos pos = ctx.getClickedPos();
        net.minecraft.world.level.block.state.BlockState st = level.getBlockState(pos);
        boolean antenna = st.getBlock() instanceof com.createrf.block.AntennaPartBlock || st.getBlock() instanceof com.createrf.block.RadioBlock;
        if (!antenna || ctx.getPlayer() == null || ctx.getPlayer().isShiftKeyDown()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(ctx.getPlayer() instanceof ServerPlayer sp)) return InteractionResult.PASS;
        double hz = centre(ctx.getItemInHand());
        if (level.getBlockEntity(pos) instanceof com.createrf.block.RadioBlockEntity rbe) hz = rbe.settings().hz();
        else {
            ItemStack other = sp.getOffhandItem().getItem() instanceof WalkieTalkieItem ? sp.getOffhandItem() : sp.getMainHandItem();
            if (other.getItem() instanceof WalkieTalkieItem) hz = WalkieTalkieItem.settings(other).hz();
        }
        AntennaSpec spec = com.createrf.rf.AntennaAssembly.scan(level, pos);
        List<com.createrf.net.RfPackets.Beam> beams = new java.util.ArrayList<>();
        int[] colors = {0x3AE880, 0xFFC83A, 0x3AC8FF, 0xFF6AA0};
        int i = 0;
        for (AntennaSpec.Radiator r : spec.radiators) {
            if (r.boresight() == null || r.kind() == AntennaSpec.Kind.LOOP) continue;
            double h3 = r.halfAngleRad(hz, 3), h10 = r.halfAngleRad(hz, 10);
            // radar apertures (dish, phased array) are drawn out to the radar's range so a pencil beam is visible
            boolean radar = (r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY) && hz >= 100e6;
            float len = radar ? (float) Math.min(com.createrf.rf.Radar.maxRange(), 256) : 40f;
            beams.add(new com.createrf.net.RfPackets.Beam(spec.phaseCentre.x, spec.phaseCentre.y, spec.phaseCentre.z,
                    r.boresight().x, r.boresight().y, r.boresight().z, (float) h3, (float) h10, len, radar ? 0xFF4040 : colors[i++ % colors.length]));
            sp.sendSystemMessage(Component.literal(String.format(Locale.ROOT,
                    "%s at %s: %.1f dBi peak, -3 dB beamwidth %.1f deg, -10 dB %.1f deg, front-to-back %.0f dB", r.kind(),
                    Rf.formatHz(hz), r.peakAt(hz), Math.toDegrees(h3) * 2, Math.toDegrees(h10) * 2, r.fbrDb())).withStyle(ChatFormatting.AQUA));
        }
        if (beams.isEmpty()) {
            sp.displayClientMessage(Component.literal("No directional antenna here (omnidirectional and loop antennas have no beam)"), true);
        } else {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new com.createrf.net.RfPackets.ShowBeams(beams));
            sp.displayClientMessage(Component.literal("Beam shown for 20 s: bright = -3 dB, faint = -10 dB (at " + Rf.formatHz(hz) + ")"), true);
        }
        return InteractionResult.CONSUME;
    }

    private static LinkResult measure(ServerLevel sl, ServerPlayer p, RfNetwork.Activity a) {
        AntennaSpec rx = AntennaSpec.whip(p.getEyePosition());
        return Propagation.link(sl, a.hz(), a.watts(), a.mode(), new Propagation.Endpoint(a.pos(), a.ant()),
                new Propagation.Endpoint(rx.phaseCentre, rx));
    }

    private static void trace(ServerPlayer p, ServerLevel sl, double centre) {
        int bins = 48;
        double span = Math.max(50_000, centre * 0.01);
        double lo = centre - span / 2, binW = span / bins;
        double floor = Propagation.noiseDbm(sl, centre, binW);
        double[] mw = new double[bins];
        List<RfNetwork.Activity> acts = RfNetwork.activity(sl);
        StringBuilder sig = new StringBuilder();
        for (RfNetwork.Activity a : acts) {
            if (a.hz() < lo || a.hz() >= lo + span) continue;
            LinkResult r = measure(sl, p, a);
            int b = (int) ((a.hz() - lo) / binW);
            mw[b] += Math.pow(10, r.rxDbm / 10.0);
            sig.append(String.format(Locale.ROOT, "  %s %s %.0f dBm (%s, %.1f dB SNR)\n", Rf.formatHz(a.hz()), a.mode().name(),
                    r.rxDbm, r.sMeter(), r.rxDbm - Propagation.noiseDbm(sl, a.hz(), a.mode().bandwidthHz)));
        }
        StringBuilder bar = new StringBuilder();
        for (double v : mw) {
            double dbm = Math.max(floor, 10 * Math.log10(Math.max(v, 1e-30)));
            int idx = (int) Math.round((dbm - floor) / 70.0 * (BARS.length() - 1));
            bar.append(BARS.charAt(Math.max(0, Math.min(BARS.length() - 1, idx))));
        }
        p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "-- Analyzer %s +/- %s (%s) --",
                Rf.formatHz(centre), Rf.formatHz(span / 2), Band.of(centre).label)).withStyle(ChatFormatting.AQUA));
        p.sendSystemMessage(Component.literal(bar.toString()).withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(Component.literal(String.format(Locale.ROOT, "%s .. %s   noise floor %.1f dBm / %s bin",
                Rf.formatHz(lo), Rf.formatHz(lo + span), floor, Rf.formatHz(binW))).withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal(sig.length() == 0 ? "  no signals" : sig.toString().stripTrailing()).withStyle(ChatFormatting.WHITE));
    }

    private static void survey(ServerPlayer p, ServerLevel sl) {
        p.sendSystemMessage(Component.literal("-- Full RF spectrum survey, 3 Hz - 300 GHz --").withStyle(ChatFormatting.AQUA));
        List<RfNetwork.Activity> acts = RfNetwork.activity(sl);
        for (Band b : Band.values()) {
            double centre = Math.sqrt(b.minHz * b.maxHz);
            double floor = Propagation.noiseDbm(sl, centre, 1000);
            double best = -300;
            String who = "";
            int n = 0;
            for (RfNetwork.Activity a : acts) {
                if (a.hz() < b.minHz || a.hz() >= b.maxHz) continue;
                n++;
                LinkResult r = measure(sl, p, a);
                if (r.rxDbm > best) {
                    best = r.rxDbm;
                    who = Rf.formatHz(a.hz()) + " " + a.mode().name();
                }
            }
            String line = String.format(Locale.ROOT, "%-3s %-24s floor %6.1f dBm/kHz  %s", b.label, b.range(), floor,
                    n == 0 ? "quiet" : n + " sig, best " + who + String.format(Locale.ROOT, " %.0f dBm", best));
            p.sendSystemMessage(Component.literal(line).withStyle(style -> style.withColor(b.color)));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.createrf.analyzer").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.createrf.analyzer_beam").withStyle(ChatFormatting.DARK_GRAY));
    }
}
