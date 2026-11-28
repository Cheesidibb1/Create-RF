import os, re
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")

# registry: use CoaxBlock
p = os.path.join(root, "registry", "ModRegistry.java")
s = open(p, encoding="utf-8").read()
s = s.replace('public static final DeferredBlock<AntennaPartBlock> COAX = BLOCKS.register("antenna_coax", () -> new AntennaPartBlock(Part.COAX, metal()));',
              'public static final DeferredBlock<com.createrf.block.CoaxBlock> COAX = BLOCKS.register("antenna_coax", () -> new com.createrf.block.CoaxBlock(metal()));')
open(p, "w", encoding="utf-8").write(s)

# assets generator: replace the coax model, blockstate and item model
g = os.path.join(here, "gen_assets.py")
s = open(g, encoding="utf-8").read()
a = s.index("# --- coax junction")
b = s.index("# --- lattice mast")
coax_models = '''# --- coax: a slim cable. Core always drawn, one arm per connected side (multipart blockstate)
model("antenna_coax_core", T_ALL, [box([6, 6, 6], [10, 10, 10], "dark"), box([5.5, 5.5, 7.25], [10.5, 10.5, 8.75], "brass"),
                                   box([7.25, 5.5, 5.5], [8.75, 10.5, 10.5], "brass")])
model("antenna_coax_arm", T_ALL, [box([6.5, 6.5, 0], [9.5, 9.5, 6], "dark"), box([5.75, 5.75, 0], [10.25, 10.25, 1.5], "brass")])
model("antenna_coax_item", T_ALL, [box([6, 6, 6], [10, 10, 10], "dark"), box([5.5, 5.5, 7.25], [10.5, 10.5, 8.75], "brass"),
                                   box([6.5, 6.5, 0], [9.5, 9.5, 6], "dark"), box([5.75, 5.75, 0], [10.25, 10.25, 1.5], "brass"),
                                   box([6.5, 6.5, 10], [9.5, 9.5, 16], "dark"), box([5.75, 5.75, 14.5], [10.25, 10.25, 16], "brass")])

'''
s = s[:a] + coax_models + s[b:]
s = s.replace('for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial"):\n    bs(n,',
              'for n in ("antenna_tuner", "antenna_mast", "antenna_coil", "antenna_radial"):\n    bs(n,')
s = s.replace('el = {}\nfor f in', '''arm_rot = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
bs("antenna_coax", {"multipart": [{"apply": {"model": f"{MOD}:block/antenna_coax_core"}}] + [
    {"when": {d: "true"}, "apply": {"model": f"{MOD}:block/antenna_coax_arm", **r}} for d, r in arm_rot.items()]})
el = {}
for f in''', 1)
s = s.replace('for n in ("radio", "antenna_tuner", "antenna_coax", "antenna_mast"', 'for n in ("radio", "antenna_tuner", "antenna_mast"')
s = s.replace('js(os.path.join(A, "models", "item", "antenna_element.json")',
              'js(os.path.join(A, "models", "item", "antenna_coax.json"), {"parent": f"{MOD}:block/antenna_coax_item"})\njs(os.path.join(A, "models", "item", "antenna_element.json")', 1)
open(g, "w", encoding="utf-8").write(s)
print("ok")
