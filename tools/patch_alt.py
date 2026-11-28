import os, json
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")

p = os.path.join(root, "CreateRF.java")
s = open(p, encoding="utf-8").read()
s = s.replace("        ModRegistry.register(modBus);\n",
              "        ModRegistry.register(modBus);\n        if (ModList.get().isLoaded(\"create\")) com.createrf.registry.CreateRegistry.register(modBus);\n", 1)
open(p, "w", encoding="utf-8").write(s)

p = os.path.join(root, "registry", "ModRegistry.java")
s = open(p, encoding="utf-8").read()
s = s.replace("                        out.accept(DISH_ITEM.get());\n",
              "                        out.accept(DISH_ITEM.get());\n"
              "                        if (net.neoforged.fml.ModList.get().isLoaded(\"create\")) out.accept(CreateRegistry.ALTERNATOR_ITEM.get());\n", 1)
open(p, "w", encoding="utf-8").write(s)

# assets: model, blockstate, item model, lang, loot, recipe, tag - written by gen_assets (patched below)
g = os.path.join(here, "gen_assets.py")
s = open(g, encoding="utf-8").read()
if "alternator" not in s:
    s = s.replace("# blockstates", "# blockstates", 1)
    add_model = '''
# --- alternator (Create): steel can with copper windings and a brass shaft through the axis
model("alternator", T_ALL, [
    box([3, 2, 3], [13, 14, 13], "steel"),
    box([2.5, 4, 2.5], [13.5, 6, 13.5], "coil"), box([2.5, 7, 2.5], [13.5, 9, 13.5], "coil"), box([2.5, 10, 2.5], [13.5, 12, 13.5], "coil"),
    box([4, 14, 4], [12, 15, 12], "dark"), box([4, 1, 4], [12, 2, 12], "dark"),
    box([6, 0, 6], [10, 16, 10], "brass"),
    box([7, 15, 7], [9, 16, 9], "dark"),
])
'''
    s = s.replace("def bs(name, obj):", add_model + "\n\ndef bs(name, obj):", 1)
    s = s.replace('bs("antenna_element", {"variants": el})',
                  'bs("antenna_element", {"variants": el})\n'
                  'bs("alternator", {"variants": {"axis=y": {"model": f"{MOD}:block/alternator"}, "axis=x": {"model": f"{MOD}:block/alternator", "x": 90, "y": 90},'
                  ' "axis=z": {"model": f"{MOD}:block/alternator", "x": 90}}})', 1)
    s = s.replace('js(os.path.join(A, "models", "item", "antenna_coax.json")',
                  'js(os.path.join(A, "models", "item", "alternator.json"), {"parent": f"{MOD}:block/alternator"})\njs(os.path.join(A, "models", "item", "antenna_coax.json")', 1)
    s = s.replace('"block.createrf.antenna_dish": "Dish Panel",', '"block.createrf.antenna_dish": "Dish Panel", "block.createrf.alternator": "Alternator",', 1)
    s = s.replace("# ---------------------------------------------------------------- recipes",
                  '''COND = [{"type": "neoforge:mod_loaded", "modid": "create"}]
js(os.path.join(D, "loot_table", "blocks", "alternator.json"),
   {"neoforge:conditions": COND, "type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": f"{MOD}:alternator"}],
                                                                        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
js(os.path.join(D, "recipe", "alternator.json"),
   {"neoforge:conditions": COND, "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["ICI", "CSC", "ICI"],
    "key": {"I": {"item": "minecraft:iron_ingot"}, "C": {"item": "minecraft:copper_ingot"}, "S": {"item": "create:shaft"}},
    "result": {"id": f"{MOD}:alternator", "count": 1}})

# ---------------------------------------------------------------- recipes''', 1)
    s = s.replace('{"values": [f"{MOD}:radio"] + [f"{MOD}:{p}" for p in parts]})',
                  '{"values": [f"{MOD}:radio"] + [f"{MOD}:{p}" for p in parts] + [{"id": f"{MOD}:alternator", "required": False}]})', 1)
open(g, "w", encoding="utf-8").write(s)
print("patched")
