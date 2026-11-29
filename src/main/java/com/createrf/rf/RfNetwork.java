package com.createrf.rf;

import com.createrf.Config;
import com.createrf.compat.Frames;
import com.createrf.item.WalkieTalkieItem;
import com.createrf.settings.RadioSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side radio fabric: registered receivers, in-flight transmissions and the activity log the spectrum
 * analyzer reads. Every delivery runs the full {@link Propagation} model between the two antennas.
 */
public final class RfNetwork {
    private RfNetwork() {}

    /** Anything that can hear a transmission. */
    public interface Receiver {
        ServerLevel rxLevel();
        AntennaSpec rxAntenna();
        RadioSettings rxSettings();
        boolean canReceive();
        Object rxToken();
        /** Extra frequencies this receiver also listens on (a multi-band relay); empty for ordinary radios. */
        default java.util.List<Double> extraListenHz() { return java.util.List.of(); }
        void deliver(Transmission tx, LinkResult link, String text, boolean clean);
    }

    public record Transmission(Object origin, String callsign, ServerLevel level, AntennaSpec ant, Vec3 pos,
                               double hz, Mode mode, double watts, long tick) {}

    public record Activity(Vec3 pos, AntennaSpec ant, double hz, Mode mode, double watts, long endTick, Object origin) {}

    private static final Map<ResourceKey<Level>, Set<Receiver>> BLOCK_RECEIVERS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Deque<Activity>> ACTIVITY = new ConcurrentHashMap<>();

    public static void register(Receiver r) {
        BLOCK_RECEIVERS.computeIfAbsent(r.rxLevel().dimension(), k -> ConcurrentHashMap.newKeySet()).add(r);
    }

    public static void unregister(Receiver r) {
        Set<Receiver> s = BLOCK_RECEIVERS.get(r.rxLevel().dimension());
        if (s != null) s.remove(r);
    }

    public static void clearAll() {
        BLOCK_RECEIVERS.clear();
        ACTIVITY.clear();
    }

    public static List<Activity> activity(ServerLevel level) {
        Deque<Activity> d = ACTIVITY.get(level.dimension());
        if (d == null) return List.of();
        long now = level.getGameTime();
        List<Activity> out = new ArrayList<>();
        synchronized (d) {
            d.removeIf(a -> a.endTick < now);
            out.addAll(d);
        }
        return out;
    }

    // ---- walkie receivers -------------------------------------------------------------------------------------

    private static final class WalkieReceiver implements Receiver {
        final ServerPlayer player;
        final ItemStack stack;

        WalkieReceiver(ServerPlayer player, ItemStack stack) {
            this.player = player;
            this.stack = stack;
        }

        @Override public ServerLevel rxLevel() { return player.serverLevel(); }
        @Override public AntennaSpec rxAntenna() { return AntennaSpec.whip(player.getEyePosition().add(0, -0.2, 0)); }
        @Override public RadioSettings rxSettings() { return WalkieTalkieItem.settings(stack); }
        @Override public boolean canReceive() { return WalkieTalkieItem.settings(stack).listening() && WalkieTalkieItem.hasPower(stack); }
        @Override public Object rxToken() { return player.getUUID(); }
        @Override public void deliver(Transmission tx, LinkResult link, String text, boolean clean) {
            player.sendSystemMessage(format(tx, link, text, clean));
        }
    }

    // ---- transmit ---------------------------------------------------------------------------------------------

