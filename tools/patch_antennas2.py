import os
here = os.path.dirname(os.path.abspath(__file__))
root = os.path.join(here, "..", "src", "main", "java", "com", "createrf")


def edit(path, pairs):
    s = open(path, encoding="utf-8").read()
    for old, new in pairs:
        if old not in s:
            raise SystemExit(f"NOT FOUND in {path}: {old[:70]!r}")
        s = s.replace(old, new, 1)
    open(path, "w", encoding="utf-8").write(s)


# cosmetic: drop a dead condition from the previous patch
edit(os.path.join(root, "block", "AntennaPartBlock.java"), [
    ("            if (player.isShiftKeyDown() && part != Part.ELEMENT && player.getMainHandItem().isEmpty() && false) return InteractionResult.PASS;\n", ""),
])

# ---- registry
edit(os.path.join(root, "registry", "ModRegistry.java"), [
    ("""    public static final DeferredBlock<AntennaPartBlock> DISH =""", """    public static final DeferredBlock<AntennaPartBlock> HELIX = BLOCKS.register("antenna_helix", () -> new AntennaPartBlock(Part.HELIX, metal()));
    public static final DeferredBlock<AntennaPartBlock> DISCONE = BLOCKS.register("antenna_discone", () -> new AntennaPartBlock(Part.DISCONE, metal()));
    public static final DeferredBlock<AntennaPartBlock> LOOP = BLOCKS.register("antenna_loop", () -> new AntennaPartBlock(Part.LOOP, metal()));
    public static final DeferredBlock<AntennaPartBlock> PATCH = BLOCKS.register("antenna_patch", () -> new AntennaPartBlock(Part.PATCH, metal()));
    public static final DeferredBlock<AntennaPartBlock> DISH ="""),
    ("""    public static final DeferredItem<WalkieTalkieItem> WALKIE""", """    public static final DeferredItem<BlockItem> HELIX_ITEM = ITEMS.registerSimpleBlockItem("antenna_helix", HELIX);
    public static final DeferredItem<BlockItem> DISCONE_ITEM = ITEMS.registerSimpleBlockItem("antenna_discone", DISCONE);
    public static final DeferredItem<BlockItem> LOOP_ITEM = ITEMS.registerSimpleBlockItem("antenna_loop", LOOP);
    public static final DeferredItem<BlockItem> PATCH_ITEM = ITEMS.registerSimpleBlockItem("antenna_patch", PATCH);
    public static final DeferredItem<WalkieTalkieItem> WALKIE"""),
    ("                        out.accept(DISH_ITEM.get());\n", """                        out.accept(DISH_ITEM.get());
                        out.accept(HELIX_ITEM.get());
                        out.accept(DISCONE_ITEM.get());
                        out.accept(LOOP_ITEM.get());
                        out.accept(PATCH_ITEM.get());
"""),
])

