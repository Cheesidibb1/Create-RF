package com.createrf.net;

import com.createrf.Config;
import com.createrf.CreateRF;
import com.createrf.block.RadioBlockEntity;
import com.createrf.block.TunerBlockEntity;
import com.createrf.client.ClientHooks;
import com.createrf.compat.Frames;
import com.createrf.item.WalkieTalkieItem;
import com.createrf.rf.AntennaAssembly;
import com.createrf.settings.RadioSettings;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class RfPackets {
    private RfPackets() {}

    /** kind 0 = block at pos, 1 = main hand walkie, 2 = off hand walkie. */
    public record Target(int kind, BlockPos pos) {
        public static final StreamCodec<ByteBuf, Target> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Target::kind, BlockPos.STREAM_CODEC, Target::pos, Target::new);
    }

    public record OpenScreen(Target target, RadioSettings settings, int energy, int capacity, int maxPower,
                            double minHz, double maxHz, String info)
            implements CustomPacketPayload {
        public static final Type<OpenScreen> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "open_screen"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenScreen> CODEC = StreamCodec.of(
                (buf, v) -> {
                    Target.CODEC.encode(buf, v.target);
                    RadioSettings.STREAM_CODEC.encode(buf, v.settings);
                    buf.writeVarInt(v.energy);
                    buf.writeVarInt(v.capacity);
                    buf.writeVarInt(v.maxPower);
                    buf.writeDouble(v.minHz);
                    buf.writeDouble(v.maxHz);
                    ByteBufCodecs.STRING_UTF8.encode(buf, v.info);
                },
                buf -> new OpenScreen(Target.CODEC.decode(buf), RadioSettings.STREAM_CODEC.decode(buf), buf.readVarInt(),
                        buf.readVarInt(), buf.readVarInt(), buf.readDouble(), buf.readDouble(), ByteBufCodecs.STRING_UTF8.decode(buf)));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Update(Target target, RadioSettings settings) implements CustomPacketPayload {
        public static final Type<Update> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "update"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.composite(
                Target.CODEC, Update::target, RadioSettings.STREAM_CODEC, Update::settings, Update::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record Transmit(Target target, String text) implements CustomPacketPayload {
        public static final Type<Transmit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "transmit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Transmit> CODEC = StreamCodec.composite(
                Target.CODEC, Transmit::target, ByteBufCodecs.STRING_UTF8, Transmit::text, Transmit::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record OpenTuner(BlockPos pos, int trim, String info, double lo, double hi, List<Float> gains, List<Double> marks)
            implements CustomPacketPayload {
        public static final Type<OpenTuner> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "open_tuner"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenTuner> CODEC = StreamCodec.of(
                (buf, v) -> {
                    BlockPos.STREAM_CODEC.encode(buf, v.pos);
                    buf.writeVarInt(v.trim);
                    buf.writeUtf(v.info, 4096);
                    buf.writeDouble(v.lo);
                    buf.writeDouble(v.hi);
                    buf.writeVarInt(v.gains.size());
                    for (float f : v.gains) buf.writeFloat(f);
                    buf.writeVarInt(v.marks.size());
                    for (double m : v.marks) buf.writeDouble(m);
                },
                buf -> {
                    BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                    int trim = buf.readVarInt();
                    String info = buf.readUtf(4096);
                    double lo = buf.readDouble(), hi = buf.readDouble();
                    int n = Math.min(buf.readVarInt(), 512);
                    List<Float> gains = new ArrayList<>(n);
                    for (int k = 0; k < n; k++) gains.add(buf.readFloat());
                    int m = Math.min(buf.readVarInt(), 64);
                    List<Double> marks = new ArrayList<>(m);
                    for (int k = 0; k < m; k++) marks.add(buf.readDouble());
                    return new OpenTuner(pos, trim, info, lo, hi, gains, marks);
                });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record TunerTrim(BlockPos pos, int trim) implements CustomPacketPayload {
        public static final Type<TunerTrim> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "tuner_trim"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TunerTrim> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TunerTrim::pos, ByteBufCodecs.VAR_INT, TunerTrim::trim, TunerTrim::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A node-editor program for computers to fetch with radio.getProgram(name). */
    public record UploadProgram(String name, String code) implements CustomPacketPayload {
        public static final Type<UploadProgram> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "upload_program"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UploadProgram> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), UploadProgram::name, ByteBufCodecs.stringUtf8(30000), UploadProgram::code, UploadProgram::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** One antenna beam to draw: apex, direction, -3 dB and -10 dB half angles (radians), length in blocks, RGB colour. */
    public record Beam(double ox, double oy, double oz, double dx, double dy, double dz, float half3, float half10, float length, int color) {}

    public record ShowBeams(List<Beam> beams) implements CustomPacketPayload {
        public static final Type<ShowBeams> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "show_beams"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ShowBeams> CODEC = StreamCodec.of(
                (buf, v) -> {
                    buf.writeVarInt(v.beams.size());
                    for (Beam b : v.beams) {
                        buf.writeDouble(b.ox);
                        buf.writeDouble(b.oy);
                        buf.writeDouble(b.oz);
                        buf.writeDouble(b.dx);
                        buf.writeDouble(b.dy);
                        buf.writeDouble(b.dz);
                        buf.writeFloat(b.half3);
                        buf.writeFloat(b.half10);
                        buf.writeFloat(b.length);
                        buf.writeInt(b.color);
                    }
                },
                buf -> {
                    int n = Math.min(buf.readVarInt(), 32);
                    List<Beam> out = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        out.add(new Beam(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                                buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt()));
                    }
                    return new ShowBeams(out);
                });
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A diffraction path to draw: tx, optional edge, rx, the loss at the edge (dB) and the Fresnel radius in blocks. */
    public record ShowPath(Vec3 tx, Vec3 rx, boolean hasEdge, Vec3 edge, float lossDb, float fresnelBlocks, double hz, float v, boolean openMap) implements CustomPacketPayload {
        public static final Type<ShowPath> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "show_path"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ShowPath> CODEC = StreamCodec.of(
                (buf, v) -> {
                    buf.writeVec3(v.tx);
                    buf.writeVec3(v.rx);
                    buf.writeBoolean(v.hasEdge);
                    buf.writeVec3(v.edge);
                    buf.writeFloat(v.lossDb);
                    buf.writeFloat(v.fresnelBlocks);
                    buf.writeDouble(v.hz);
                    buf.writeFloat(v.v);
                    buf.writeBoolean(v.openMap);
                },
                buf -> new ShowPath(buf.readVec3(), buf.readVec3(), buf.readBoolean(), buf.readVec3(), buf.readFloat(), buf.readFloat(), buf.readDouble(), buf.readFloat(), buf.readBoolean()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(OpenScreen.TYPE, OpenScreen.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.openRadio(p)));
        r.playToClient(OpenTuner.TYPE, OpenTuner.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.openTuner(p)));
        r.playToClient(ShowBeams.TYPE, ShowBeams.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.showBeams(p)));
        r.playToClient(ShowPath.TYPE, ShowPath.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.showPath(p)));
        r.playToServer(TunerTrim.TYPE, TunerTrim.CODEC, RfPackets::handleTrim);
        r.playToServer(UploadProgram.TYPE, UploadProgram.CODEC, (u, ctx) -> ctx.enqueueWork(() -> com.createrf.nodes.ProgramStore.put(u.name(), u.code())));
        r.playToServer(Update.TYPE, Update.CODEC, RfPackets::handleUpdate);
        r.playToServer(Transmit.TYPE, Transmit.CODEC, RfPackets::handleTransmit);
    }

    // ---- server side --------------------------------------------------------------------------------------------

    private interface Handle {
        void apply(RadioSettings s);
        void transmit(String text);
    }

    @Nullable
    private static Handle resolve(ServerPlayer p, Target t) {
        if (t.kind() == 0) {
            if (!(p.level().getBlockEntity(t.pos()) instanceof RadioBlockEntity be)) return null;
            Vec3 w = Frames.toWorld(p.level(), Vec3.atCenterOf(t.pos()));
            if (p.distanceToSqr(w) > 100) return null;
            return new Handle() {
                @Override public void apply(RadioSettings s) { be.setSettings(s); }
                @Override public void transmit(String text) { be.transmit(text, p); }
            };
        }
        InteractionHand hand = t.kind() == 1 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = p.getItemInHand(hand);
        if (!(stack.getItem() instanceof WalkieTalkieItem)) return null;
        return new Handle() {
            @Override public void apply(RadioSettings s) {
                stack.set(com.createrf.registry.ModRegistry.RADIO_SETTINGS.get(), s.sanitized(Config.WALKIE_MAX_WATTS.get(), WalkieTalkieItem.minHz(), WalkieTalkieItem.maxHz()));
            }
            @Override public void transmit(String text) { WalkieTalkieItem.transmit(p, stack, text); }
        };
    }

    private static void handleUpdate(Update u, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) {
                Handle h = resolve(p, u.target());
                if (h != null) h.apply(u.settings());
            }
        });
    }

    private static void handleTransmit(Transmit t, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) {
                String text = t.text().strip();
                if (text.isEmpty()) return;
                Handle h = resolve(p, t.target());
                if (h != null) h.transmit(text);
            }
        });
    }

    private static void handleTrim(TunerTrim t, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (!(p.level().getBlockEntity(t.pos()) instanceof TunerBlockEntity be)) return;
            if (p.distanceToSqr(Frames.toWorld(p.level(), Vec3.atCenterOf(t.pos()))) > 100) return;
            be.setTrim(t.trim());
            openTuner(p, t.pos());
        });
    }

    /** Builds the tuner panel data: antenna analysis plus the gain-versus-frequency response of everything connected. */
    public static void openTuner(ServerPlayer p, BlockPos pos) {
        var level = p.level();
        com.createrf.rf.AntennaSpec spec = AntennaAssembly.scan(level, pos);
        int trim = level.getBlockEntity(pos) instanceof TunerBlockEntity be ? be.trim() : 0;
        double lo = 100e6, hi = 30e9;
        double minF = Double.MAX_VALUE, maxF = 0;
        List<Double> marks = new ArrayList<>();
        for (var r : spec.radiators) {
            if (r.kind() == com.createrf.rf.AntennaSpec.Kind.DISH || r.kind() == com.createrf.rf.AntennaSpec.Kind.WHIP) continue;
            minF = Math.min(minF, r.f0Hz());
            maxF = Math.max(maxF, r.f0Hz());
            marks.add(r.f0Hz());
            if (r.kind() == com.createrf.rf.AntennaSpec.Kind.MONOPOLE) marks.add(r.f0Hz() * 3);
        }
        if (maxF > 0) {
            lo = minF / 2.5;
            hi = maxF * 6.0;
        }
        lo = Math.max(lo, 3.0);
        List<Float> gains = new ArrayList<>();
        int n = 120;
        for (int i = 0; i < n; i++) {
            double f = lo * Math.pow(hi / lo, i / (double) (n - 1));
            gains.add((float) spec.peakGainDbi(f));
        }
        String info = spec.summary.isEmpty() ? "Nothing connected: the radio uses its 0.5 m whip." : String.join("\n", spec.summary);
        PacketDistributor.sendToPlayer(p, new OpenTuner(pos, trim, info, lo, hi, gains, marks));
    }

    public static void openForBlock(ServerPlayer p, RadioBlockEntity be) {
        String info = String.join("\n", AntennaAssembly.scan(be.getLevel(), be.getBlockPos()).summary);
        if (info.isEmpty()) info = "Built-in 0.5 m whip antenna";
        PacketDistributor.sendToPlayer(p, new OpenScreen(new Target(0, be.getBlockPos()), be.settings(), be.energy(),
                RadioBlockEntity.CAPACITY, Config.RADIO_MAX_WATTS.get(),
                com.createrf.rf.Band.MIN_HZ, com.createrf.rf.Band.MAX_HZ, info));
    }

    public static void openForHand(ServerPlayer p, InteractionHand hand, ItemStack stack) {
        PacketDistributor.sendToPlayer(p, new OpenScreen(new Target(hand == InteractionHand.MAIN_HAND ? 1 : 2, BlockPos.ZERO),
                WalkieTalkieItem.settings(stack), WalkieTalkieItem.energy(stack), WalkieTalkieItem.CAPACITY,
                Config.WALKIE_MAX_WATTS.get(), WalkieTalkieItem.minHz(), WalkieTalkieItem.maxHz(), "Built-in 0.5 m whip antenna"));
    }
}
