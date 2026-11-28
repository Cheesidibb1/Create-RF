import os
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")


def edit(rel, pairs):
    p = os.path.join(root, rel)
    s = open(p, encoding="utf-8").read()
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"NOT FOUND in {rel}: {old[:60]!r}")
        s = s.replace(old, new, 1)
    open(p, "w", encoding="utf-8").write(s)


edit("rf/AntennaSpec.java", [
    ("public enum Kind { WHIP, MONOPOLE, YAGI, DISH }", "public enum Kind { WHIP, MONOPOLE, YAGI, DISH, HELIX, DISCONE, LOOP, PATCH }"),
    ("""            switch (kind) {
                case DISH:
                    return 0;""", """            switch (kind) {
                case DISCONE: {
                    // ultra wideband: usable from c/4H up to about ten times that
                    double lo = f0Hz, hi = f0Hz * 10;
                    if (hz < lo) return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * (lo / hz - 1) / 0.3, 2)));
                    if (hz > hi) return Math.min(60.0, 10 * Math.log10(1 + Math.pow(2 * (hz / hi - 1), 2)));
                    return 0;
                }
                case DISH:
                    return 0;"""),
    ("""                case MONOPOLE: {
                    int bestN = 1;""", """                case HELIX: {
                    // axial-mode helix: G = 15 N (C/lambda)^2 (S/lambda), turn spacing S = 0.25 m, C = circumference
                    double lam = Rf.wavelength(hz);
                    double g = 15.0 * elements * Math.pow(lengthM / lam, 2) * (0.25 / lam);
                    return Rf.toDb(Math.max(1.0, Math.min(g, 100.0)));
                }
                case PATCH:
                    return peakDbi + 3.0 * (Math.log(Math.max(elements, 1)) / Math.log(2));
                case MONOPOLE: {
                    int bestN = 1;"""),
    ("""            double d0 = Rf.fromDb(peakAt(hz));
            if (boresight == null) {""", """            double d0 = Rf.fromDb(peakAt(hz));
            if (kind == Kind.LOOP && boresight != null) {
                // small magnetic loop: figure-eight, nulls along the loop axis, maximum in the loop plane
                double c = dir.dot(boresight);
                double s = Math.sqrt(Math.max(0, 1 - c * c));
                return Math.max(peak + 20 * Math.log10(Math.max(s, 1e-3)), peak - 30);
            }
            if (boresight == null) {"""),
    ("""            if (boresight == null) return 360;""", """            if (boresight == null) return 360;
            if (kind == Kind.LOOP) return 90;"""),
    ("""            Vec3 d = r.boresight != null ? r.boresight : new Vec3(1, 0, 0);""", """            Vec3 d = r.boresight != null ? r.boresight : new Vec3(1, 0, 0);
            if (r.kind == Kind.LOOP && r.boresight != null) {
                Vec3 side = r.boresight.cross(new Vec3(0, 1, 0));
                d = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
            }"""),
])

