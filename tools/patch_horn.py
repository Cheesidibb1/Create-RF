import os, json
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")


def ed(p, pairs):
    p = os.path.join(root, p) if not os.path.isabs(p) else p
    s = open(p, encoding="utf-8").read()
    for o, n in pairs:
        if o not in s:
            raise SystemExit("NF " + p + " " + o[:70])
        s = s.replace(o, n, 1)
    open(p, "w", encoding="utf-8").write(s)


ed("block/AntennaPartBlock.java", [
    ("PATCH, ARRAY }", "PATCH, ARRAY, HORN }"),
    ("case DISH, HELIX, PATCH, ARRAY ->", "case DISH, HELIX, PATCH, ARRAY, HORN ->"),
    ("            case PATCH, ARRAY -> switch", "            case PATCH, ARRAY, HORN -> switch"),
])
ed("registry/ModRegistry.java", [
    ('    public static final DeferredBlock<AntennaPartBlock> DISH =', '    public static final DeferredBlock<AntennaPartBlock> HORN = BLOCKS.register("antenna_horn", () -> new AntennaPartBlock(Part.HORN, metal()));\n    public static final DeferredBlock<AntennaPartBlock> DISH ='),
    ('    public static final DeferredItem<BlockItem> PATCH_ITEM', '    public static final DeferredItem<BlockItem> HORN_ITEM = ITEMS.registerSimpleBlockItem("antenna_horn", HORN);\n    public static final DeferredItem<BlockItem> PATCH_ITEM'),
    ("                        out.accept(ARRAY_ITEM.get());", "                        out.accept(ARRAY_ITEM.get());\n                        out.accept(HORN_ITEM.get());"),
])
ed("rf/AntennaSpec.java", [
    ("LOOP, PATCH, ARRAY }", "LOOP, PATCH, ARRAY, HORN }"),
    ("                case DISH:\n                    return 0;", "                case DISH:\n                case HORN:\n                    return 0;"),
    ("                case ARRAY: {", "                case HORN: {\n                    // pyramidal horn surveillance antenna: broadband, about 1 m^2 aperture per horn, 60% efficient\n                    double lam = Rf.wavelength(hz);\n                    double g = 0.6 * 4 * Math.PI * elements / (lam * lam);\n                    return Rf.toDb(Math.max(1.0, Math.min(g, 1e5)));\n                }\n                case ARRAY: {"),
])
ed("rf/AntennaAssembly.java", [
    ("        int discones = 0;", "        Map<Direction, Integer> horns = new EnumMap<>(Direction.class);\n        int discones = 0;"),
    ("                case DISCONE -> discones++;", "                case HORN -> horns.merge(s.getValue(AntennaPartBlock.FACING), 1, Integer::sum);\n                case DISCONE -> discones++;"),
    ("        if (spec.radiators.isEmpty()) {", """        for (Map.Entry<Direction, Integer> e : horns.entrySet()) {
            int n = Math.min(e.getValue(), 100);
            Vec3 axis = dirOf(level, originCentre, e.getKey());
            AntennaSpec.Radiator r = new AntennaSpec.Radiator(AntennaSpec.Kind.HORN, 0, 1, 0, 0.5, axis, 0, 30, 1.0, n, 0);
            spec.radiators.add(r);
            spec.summary.add(String.format(Locale.ROOT, "Surveillance horn x%d facing %s: broadband (no tuning), %.1f dBi and %.1f deg beam at 10 GHz; radar can detect everything in the beam with detectAll()",
                    n, e.getKey().getName(), r.peakAt(10e9), r.beamwidthDeg(10e9)));
        }
        if (spec.radiators.isEmpty()) {"""),
])
ed("compat/cc/RadioPeripheral.java", [
    ("r.kind() != AntennaSpec.Kind.DISH && r.kind() != AntennaSpec.Kind.ARRAY) continue;", "r.kind() != AntennaSpec.Kind.DISH && r.kind() != AntennaSpec.Kind.ARRAY && r.kind() != AntennaSpec.Kind.HORN) continue;"),
    ("(r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY)) {\n                double hz", "(r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY || r.kind() == AntennaSpec.Kind.HORN)) {\n                double hz"),
    ('        m.put("block", d.block());', '        m.put("block", d.block() == null ? "" : d.block());\n        if (d.type().equals("ENTITY")) m.put("name", d.block());'),
    ("    /** Like detectBlocks but only moving", """    /** Everything in the beam: blocks, structures (sub-levels, contraptions) and entities, each tagged with its type. */
    @LuaFunction
    public final List<Map<String, Object>> detectAll(Optional<Double> rangeBlocks) throws LuaException {
        return detectBlocks(rangeBlocks);
    }

    /** Like detectBlocks but only moving"""),
])
ed("rf/Radar.java", [
    ("                if (h == null || h.block() == null) continue;", "                if (h == null) continue;\n                boolean ent = h.source() instanceof Entity;"),
    ("                Object key = frame ? h.source() : (Object) List.of(", "                Object key = ent ? h.source() : frame ? h.source() : (Object) List.of("),
    ("                    if (frame) {\n                        RfWorld.Frame f", "                    if (ent) {\n                        found.put(key, new Detection(\"ENTITY\", h.what(), null, r, brg, elev, snr, 1, h.point()));\n                    } else if (frame) {\n                        RfWorld.Frame f"),
])
ed("nodes/NodeTypes.java", [
    ('        next(stmt("detect_structures"', """        next(stmt("detect_all", "Detect Everything", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Everything in the beam: blocks, sub-levels and entities. Each hit has type (BLOCK, STRUCTURE or ENTITY), block, structure, name, range, bearing, elevation, snr.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectAll, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\\"radar: \\" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");
                });
        next(stmt("detect_structures\""""),
    ('".block, _h" + g.id() + ".structure', '".block or \\"\\", _h" + g.id() + ".structure'),
])