    /** Sends a text transmission. Returns how many receivers decoded it. */
    public static int transmit(Transmission tx, String text) {
        if (!Band.inSpectrum(tx.hz) || !tx.mode.fitsOn(tx.hz)) return 0;
        text = text.length() > 256 ? text.substring(0, 256) : text;
        long end = tx.tick + 100 + text.length() * 2L;
        ACTIVITY.computeIfAbsent(tx.level.dimension(), k -> new ArrayDeque<>());
        Deque<Activity> log = ACTIVITY.get(tx.level.dimension());
        synchronized (log) {
            log.add(new Activity(tx.ant.phaseCentre, tx.ant, tx.hz, tx.mode, tx.watts, end, tx.origin));
            while (log.size() > 256) log.poll();
        }

        List<Receiver> candidates = new ArrayList<>();
        Set<Receiver> blocks = BLOCK_RECEIVERS.get(tx.level.dimension());
        if (blocks != null) candidates.addAll(blocks);
        for (ServerPlayer p : tx.level.players()) {
            Inventory inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.getItem() instanceof WalkieTalkieItem) candidates.add(new WalkieReceiver(p, s));
            }
        }
        record Cand(Receiver rx, AntennaSpec ant, double d2) {}
        List<Cand> sorted = new ArrayList<>(candidates.size());
        for (Receiver r : candidates) {
            AntennaSpec ra = r.rxAntenna();
            sorted.add(new Cand(r, ra, ra.phaseCentre.distanceToSqr(tx.pos)));
        }
        sorted.sort(Comparator.comparingDouble(Cand::d2));

        int delivered = 0, evaluated = 0;
        double mpb = WorldScale.metersPerBlock();
        for (Cand cand : sorted) {
            Receiver rx = cand.rx();
            if (evaluated >= Config.MAX_RECEIVERS.get()) break;
            if (rx.rxToken().equals(tx.origin) || !rx.canReceive()) continue;
            RadioSettings rs = rx.rxSettings();
            if (rs.mode() != tx.mode) continue;
            AntennaSpec rant = cand.ant();
            double doppler = dopplerHz(tx, rx, rant, mpb);
            double offset = Math.abs(tx.hz + doppler - rs.hz());
            for (double extra : rx.extraListenHz()) offset = Math.min(offset, Math.abs(tx.hz + doppler - extra));
            double halfWidth = tx.mode.bandwidthHz * 0.5;
            if (offset > tx.mode.bandwidthHz) continue; // adjacent channel: not even audible
            evaluated++;
            LinkResult link = Propagation.link(tx.level, tx.hz, tx.watts, tx.mode,
                    new Propagation.Endpoint(tx.ant.phaseCentre, tx.ant), new Propagation.Endpoint(rant.phaseCentre, rant));
            if (offset > halfWidth) {
                double penalty = 20 * (offset - halfWidth) / halfWidth;
                link.snrDb -= penalty;
                link.notes.add(String.format(Locale.ROOT, "off-channel by %.0f Hz (-%.1f dB)", offset, penalty));
            }
            if (Math.abs(doppler) > 1) link.notes.add(String.format(Locale.ROOT, "Doppler %+.1f Hz", doppler));
            double threshold = tx.mode.minSnrDb + rs.squelchDb();
            if (link.snrDb < threshold - 6) continue;
            boolean clean = link.snrDb >= threshold + 8 || !Config.GARBLE_TEXT.get();
            String heard = clean ? text : garble(text, link.snrDb, threshold, tx.level.random);
            rx.deliver(tx, link, heard, clean);
            delivered++;
        }
        return delivered;
    }

    private static double dopplerHz(Transmission tx, Receiver rx, AntennaSpec rant, double mpb) {
        Vec3 dir = rant.phaseCentre.subtract(tx.pos);
        double len = dir.length();
        if (len < 1e-3) return 0;
        dir = dir.scale(1 / len);
        Vec3 vt = Frames.velocity(tx.level, tx.pos);
        Vec3 vr = Frames.velocity(tx.level, rant.phaseCentre);
        double rel = (vt.subtract(vr)).dot(dir) * mpb; // positive: closing... sign: transmitter approaching raises f
        return tx.hz * rel / Rf.C;
    }

    public static String garble(String text, double snr, double threshold, RandomSource rnd) {
        double p = Mth.clamp((threshold + 8 - snr) / 14.0, 0, 0.9);
        StringBuilder sb = new StringBuilder(text.length());
        String noise = "#%&*?~^";
        for (char c : text.toCharArray()) {
            if (c == ' ' || rnd.nextDouble() >= p) sb.append(c);
            else if (rnd.nextDouble() < 0.35) sb.append('_');
            else sb.append(noise.charAt(rnd.nextInt(noise.length())));
        }
        return sb.toString();
    }

    public static MutableComponent format(Transmission tx, LinkResult link, String text, boolean clean) {
        int rgb = Band.of(tx.hz).color;
        MutableComponent head = Component.literal(String.format(Locale.ROOT, "[%s %s %s %+.0f dB] ",
                shortFreq(tx.hz), tx.mode.name(), link.sMeter(), link.snrDb)).withStyle(Style.EMPTY.withColor(rgb));
        String who = tx.callsign.isEmpty() ? "?" : tx.callsign;
        MutableComponent body = Component.literal("<" + who + "> ").withStyle(net.minecraft.ChatFormatting.WHITE)
                .append(Component.literal(text).withStyle(clean ? net.minecraft.ChatFormatting.GRAY : net.minecraft.ChatFormatting.DARK_GRAY));
        return head.append(body);
    }

    public static String shortFreq(double hz) {
        if (hz >= 1e9) return String.format(Locale.ROOT, "%.4fG", hz / 1e9);
        if (hz >= 1e6) return String.format(Locale.ROOT, "%.4fM", hz / 1e6);
        if (hz >= 1e3) return String.format(Locale.ROOT, "%.3fk", hz / 1e3);
        return String.format(Locale.ROOT, "%.1fHz", hz);
    }
}
