import os
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "gen_assets.py")
s = open(p, encoding="utf-8").read()
def r(o, n):
    global s
    if o not in s: raise SystemExit("NF " + o[:60])
    s = s.replace(o, n, 1)

r('def bs(name, obj):', '''# --- phased array: backplate, 4x4 grid of radiating elements, T/R electronics, corner posts
ar = [box([0.5, 0.5, 13], [15.5, 15.5, 16], "steel"), box([1, 1, 12, ], [15, 15, 13], "dark")]
for ix in range(4):
    for iy in range(4):
        x0 = 1.8 + ix * 3.4
        y0 = 1.8 + iy * 3.4
        ar.append(box([x0, y0, 11.4], [x0 + 2.4, y0 + 2.4, 12], "brass"))
        ar.append(box([x0 + 0.8, y0 + 0.8, 10.6], [x0 + 1.6, y0 + 1.6, 11.4], "coil"))
ar += [box([0, 0, 10.5], [1, 1, 16], "mast"), box([15, 0, 10.5], [16, 1, 16], "mast"),
       box([0, 15, 10.5], [1, 16, 16], "mast"), box([15, 15, 10.5], [16, 16, 16], "mast")]
model("antenna_array", T_ALL, ar)

def bs(name, obj):''')
r('for _n in ("antenna_helix", "antenna_patch", "antenna_loop"):', 'for _n in ("antenna_helix", "antenna_patch", "antenna_loop", "antenna_array"):')
r('for _n in ("antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch"):', 'for _n in ("antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch", "antenna_array"):')
r('"block.createrf.antenna_patch": "Patch Panel",', '"block.createrf.antenna_patch": "Patch Panel", "block.createrf.antenna_array": "Phased Array Panel",')
r('"antenna_loop", "antenna_patch"):\n    drop(n)', '"antenna_loop", "antenna_patch", "antenna_array"):\n    drop(n)')
r('shaped("node_programmer"', 'shaped("antenna_array", ["CRC", "ICI", "III"], {"I": I, "C": C, "R": R}, f"{MOD}:antenna_array", 2)\nshaped("node_programmer"')
r('"antenna_loop", "antenna_patch"]\njs(', '"antenna_loop", "antenna_patch", "antenna_array"]\njs(')
open(p, "w", encoding="utf-8").write(s)
print("patched")