edit("block/AntennaPartBlock.java", [
    ("public enum Part { TUNER, COAX, MAST, COIL, RADIAL, ELEMENT, DISH }", "public enum Part { TUNER, COAX, MAST, COIL, RADIAL, ELEMENT, DISH, HELIX, DISCONE, LOOP, PATCH }"),
    ("registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIZE, part == Part.ELEMENT ? 6 : 0));",
     "registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIZE, part == Part.ELEMENT ? 6 : part == Part.LOOP ? 10 : part == Part.PATCH ? 12 : part == Part.HELIX ? 14 : 0));"),
    ("            case DISH -> s.setValue(FACING, ctx.getNearestLookingDirection());",
     "            case DISH, HELIX, PATCH -> s.setValue(FACING, ctx.getNearestLookingDirection());\n            case LOOP -> s.setValue(FACING, ctx.getNearestLookingDirection());"),
    ("""        if (part == Part.ELEMENT) {
            int size = state.getValue(SIZE);
            size = Math.floorMod(size + (player.isShiftKeyDown() ? -1 : 1), 32);
            BlockState ns = state.setValue(SIZE, size);
            if (!level.isClientSide) {
                level.setBlock(pos, ns, 3);
                player.displayClientMessage(Component.translatable("message.createrf.element_length",
                        String.format("%.3f", elementLengthMetres(ns))), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (part == Part.DISH && player.isShiftKeyDown()) {""", """        if (part == Part.ELEMENT || part == Part.LOOP || part == Part.PATCH || part == Part.HELIX) {
            if (player.isShiftKeyDown() && part != Part.ELEMENT && player.getMainHandItem().isEmpty() && false) return InteractionResult.PASS;
            int size = state.getValue(SIZE);
            size = Math.floorMod(size + (player.isShiftKeyDown() ? -1 : 1), 32);
            BlockState ns = state.setValue(SIZE, size);
            if (!level.isClientSide) {
                level.setBlock(pos, ns, 3);
                player.displayClientMessage(Component.literal(describeSize(ns)), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (part == Part.DISH && player.isShiftKeyDown()) {"""),
    ("""    public static double elementLengthMetres(BlockState s) {
        return (s.getValue(SIZE) + 2) * 0.125;
    }""", """    public static double elementLengthMetres(BlockState s) {
        return (s.getValue(SIZE) + 2) * 0.125;
    }

    /** Magnetic loop tuning: capacitor setting maps to 3 MHz * 1.1^size. */
    public static double loopResonanceHz(BlockState s) {
        return 3e6 * Math.pow(1.1, s.getValue(SIZE));
    }

    /** Helix circumference in metres. */
    public static double helixCircumferenceM(BlockState s) {
        return (s.getValue(SIZE) + 4) * 0.125;
    }

    /** Patch resonance: f = c / (2 L sqrt(epsR)) with epsR 2.2 and L = (size + 1) cm. */
    public static double patchResonanceHz(BlockState s) {
        return 299_792_458.0 / (2 * (s.getValue(SIZE) + 1) * 0.01 * Math.sqrt(2.2));
    }

    private String describeSize(BlockState s) {
        return switch (part) {
            case ELEMENT -> String.format(java.util.Locale.ROOT, "Element length: %.3f m", elementLengthMetres(s));
            case LOOP -> "Loop tuned to " + com.createrf.rf.Rf.formatHz(loopResonanceHz(s));
            case HELIX -> String.format(java.util.Locale.ROOT, "Helix circumference %.3f m, resonant %s", helixCircumferenceM(s),
                    com.createrf.rf.Rf.formatHz(299_792_458.0 / helixCircumferenceM(s)));
            case PATCH -> "Patch resonant " + com.createrf.rf.Rf.formatHz(patchResonanceHz(s));
            default -> "";
        };
    }"""),
    ("""            case DISH -> switch (state.getValue(FACING)) {""", """            case DISCONE -> Block.box(2, 0, 2, 14, 16, 14);
            case HELIX -> Block.box(3, 0, 3, 13, 16, 13);
            case LOOP -> loopShape(state.getValue(FACING).getAxis());
            case PATCH -> switch (state.getValue(FACING)) {
                case NORTH -> Block.box(1, 1, 11, 15, 15, 16);
                case SOUTH -> Block.box(1, 1, 0, 15, 15, 5);
                case WEST -> Block.box(11, 1, 1, 16, 15, 15);
                case EAST -> Block.box(0, 1, 1, 5, 15, 15);
                case UP -> Block.box(1, 0, 1, 15, 5, 15);
                default -> Block.box(1, 11, 1, 15, 16, 15);
            };
            case DISH -> switch (state.getValue(FACING)) {"""),
    ("""    @Override
    protected VoxelShape getShape(""", """    private static VoxelShape loopShape(Direction.Axis axis) {
        return switch (axis) {
            case X -> Block.box(6, 1, 1, 10, 15, 15);
            case Y -> Block.box(1, 6, 1, 15, 10, 15);
            default -> Block.box(1, 1, 6, 15, 15, 10);
        };
    }

    @Override
    protected VoxelShape getShape("""),
])