ed(os.path.join(here, "gen_assets.py"), [
    ("def bs(name, obj):", """# --- surveillance horn: waveguide throat, flange, four flaring wall rings, lip
hn = [box([5.5, 5.5, 13], [10.5, 10.5, 16], "dark"), box([4.5, 4.5, 12.5], [11.5, 11.5, 13.5], "brass")]
for k in range(4):
    half = 3.2 + k * 1.5
    z0 = 12.5 - 3 * k - 3
    z1 = z0 + 3
    lo, hi = 8 - half, 8 + half
    hn += [box([lo, lo, z0], [hi, lo + 1, z1], "steel"), box([lo, hi - 1, z0], [hi, hi, z1], "steel"),
           box([lo, lo + 1, z0], [lo + 1, hi - 1, z1], "mast"), box([hi - 1, lo + 1, z0], [hi, hi - 1, z1], "mast")]
hn += [box([0.5, 0.5, 0], [15.5, 1.5, 1], "brass"), box([0.5, 14.5, 0], [15.5, 15.5, 1], "brass"),
       box([0.5, 1.5, 0], [1.5, 14.5, 1], "brass"), box([14.5, 1.5, 0], [15.5, 14.5, 1], "brass")]
model("antenna_horn", T_ALL, hn)

def bs(name, obj):"""),
    ('"antenna_loop", "antenna_array"):\n    bs(_n', '"antenna_loop", "antenna_array", "antenna_horn"):\n    bs(_n'),
    ('"antenna_loop", "antenna_patch", "antenna_array"):\n    js(os.path.join(A, "models", "item"', '"antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"):\n    js(os.path.join(A, "models", "item"'),
    ('"block.createrf.antenna_array": "Phased Array Panel",', '"block.createrf.antenna_array": "Phased Array Panel", "block.createrf.antenna_horn": "Surveillance Horn",'),
    ('"antenna_loop", "antenna_patch", "antenna_array"):\n    drop(n)', '"antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"):\n    drop(n)'),
    ('shaped("node_programmer"', 'shaped("antenna_horn", [" I ", "ICI", "III"], {"I": I, "C": C}, f"{MOD}:antenna_horn")\nshaped("node_programmer"'),
    ('"antenna_loop", "antenna_patch", "antenna_array"]\njs(', '"antenna_loop", "antenna_patch", "antenna_array", "antenna_horn"]\njs('),
])
ed("compat/ponder/RfPonderPlugin.java", [
    ('id("antenna_array"))\n', 'id("antenna_array"), id("antenna_horn"))\n'),
    ('.add(id("antenna_array"));', '.add(id("antenna_array")).add(id("antenna_horn"));'),
])

d = r"C:\Users\ztech\AppData\Roaming\ModrinthApp\profiles\w aeronautics modpack 1.0.0\createrf\nodes"
nodes = [
    {"id": 1, "type": "start", "x": 20.0, "y": 20.0, "values": {}},
    {"id": 2, "type": "tune_dish", "x": 170.0, "y": 20.0, "values": {}},
    {"id": 3, "type": "forever", "x": 340.0, "y": 20.0, "values": {"Delay(s)": "0.25"}},
    {"id": 4, "type": "detect_structures", "x": 510.0, "y": 20.0, "values": {"Range blocks": "512"}},
    {"id": 5, "type": "foreach_hit", "x": 700.0, "y": 20.0, "values": {}},
    {"id": 6, "type": "join", "x": 700.0, "y": 230.0, "values": {"A": "sublevel "}},
    {"id": 7, "type": "print", "x": 1000.0, "y": 20.0, "values": {}},
    {"id": 8, "type": "join", "x": 1000.0, "y": 230.0, "values": {}},
    {"id": 9, "type": "join", "x": 850.0, "y": 330.0, "values": {"A": " at "}},
]
links = [(1, 0, 2, 0), (2, 0, 3, 0), (3, 0, 4, 0), (4, 0, 5, 0), (4, 1, 5, 1), (5, 1, 7, 0), (5, 3, 6, 1),
         (5, 4, 9, 1), (6, 0, 8, 0), (9, 0, 8, 1), (8, 0, 7, 1)]
json.dump({"nodes": nodes, "links": [{"fn": a, "fp": b, "tn": c, "tp": e} for a, b, c, e in links]},
          open(os.path.join(d, "new.json"), "w", encoding="utf-8"), indent=2)
open(os.path.join(d, "new.lua"), "w", encoding="utf-8").write("""-- Generated by the Create RF node editor
local radio = peripheral.find("rf_radio")
if not radio then error("attach a Create RF radio next to this computer") end

radio.tuneToAperture()
while true do
  local _ok4, v4_1 = pcall(radio.detectStructures, 512)
  if not _ok4 then print("radar: " .. tostring(v4_1)) v4_1 = {} end
  local v5_2, v5_3, v5_4, v5_5, v5_6, v5_7 = "", "", 0, 0, 0, 0
  for _, _h5 in ipairs(v4_1) do
    v5_2, v5_3, v5_4, v5_5, v5_6, v5_7 = _h5.block or "", _h5.structure or "", _h5.range, _h5.bearing, _h5.elevation, _h5.snr
    print((("sublevel " .. v5_3) .. (" at " .. tostring(v5_4))))
  end
  sleep(0.25)
end
""")
print("ok")
