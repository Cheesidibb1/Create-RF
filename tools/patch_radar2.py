import os
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf")


def ed(p, pairs):
    p = os.path.join(root, p)
    s = open(p, encoding="utf-8").read()
    for o, n in pairs:
        if o not in s:
            raise SystemExit("NF " + p + ": " + o[:60])
        s = s.replace(o, n, 1)
    open(p, "w", encoding="utf-8").write(s)


DETECT = """    /** A resolved block or structure (Sable sub-level / Create contraption) seen by the radar. */
    public record Detection(String type, String block, String structure, double rangeM, double bearingDeg,
                            double elevationDeg, double snrDb, int hits, Vec3 pos) {}

    private Radar() {}

    /**
     * Resolution scan: a fine grid of rays across the beam, each reported per block (id, position) and per
     * structure, with its own radar-equation SNR. A narrow beam resolves individual blocks, a wide one smears.
     */
    public static List<Detection> detect(ServerLevel level, Vec3 origin, double hz, double watts, double gainDb,
                                         double beamwidthDeg, Vec3 axisIn, double maxRangeBlocks) {
        double mpb = WorldScale.metersPerBlock();
        double lam = Rf.wavelength(hz);
        double bw = Math.toRadians(Mth.clamp(beamwidthDeg, 0.1, 40.0));
        Vec3 axis = axisIn.normalize();
        double noise = Propagation.noiseDbm(level, hz, 1e6);
        double constDb = Rf.wattsToDbm(watts) + 2 * gainDb + 20 * Math.log10(lam) - 30 * Math.log10(4 * Math.PI);
        Vec3 end = origin.add(axis.scale(maxRangeBlocks));
        RfWorld w = new RfWorld(level, hz, new AABB(origin, end).inflate(maxRangeBlocks * Math.tan(Math.min(bw, 0.7)) + 6));
        Vec3 right = axis.cross(new Vec3(0, 1, 0));
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        Vec3 upv = right.cross(axis).normalize();
        final int k = 11;
        Map<Object, Detection> found = new HashMap<>();
        Map<Object, Integer> counts = new HashMap<>();
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                double ox = (i - (k - 1) / 2.0) * bw / (k - 1), oy = (j - (k - 1) / 2.0) * bw / (k - 1);
                if (Math.hypot(ox, oy) > bw / 2 + 1e-9) continue;
                Vec3 d = axis.add(right.scale(ox)).add(upv.scale(oy)).normalize();
                RfWorld.Hit h = w.raycast(origin, d, maxRangeBlocks);
                if (h == null || h.block() == null) continue;
                double r = Math.max(h.dist() * mpb, 1.0);
                double cosI = Math.max(0.05, -d.dot(h.normal()));
                double gamma = h.mat().reflection(hz, Math.asin(Mth.clamp(cosI, 0, 1)), true).abs();
                double area = mpb * mpb;
                // flat-plate return of one block face, limited to a modest multiple of its optical cross-section
                double sigma = Math.min(4 * Math.PI * area * area / (lam * lam), area * 400) * gamma * gamma * h.fill() * (Math.pow(cosI, 4) + 0.03);
                if (sigma <= 0) continue;
                double atten = w.attenuationDb(origin, h.point().subtract(d.scale(0.6))) + Propagation.atmosphereDb(level, hz, origin, h.point(), r);
                double snr = constDb + 10 * Math.log10(sigma) - 40 * Math.log10(r) - 2 * atten - noise;
                if (snr < 5) continue;
                Vec3 p = h.point().add(d.scale(0.01));
                Vec3 rel = h.point().subtract(origin);
                double brg = (Math.toDegrees(Math.atan2(rel.x, -rel.z)) + 360) % 360;
                double elev = Math.toDegrees(Math.asin(Mth.clamp(rel.y / Math.max(rel.length(), 1e-6), -1, 1)));
                boolean frame = h.source() instanceof RfWorld.Frame;
                Object key = frame ? h.source() : (Object) List.of(Mth.floor(p.x), Mth.floor(p.y), Mth.floor(p.z));
                counts.merge(key, 1, Integer::sum);
                Detection old = found.get(key);
                if (old == null || r < old.rangeM()) {
                    if (frame) {
                        RfWorld.Frame f = (RfWorld.Frame) h.source();
                        found.put(key, new Detection("STRUCTURE", h.block(), f.name(), r, brg, elev, snr, 1, f.toWorld(f.bounds().getCenter())));
                    } else {
                        found.put(key, new Detection("BLOCK", h.block(), null, r, brg, elev, snr, 1, h.point()));
                    }
                }
            }
        }
        List<Detection> out = new ArrayList<>();
        for (Map.Entry<Object, Detection> e : found.entrySet()) {
            Detection d = e.getValue();
            out.add(new Detection(d.type(), d.block(), d.structure(), d.rangeM(), d.bearingDeg(), d.elevationDeg(), d.snrDb(), counts.get(e.getKey()), d.pos()));
        }
        out.sort(Comparator.comparingDouble(Detection::rangeM));
        return out.size() > 64 ? out.subList(0, 64) : out;
    }"""

ed("rf/Radar.java", [("    private Radar() {}", DETECT)])