edit("rf/AntennaAssembly.java", [
    ("""        Map<Direction, Integer> dishes = new EnumMap<>(Direction.class);""", """        Map<Direction, Integer> dishes = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> helixes = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> loops = new EnumMap<>(Direction.class);
        Map<Direction, List<BlockState>> patches = new EnumMap<>(Direction.class);
        int discones = 0;"""),
    ("""                case DISH -> dishes.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);""", """                case DISH -> dishes.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);
                case HELIX -> helixes.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case LOOP -> loops.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case PATCH -> patches.computeIfAbsent(s.getValue(AntennaPartBlock.FACING), k -> new ArrayList<>()).add(s);
                case DISCONE -> discones++;"""),
    ("""        if (spec.radiators.isEmpty()) {""", """        for (Map.Entry<Direction, List<BlockState>> e : helixes.entrySet()) {
            int n = Math.min(e.getValue().size(), 40);
            double c = 0;
            for (BlockState s : e.getValue()) c += AntennaPartBlock.helixCircumferenceM(s);
            c /= e.getValue().size();
            double f0 = Rf.C / c * trimK;
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.HELIX, f0, 0.6, 0, 0.6, axis, 0, 18, c, n, 0));
            spec.summary.add(String.format(Locale.ROOT, "Helix, %d turns facing %s, circumference %.2f m, resonant %s (about 1.6:1 bandwidth), gain %.1f dBi, circular polarisation",
                    n, e.getKey().getName(), c, Rf.formatHz(f0), spec.radiators.get(spec.radiators.size() - 1).peakAt(f0)));
        }
        if (discones > 0) {
            double f0 = 0.95 * Rf.C / (4.0 * discones) * trimK;
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.DISCONE, f0, 1, 2.0, 1.0, null, 0, 0, discones, 1, 0));
            spec.summary.add(String.format(Locale.ROOT, "Discone %d m tall: usable %s to %s (10:1), about 2 dBi omnidirectional",
                    discones, Rf.formatHz(f0), Rf.formatHz(f0 * 10)));
        }
        for (Map.Entry<Direction, List<BlockState>> e : loops.entrySet()) {
            double f0 = 0;
            for (BlockState s : e.getValue()) f0 += AntennaPartBlock.loopResonanceHz(s);
            f0 = f0 / e.getValue().size() * trimK;
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.LOOP, f0, 0.012, -4.0 + 2.0 * Math.log(e.getValue().size()) / Math.log(2),
                    1.0, axis, 0, 25, 1, e.getValue().size(), 0));
            spec.summary.add(String.format(Locale.ROOT, "Magnetic loop tuned to %s, very narrow (%.1f%%), figure-eight, weak but quiet; nulls along its axis (%s)",
                    Rf.formatHz(f0), 1.2, e.getKey().getName()));
        }
        for (Map.Entry<Direction, List<BlockState>> e : patches.entrySet()) {
            double f0 = 0;
            for (BlockState s : e.getValue()) f0 += AntennaPartBlock.patchResonanceHz(s);
            f0 = f0 / e.getValue().size() * trimK;
            int n = Math.min(e.getValue().size(), 64);
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            double peak = 7.0 + 3.0 * Math.log(n) / Math.log(2);
            spec.radiators.add(new AntennaSpec.Radiator(AntennaSpec.Kind.PATCH, f0, 0.05, 7.0, 0.5, axis, 0, 22, 0.1, n, 0));
            spec.summary.add(String.format(Locale.ROOT, "Patch array of %d facing %s, resonant %s, gain %.1f dBi, wide beam, 5%% bandwidth",
                    n, e.getKey().getName(), Rf.formatHz(f0), peak));
        }
        if (spec.radiators.isEmpty()) {"""),
    ("""    public static AntennaSpec scan(""", """    private static Vec3 dirOf(Level level, Vec3 origin, Direction d) {
        return Frames.dirToWorld(level, origin, new Vec3(d.getStepX(), d.getStepY(), d.getStepZ()));
    }

    public static AntennaSpec scan("""),
])
print("antenna java patched")
