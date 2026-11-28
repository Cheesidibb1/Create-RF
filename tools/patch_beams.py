import os
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")


def edit(rel, pairs):
    p = os.path.join(root, rel)
    s = open(p, encoding="utf-8").read()
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"NOT FOUND in {rel}: {old[:70]!r}")
        s = s.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(s)


edit("rf/AntennaSpec.java", [
    ("""        /** Half power beamwidth in degrees""", """        /** Half angle (radians) from the boresight at which the gain has fallen by {@code dbDown} dB. */
        public double halfAngleRad(double hz, double dbDown) {
            if (boresight == null) return Math.PI;
            double d0 = Rf.fromDb(peakAt(hz));
            double q = Math.max(1.0, d0 / 2.0 - 1.0);
            double c = Math.pow(10.0, -dbDown / (10.0 * q));
            return Math.acos(Math.min(1.0, Math.max(0.0, c)));
        }

        /** Half power beamwidth in degrees"""),
])

edit("net/RfPackets.java", [
    ("""    public static void register(RegisterPayloadHandlersEvent event) {""", """    /** One antenna beam to draw: apex, direction, -3 dB and -10 dB half angles (radians), length in blocks, RGB colour. */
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

    public static void register(RegisterPayloadHandlersEvent event) {"""),
    ("""        r.playToServer(TunerTrim.TYPE,""", """        r.playToClient(ShowBeams.TYPE, ShowBeams.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ClientHooks.showBeams(p)));
        r.playToServer(TunerTrim.TYPE,"""),
])

edit("client/ClientHooks.java", [
    ("    public static void openRadio", """    public static void showBeams(RfPackets.ShowBeams p) {
        BeamRenderer.show(p.beams());
    }

    public static void openRadio"""),
])

edit("client/ClientSetup.java", [
    ("        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {", """        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent e) -> BeamRenderer.render(e));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {"""),
])

edit("item/SpectrumAnalyzerItem.java", [
    ("import net.minecraft.world.item.TooltipFlag;", "import net.minecraft.world.item.TooltipFlag;\nimport net.minecraft.world.InteractionResult;\nimport net.minecraft.world.item.context.UseOnContext;"),
    ("""    private static LinkResult measure(""", """    /** Use on an antenna part or a radio: draw the beam of every directional antenna in that assembly. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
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
            beams.add(new com.createrf.net.RfPackets.Beam(spec.phaseCentre.x, spec.phaseCentre.y, spec.phaseCentre.z,
                    r.boresight().x, r.boresight().y, r.boresight().z, (float) h3, (float) h10, 40f, colors[i++ % colors.length]));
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

    private static LinkResult measure("""),
    ("""        tip.add(Component.translatable("tooltip.createrf.analyzer").withStyle(ChatFormatting.DARK_GRAY));""", """        tip.add(Component.translatable("tooltip.createrf.analyzer").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.createrf.analyzer_beam").withStyle(ChatFormatting.DARK_GRAY));"""),
])
print("beams patched")
