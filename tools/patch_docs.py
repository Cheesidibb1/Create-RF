import os
here = os.path.dirname(os.path.abspath(__file__))
p = os.path.join(here, "..", "src", "main", "java", "com", "createrf", "compat", "ponder", "RfScenes.java")
s = open(p, encoding="utf-8").read()
marker = '''        scene.overlay().showText(90).text("With no antenna it uses a built-in half metre whip. Attach real antenna blocks to its faces for range and gain.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(100);
'''
add = '''        scene.overlay().showText(100).text("With Create installed, an Alternator turns shaft rotation into FE for any radio touching it: 2 FE per tick per RPM at 4 stress units per RPM.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(radio)).placeNearTarget();
        scene.idle(110);
'''
if "Alternator" not in s:
    s = s.replace(marker, marker + add, 1)
open(p, "w", encoding="utf-8").write(s)

r = os.path.join(here, "..", "README.md")
t = open(r, encoding="utf-8").read()
t = t.replace("| **Spectrum Analyzer** |", "| **Alternator** (Create) | Shaft rotation to FE: 2 FE/t per RPM at 4 SU per RPM, pushed into any touching radio or battery. Exists only when Create is installed. |\n| **Spectrum Analyzer** |", 1)
t = t.replace("| **Create** | Contraptions as rigid block frames", "| **Create** | Rotational power through the Alternator; contraptions as rigid block frames", 1)
open(r, "w", encoding="utf-8").write(t)
print("ok")