# ---- ponder: scene, schematic, registration
edit(os.path.join(root, "compat", "ponder", "RfScenes.java"), [
    ("""    public static void tuner(SceneBuilder scene, SceneBuildingUtil util) {""", """    public static void moreAntennas(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("more_antennas", "Helix, Discone, Loop and Patch");
        scene.configureBasePlate(0, 0, 11);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 5, 1, 5);
        scene.idle(15);
        scene.world().showSection(util.select().position(5, 1, 6), Direction.NORTH);
        scene.idle(20);
        scene.overlay().showText(100).text("The helix is a wideband, circularly polarised beam. Each turn adds gain: G = 15 N (C / wavelength)^2 (S / wavelength). It works over about 1.6 to 1 in frequency around c / circumference.").pointAt(util.vector().topOf(5, 1, 6)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(6, 1, 5), Direction.WEST);
        scene.idle(20);
        scene.overlay().showText(100).text("The discone is a compact omnidirectional antenna that works across a ten to one range, from c / 4H upward. It suits scanning and an all round base station.").pointAt(util.vector().topOf(6, 1, 5)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(4, 1, 5), Direction.EAST);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(4, 1, 5), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("The magnetic loop is tiny and very narrow. Right-click to turn its capacitor, from 3 MHz upward. It has a figure eight pattern with nulls along its axis, which rejects noise on HF.").pointAt(util.vector().topOf(4, 1, 5)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.world().showSection(util.select().position(5, 1, 4), Direction.SOUTH);
        scene.idle(20);
        scene.overlay().showControls(util.vector().topOf(5, 1, 4), Pointing.DOWN, 50).rightClick();
        scene.idle(10);
        scene.overlay().showText(100).text("The patch panel is a flat UHF and microwave antenna with a wide beam. Right-click to change its size and resonance. Panels in a group add 3 dB each time their number doubles.").colored(PonderPalette.BLUE).pointAt(util.vector().topOf(5, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(90).text("Open the antenna tuner to see every antenna's response, and use the spectrum analyzer on a directional one to show its beam in the world.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(5, 1, 5)).placeNearTarget();
        scene.idle(100);
        scene.markAsFinished();
    }

    public static void tuner(SceneBuilder scene, SceneBuildingUtil util) {"""),
])
edit(os.path.join(root, "compat", "ponder", "RfPonderPlugin.java"), [
    ("""        helper.forComponents(id("walkie_talkie"))""", """        helper.forComponents(id("antenna_helix"), id("antenna_discone"), id("antenna_loop"), id("antenna_patch"))
                .addStoryBoard("more_antennas", RfScenes::moreAntennas, TAG);
        helper.forComponents(id("walkie_talkie"))"""),
    (""".add(id("antenna_element")).add(id("antenna_dish"));""", """.add(id("antenna_element")).add(id("antenna_dish"))
                .add(id("antenna_helix")).add(id("antenna_discone")).add(id("antenna_loop")).add(id("antenna_patch"));"""),
])
edit(os.path.join(here, "gen_ponder.py"), [
    ("""# ---------------------------------------------------------------- 7. link""", """# ---------------------------------------------------------------- 6b. more_antennas
b = {}
plate(11, b)
b[(5, 1, 5)] = radio("south")
b[(5, 1, 6)] = rf("antenna_helix", facing="south", size=14)
b[(6, 1, 5)] = rf("antenna_discone", facing="north", size=0)
b[(4, 1, 5)] = rf("antenna_loop", facing="north", size=10)
b[(5, 1, 4)] = rf("antenna_patch", facing="north", size=12)
write("more_antennas", (11, 4, 11), b)

# ---------------------------------------------------------------- 7. link"""),
])

