import os
B = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf")


def rw(p, f):
    p = os.path.join(B, p)
    s = open(p, encoding="utf-8").read()
    s = f(s)
    open(p, "w", encoding="utf-8").write(s)


def pk(s):
    s = s.replace("import com.createrf.block.RadioBlockEntity;", "import com.createrf.block.RadioBlockEntity;\nimport com.createrf.block.TunerBlockEntity;")
    s = s.replace("import javax.annotation.Nullable;", "import java.util.ArrayList;\nimport java.util.List;\nimport javax.annotation.Nullable;")
    s = s.replace("    public static void register(RegisterPayloadHandlersEvent event) {", '''    public record OpenTuner(BlockPos pos, int trim, String info, double lo, double hi, List<Float> gains, List<Double> marks)
            implements CustomPacketPayload {
        public static final Type<OpenTuner> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "open_tuner"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenTuner> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenTuner::pos, ByteBufCodecs.VAR_INT, OpenTuner::trim,
                ByteBufCodecs.STRING_UTF8, OpenTuner::info, ByteBufCodecs.DOUBLE, OpenTuner::lo, ByteBufCodecs.DOUBLE, OpenTuner::hi,
                ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list()), OpenTuner::gains,
                ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()), OpenTuner::marks, OpenTuner::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public record TunerTrim(BlockPos pos, int trim) implements CustomPacketPayload {
        public static final Type<TunerTrim> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "tuner_trim"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TunerTrim> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, TunerTrim::pos, ByteBufCodecs.VAR_INT, TunerTrim::trim, TunerTrim::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {''')
    s = s.replace("        r.playToServer(Update.TYPE,", '''        r.playToClient(OpenTuner.TYPE, OpenTuner.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.openTuner(p)));
        r.playToServer(TunerTrim.TYPE, TunerTrim.CODEC, RfPackets::handleTrim);
        r.playToServer(Update.TYPE,''', 1)
    s = s.replace("    public static void openForBlock(", '''    private static void handleTrim(TunerTrim t, IPayloadContext ctx) {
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
        String info = spec.summary.isEmpty() ? "Nothing connected: the radio uses its 0.5 m whip." : String.join("\\n", spec.summary);
        PacketDistributor.sendToPlayer(p, new OpenTuner(pos, trim, info, lo, hi, gains, marks));
    }

    public static void openForBlock(''', 1)
    return s


rw("net/RfPackets.java", pk)
rw("client/ClientHooks.java", lambda s: s.replace("    public static void openRadio", '''    public static void openTuner(RfPackets.OpenTuner p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TunerScreen ts && ts.pos().equals(p.pos())) ts.update(p);
        else mc.setScreen(new TunerScreen(p));
    }

    public static void openRadio''', 1))


def tb(s):
    i = s.index("    @Override\n    protected InteractionResult useWithoutItem")
    return s[:i] + '''    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.createrf.net.RfPackets.openTuner(sp, pos);
        return InteractionResult.CONSUME;
    }
}
'''


rw("block/TunerBlock.java", tb)

g = os.path.join(B, "..", "..", "..", "..", "..", "tools", "gen_assets.py")
s = open(g, encoding="utf-8").read()
s = s.replace('"block.createrf.radio": "Portable Radio", "block.createrf.radar": "Pulse Radar",', '"block.createrf.radio": "Portable Radio",')
s = s.replace('"screen.createrf.radio": "Radio",', '"screen.createrf.radio": "Radio", "screen.createrf.tuner": "Antenna Tuner",')
s = s.replace('    "message.createrf.tuner_trim": "Tuner trim: %s%%",\n', "")
open(g, "w", encoding="utf-8").write(s)
print("patched")
