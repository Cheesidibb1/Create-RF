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


edit(os.path.join(root, "client", "ClientHooks.java"), [
    ("    public static void showBeams", """    public static void openNodes() {
        Minecraft.getInstance().setScreen(new NodeEditorScreen());
    }

    public static void showBeams"""),
])

edit(os.path.join(root, "client", "ClientSetup.java"), [
    ("""    private ClientSetup() {}""", """    public static final KeyMapping NODES = new KeyMapping("key.createrf.nodes", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.createrf");

    private ClientSetup() {}"""),
    ("modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(PTT));", "modBus.addListener((RegisterKeyMappingsEvent e) -> {\n            e.register(PTT);\n            e.register(NODES);\n        });"),
    ("            while (PTT.consumeClick()) {", """            while (NODES.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new NodeEditorScreen());
            }
            while (PTT.consumeClick()) {"""),
])

edit(os.path.join(root, "registry", "ModRegistry.java"), [
    ("""    public static final DeferredItem<SpectrumAnalyzerItem> ANALYZER""", """    public static final DeferredItem<com.createrf.item.NodeProgrammerItem> PROGRAMMER = ITEMS.register("node_programmer",
            () -> new com.createrf.item.NodeProgrammerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<SpectrumAnalyzerItem> ANALYZER"""),
    ("                        out.accept(ANALYZER.get());\n", "                        out.accept(ANALYZER.get());\n                        out.accept(PROGRAMMER.get());\n"),
])

# ponder: scene + registration
edit(os.path.join(root, "compat", "ponder", "RfScenes.java"), [
    ("""    public static void tuner(SceneBuilder scene, SceneBuildingUtil util) {""", """    public static void nodeEditor(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("node_editor", "The Node Programmer");
        scene.configureBasePlate(0, 0, 9);
        scene.showBasePlate();
        scene.idle(5);
        show(scene, util, 4, 1, 4);
        scene.world().showSection(util.select().fromTo(3, 2, 4, 5, 4, 4), Direction.DOWN);
        scene.world().showSection(util.select().position(7, 1, 4), Direction.WEST);
        scene.idle(25);
        scene.overlay().showText(90).text("Writing CC: Tweaked code by hand is slow. The Node Programmer is a visual editor that writes the Lua for you. Use the item, or press N anywhere.").pointAt(util.vector().topOf(7, 1, 4)).placeNearTarget();
        scene.idle(100);
        scene.addKeyframe();
        scene.overlay().showText(100).text("Pick nodes from the palette on the left. White pins carry the flow of the program; coloured pins carry numbers, text, true or false, and tables. Drag from an output pin to an input pin to wire them.").pointAt(util.vector().centerOf(4, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("Click the value beside an unwired input to type a constant. Frequencies accept 146.52M, 7.1k or 9.4G. Right-click a pin to unwire it, or a node's title bar to delete the node.").colored(PonderPalette.BLUE).pointAt(util.vector().centerOf(4, 2, 4)).placeNearTarget();
        scene.idle(110);
        scene.addKeyframe();
        scene.overlay().showText(100).text("The Lua on the right updates as you build. Press Copy Lua, open a computer beside the radio, run edit radar and paste with Ctrl+V. Save keeps the graph and the program on disk.").pointAt(util.vector().topOf(7, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.overlay().showText(100).text("The Example button loads working graphs: a message logger, a radar sweep logger that uses the dish, and a band scanner that finds the strongest signal.").colored(PonderPalette.GREEN).pointAt(util.vector().topOf(4, 1, 4)).placeNearTarget();
        scene.idle(110);
        scene.markAsFinished();
    }

    public static void tuner(SceneBuilder scene, SceneBuildingUtil util) {"""),
])
edit(os.path.join(root, "compat", "ponder", "RfPonderPlugin.java"), [
    ("""        helper.forComponents(id("walkie_talkie"))""", """        helper.forComponents(id("node_programmer")).addStoryBoard("diy_radar", RfScenes::nodeEditor, TAG);
        helper.forComponents(id("walkie_talkie"))"""),
    ('.add(id("antenna_helix"))', '.add(id("node_programmer")).add(id("antenna_helix"))'),
])

# assets
edit(os.path.join(here, "gen_assets.py"), [
    ("def tex_analyzer():", '''def tex_programmer():
    p = item_canvas()
    rect(p, 1, 2, 14, 14, (40, 48, 60, 255))
    rect(p, 1, 2, 14, 2, LIGHT)
    rect(p, 2, 3, 13, 13, BLACK)
    rect(p, 3, 4, 5, 6, CYAN)
    rect(p, 9, 4, 11, 6, GREEN)
    rect(p, 6, 9, 8, 11, BRASS)
    rect(p, 5, 5, 8, 5, WHITE)
    rect(p, 8, 5, 8, 10, WHITE)
    rect(p, 11, 7, 12, 7, WHITE)
    rect(p, 11, 7, 11, 11, WHITE)
    return p


def tex_analyzer():'''),
    ('"item/walkie_talkie": tex_walkie,', '"item/walkie_talkie": tex_walkie, "item/node_programmer": tex_programmer,'),
    ('for n in ("walkie_talkie", "spectrum_analyzer"):', 'for n in ("walkie_talkie", "spectrum_analyzer", "node_programmer"):'),
    ('"item.createrf.walkie_talkie": "Walkie-Talkie",', '"item.createrf.walkie_talkie": "Walkie-Talkie", "item.createrf.node_programmer": "Node Programmer", "screen.createrf.nodes": "Node Programmer", "key.createrf.nodes": "Open node programmer", "tooltip.createrf.programmer": "Use or press N: visual editor that writes Lua for CC: Tweaked computers.",'),
    ('shaped("antenna_dish",', 'shaped("node_programmer", ["PGP", "CRC", "III"], {"P": "minecraft:paper", "G": "minecraft:glass_pane", "C": C, "R": R, "I": I}, f"{MOD}:node_programmer")\nshaped("antenna_dish",'),
])
print("nodes wired")