# ---- assets
edit(os.path.join(here, "gen_assets.py"), [
    ("def bs(name, obj):", '''# --- helix: copper turns around a spine, ground plane at the back (model along Z, pointing north)
hel = [box([7.25, 7.25, 0], [8.75, 8.75, 14], "dark"), box([2, 2, 14], [14, 14, 16], "brass"), box([6, 6, 13, ], [10, 10, 14], "dark")]
for i in range(13):
    side = i % 4
    z = 0.5 + i
    if side == 0:
        hel.append(box([4, 10.5, z], [12, 12, z + 1.1], "coil"))
    elif side == 1:
        hel.append(box([10.5, 4, z], [12, 12, z + 1.1], "coil"))
    elif side == 2:
        hel.append(box([4, 4, z], [12, 5.5, z + 1.1], "coil"))
    else:
        hel.append(box([4, 4, z], [5.5, 12, z + 1.1], "coil"))
model("antenna_helix", T_ALL, hel)

# --- discone: feed, cone of stacked discs, rim, top disc with spokes
dc = [box([6.5, 0, 6.5], [9.5, 1.5, 9.5], "brass"), box([7.25, 1.5, 7.25], [8.75, 4, 8.75], "dark")]
for i in range(8):
    w_ = 2.5 + i * 1.3
    dc.append(box([8 - w_ / 2, 2 + i * 1.3, 8 - w_ / 2], [8 + w_ / 2, 3.2 + i * 1.3, 8 + w_ / 2], "mast"))
dc += [box([4.5, 12.5, 4.5], [11.5, 13.5, 11.5], "steel"), box([7.4, 13.5, 7.4], [8.6, 16, 8.6], "mast"),
       box([1.5, 14, 7.5], [14.5, 14.7, 8.5], "mast"), box([7.5, 14, 1.5], [8.5, 14.7, 14.5], "mast")]
model("antenna_discone", T_ALL, dc)

# --- magnetic loop: octagonal copper ring in the XY plane, capacitor box underneath
lp = [box([4.5, 13.5, 7.25], [11.5, 15, 8.75], "coil"), box([4.5, 1, 7.25], [11.5, 2.5, 8.75], "coil"),
      box([1, 4.5, 7.25], [2.5, 11.5, 8.75], "coil"), box([13.5, 4.5, 7.25], [15, 11.5, 8.75], "coil")]
for cx, cy, ang in ((3.2, 12.8, -45), (12.8, 12.8, 45), (3.2, 3.2, 45), (12.8, 3.2, -45)):
    lp.append(box([cx - 2.2, cy - 0.75, 7.25], [cx + 2.2, cy + 0.75, 8.75], "coil", rot={"origin": [cx, cy, 8], "axis": "z", "angle": ang}))
lp += [box([6, 0, 6.5], [10, 2, 9.5], "brass"), box([7.25, 2, 7.25], [8.75, 4, 8.75], "dark"),
       box([7.25, 4, 7.4], [8.75, 5, 8.6], "brass")]
model("antenna_loop", T_ALL, lp)

# --- patch panel: backplate, dielectric, copper patch, feed pin, corner screws
ph = [box([1, 1, 13.5], [15, 15, 16], "steel"), box([1.5, 1.5, 12.5], [14.5, 14.5, 13.5], "dark"),
      box([3.5, 3.5, 12, ], [12.5, 12.5, 12.6], "brass"), box([7.4, 7.4, 10.5], [8.6, 8.6, 12], "brass")]
for x in (1.5, 13):
    for y in (1.5, 13):
        ph.append(box([x, y, 12.2], [x + 1.5, y + 1.5, 13.5], "mast"))
model("antenna_patch", T_ALL, ph)

def bs(name, obj):'''),
    ('bs("alternator",', '''_fr = {"north": {}, "east": {"y": 90}, "south": {"y": 180}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
for _n in ("antenna_helix", "antenna_patch", "antenna_loop"):
    bs(_n, {"variants": {f"facing={f}": {"model": f"{MOD}:block/{_n}", **r} for f, r in _fr.items()}})
bs("antenna_discone", {"variants": {"": {"model": f"{MOD}:block/antenna_discone"}}})
bs("alternator",'''),
    ('js(os.path.join(A, "models", "item", "alternator.json")', '''for _n in ("antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch"):
    js(os.path.join(A, "models", "item", _n + ".json"), {"parent": f"{MOD}:block/{_n}"})
js(os.path.join(A, "models", "item", "alternator.json")'''),
    ('"block.createrf.alternator": "Alternator",', '"block.createrf.alternator": "Alternator", "block.createrf.antenna_helix": "Helix Antenna", "block.createrf.antenna_discone": "Discone Antenna", "block.createrf.antenna_loop": "Magnetic Loop", "block.createrf.antenna_patch": "Patch Panel",'),
    ('for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish"):\n    drop(n)',
     'for n in ("antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish", "antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch"):\n    drop(n)'),
    ('shaped("antenna_dish",', '''shaped("antenna_helix", ["C C", " I ", "C C"], {"I": I, "C": C}, f"{MOD}:antenna_helix", 2)
shaped("antenna_discone", [" I ", "ICI", "III"], {"I": I, "C": C}, f"{MOD}:antenna_discone")
shaped("antenna_loop", ["CCC", "C C", "CCC"], {"C": C}, f"{MOD}:antenna_loop")
shaped("antenna_patch", ["ICI", "CCC"], {"I": I, "C": C}, f"{MOD}:antenna_patch", 2)
shaped("antenna_dish",'''),
    ('parts = ["antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish"]',
     'parts = ["antenna_tuner", "antenna_coax", "antenna_mast", "antenna_coil", "antenna_radial", "antenna_element", "antenna_dish", "antenna_helix", "antenna_discone", "antenna_loop", "antenna_patch"]'),
])
print("ok")
