import os, json
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf")
def ed(p, pairs):
    p = os.path.join(root, p)
    s = open(p, encoding="utf-8").read()
    for o, n in pairs:
        if o not in s: raise SystemExit("NF " + p + " " + o[:70])
        s = s.replace(o, n)
    open(p, "w", encoding="utf-8").write(s)

ed("compat/cc/RadioPeripheral.java", [("    /** The best directional radar aperture", '''    /**
     * Tunes the radio to the centre of the connected phased array (a dish is broadband, so the frequency is left alone).
     * A radar only works well when the carrier is inside the array's band; returns the frequency now in use.
     */
    @LuaFunction
    public final double tuneToAperture() throws LuaException {
        AntennaSpec ant = AntennaAssembly.scan(be.getLevel(), be.getBlockPos());
        AntennaSpec.Radiator best = null;
        for (AntennaSpec.Radiator r : ant.radiators) if (r.kind() == AntennaSpec.Kind.ARRAY && (best == null || r.elements() > best.elements())) best = r;
        if (best == null) return be.settings().hz();
        setFrequency(Math.max(best.f0Hz(), 100e6));
        return be.settings().hz();
    }

    /** The best directional radar aperture''')])

ed("nodes/NodeTypes.java", [
 ('''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.pulse, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then " + g.var(1) + " = {} end");''',
  '''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.pulse, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\\"radar: \\" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");'''),
 ('''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectBlocks, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then " + g.var(1) + " = {} end");''',
  '''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectBlocks, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\\"radar: \\" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");'''),
 ('''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectStructures, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then " + g.var(1) + " = {} end");''',
  '''                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectStructures, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\\"radar: \\" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");'''),
 ('        next(stmt("pulse", "Radar Pulse"', '''        next(stmt("tune_dish", "Tune To Array", "Radar", RADAR))
                .help("Sets the carrier to the centre of the connected phased array. Radar only works inside the array's band, so run this before pulsing.")
                .emit(g -> g.line("radio.tuneToAperture()"));
        next(stmt("pulse", "Radar Pulse"'''),
])
ed("nodes/NodeExamples.java", [('''                Node freq = n(g, "set_freq", 170, 20);
                Node loop = n(g, "forever", 340, 20);
                Node pulse''', '''                Node freq = n(g, "tune_dish", 170, 20);
                Node loop = n(g, "forever", 340, 20);
                Node pulse'''), ('                freq.values.put("Hz", "9.4G");\n                loop.values.put("Delay (s)", "0.25");', '                loop.values.put("Delay (s)", "0.25");')])

d = r"C:\Users\ztech\AppData\Roaming\ModrinthApp\profiles\w aeronautics modpack 1.0.0\createrf\nodes"
j = json.load(open(os.path.join(d, "new.json"), encoding="utf-8"))
for n in j["nodes"]:
    if n["id"] == 2:
        n["type"] = "tune_dish"; n["values"] = {}
json.dump(j, open(os.path.join(d, "new.json"), "w", encoding="utf-8"), indent=2)
print("ok")
