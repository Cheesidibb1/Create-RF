import os
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf")
def ed(p, pairs):
    p = os.path.join(root, p)
    s = open(p, encoding="utf-8").read()
    for o, n in pairs:
        if o not in s: raise SystemExit("NF " + o[:70])
        s = s.replace(o, n, 1)
    open(p, "w", encoding="utf-8").write(s)

ed("nodes/NodeTypes.java", [
 ('''                    g.line("for _, _e" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7) + ", " + g.var(8)
                            + " = _e" + g.id() + ".kind, _e" + g.id() + ".name, _e" + g.id() + ".range, _e" + g.id() + ".bearing, _e" + g.id()''',
  '''                    // declared outside the loop so they stay usable after it (holding the last echo, or empty/0 when none)
                    g.line("local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7) + ", " + g.var(8)
                            + " = \\"\\", \\"\\", 0, 0, 0, 0, 0");
                    g.line("for _, _e" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7) + ", " + g.var(8)
                            + " = _e" + g.id() + ".kind, _e" + g.id() + ".name, _e" + g.id() + ".range, _e" + g.id() + ".bearing, _e" + g.id()'''),
 ('''                    g.line("for _, _h" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = _h"''',
  '''                    // declared outside the loop so they stay usable after it (holding the last hit, or empty/0 when none)
                    g.line("local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = \\"\\", \\"\\", 0, 0, 0, 0");
                    g.line("for _, _h" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = _h"'''),
])
ed("item/SpectrumAnalyzerItem.java", [
 ('''            beams.add(new com.createrf.net.RfPackets.Beam(spec.phaseCentre.x, spec.phaseCentre.y, spec.phaseCentre.z,
                    r.boresight().x, r.boresight().y, r.boresight().z, (float) h3, (float) h10, 40f, colors[i++ % colors.length]));''',
  '''            // radar apertures (dish, phased array) are drawn out to the radar's range so a pencil beam is visible
            boolean radar = (r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY) && hz >= 100e6;
            float len = radar ? (float) Math.min(com.createrf.rf.Radar.maxRange(), 256) : 40f;
            beams.add(new com.createrf.net.RfPackets.Beam(spec.phaseCentre.x, spec.phaseCentre.y, spec.phaseCentre.z,
                    r.boresight().x, r.boresight().y, r.boresight().z, (float) h3, (float) h10, len, radar ? 0xFF4040 : colors[i++ % colors.length]));'''),
])
print("ok")