PERIPH = """    /** The best directional radar aperture (dish or phased array) on the antenna at this frequency. */
    private static AntennaSpec.Radiator aperture(AntennaSpec ant, double hz) {
        AntennaSpec.Radiator best = null;
        for (AntennaSpec.Radiator r : ant.radiators) {
            if (r.kind() != AntennaSpec.Kind.DISH && r.kind() != AntennaSpec.Kind.ARRAY) continue;
            if (best == null || r.gainDbi(r.boresight(), hz) > best.gainDbi(best.boresight(), hz)) best = r;
        }
        return best;
    }

    private List<Radar.Detection> detection(Optional<Double> rangeBlocks) throws LuaException {
        if (!(be.getLevel() instanceof ServerLevel sl)) throw new LuaException("no level");
        double hz = be.settings().hz();
        if (hz < 100e6) throw new LuaException("radar needs a carrier of at least 100 MHz");
        AntennaSpec ant = AntennaAssembly.scan(sl, be.getBlockPos());
        AntennaSpec.Radiator dish = aperture(ant, hz);
        if (dish == null) throw new LuaException("detection needs a dish or phased array antenna attached to the radio");
        long now = sl.getGameTime();
        if (now - be.lastPulseTick < 4) throw new LuaException("radar still cycling, wait 4 ticks between pulses");
        if (!be.consume(be.settings().powerW() * 60)) throw new LuaException("not enough power");
        be.lastPulseTick = now;
        double gain = dish.peakAt(hz) - dish.lossDb() - ant.feedLossDb(hz);
        double range = Math.min(rangeBlocks.orElse((double) Radar.maxRange()), Radar.maxRange());
        return Radar.detect(sl, ant.phaseCentre, hz, be.settings().powerW(), gain, dish.beamwidthDeg(hz), dish.boresight(), range);
    }

    private static Map<String, Object> detMap(Radar.Detection d) {
        Map<String, Object> m = new HashMap<>();
        m.put("type", d.type());
        m.put("block", d.block());
        if (d.structure() != null) m.put("structure", d.structure());
        m.put("range", d.rangeM());
        m.put("bearing", d.bearingDeg());
        m.put("elevation", d.elevationDeg());
        m.put("snr", d.snrDb());
        m.put("hits", d.hits());
        m.put("x", d.pos().x);
        m.put("y", d.pos().y);
        m.put("z", d.pos().z);
        return m;
    }

    /**
     * Resolves the individual blocks inside the beam (id, position, range, SNR). Narrow beams (phased arrays, big
     * dishes) resolve single blocks; wide ones blur. Blocks that belong to a sub-level are tagged with its name.
     */
    @LuaFunction
    public final List<Map<String, Object>> detectBlocks(Optional<Double> rangeBlocks) throws LuaException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Radar.Detection d : detection(rangeBlocks)) out.add(detMap(d));
        return out;
    }

    /** Like detectBlocks but only moving structures (Sable sub-levels, Create contraptions), one entry each. */
    @LuaFunction
    public final List<Map<String, Object>> detectStructures(Optional<Double> rangeBlocks) throws LuaException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Radar.Detection d : detection(rangeBlocks)) if (d.type().equals("STRUCTURE")) out.add(detMap(d));
        return out;
    }

    @LuaFunction
    public final Map<String, Object> getDish()"""

ed("compat/cc/RadioPeripheral.java", [
    ("""        AntennaSpec.Radiator dish = null;
        for (AntennaSpec.Radiator r : ant.radiators) if (r.kind() == AntennaSpec.Kind.DISH) dish = r;
        if (dish == null) throw new LuaException("pulse() needs a dish antenna attached to the radio");""",
     """        AntennaSpec.Radiator dish = aperture(ant, hz);
        if (dish == null) throw new LuaException("pulse() needs a dish or phased array antenna attached to the radio");"""),
    ("""    @LuaFunction
    public final Map<String, Object> getDish()""", PERIPH),
    ("r.kind() == AntennaSpec.Kind.DISH) {\n                double hz", "(r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY)) {\n                double hz"),
])

# node editor nodes
ed("nodes/NodeTypes.java", [(
    "        // ---- logic and math",
    """        next(stmt("detect_blocks", "Detect Blocks", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Resolves single blocks inside the beam (needs a dish or phased array). Narrow beams resolve best. Each hit has block, structure, range, bearing, elevation, snr, x, y, z.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectBlocks, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then " + g.var(1) + " = {} end");
                });
        next(stmt("detect_structures", "Detect Structures", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Finds sub-levels and contraptions inside the beam, one hit each, with a name and centre position.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectStructures, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then " + g.var(1) + " = {} end");
                });
        next(stmt("foreach_hit", "For Each Hit", "Radar", RADAR)).in("Hits", PinType.TABLE).out("Each", PinType.EXEC)
                .out("Block", PinType.TEXT).out("Structure", PinType.TEXT).out("Range m", PinType.NUMBER).out("Bearing", PinType.NUMBER)
                .out("Elevation", PinType.NUMBER).out("SNR dB", PinType.NUMBER)
                .help("Runs Each once per detected block or structure, then continues with Next. Structure is empty for plain blocks.")
                .emit(g -> {
                    g.line("for _, _h" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = _h" + g.id() + ".block, _h" + g.id() + ".structure or \\"\\", _h" + g.id() + ".range, _h" + g.id() + ".bearing, _h" + g.id()
                            + ".elevation, _h" + g.id() + ".snr");
                    g.block("Each");
                    g.line("end");
                });

        // ---- logic and math"""),
])
print("ok")
