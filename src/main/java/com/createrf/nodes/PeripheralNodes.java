package com.createrf.nodes;

/**
 * Nodes for other ComputerCraft peripherals: monitors (GUIs, touch), printers, speakers, plus Advanced Peripherals
 * devices (chat box, player detector, energy detector, redstone integrator) and a generic "call any method" node.
 * Every node's Peripheral pin takes either a network name / side ("monitor_0", "left") or a peripheral type
 * ("monitor", "printer", "speaker", "chatBox"): it is looked up with peripheral.wrap, then peripheral.find.
 */
final class PeripheralNodes {
    private static final int PERI = 0xFF1F9E9E, AP = 0xFF9E3F8A;

    private PeripheralNodes() {}

    /** Lua expression that resolves the peripheral named on input pin {@code pin}, with a readable error. */
    private static String find(NodeGraph.Gen g, int pin) {
        String n = g.in(pin);
        return "assert(peripheral.wrap(" + n + ") or peripheral.find(" + n + "), \"no peripheral named or typed \" .. " + n + ")";
    }

    private static NodeType dev(String id, String title, String cat, int color, String def) {
        return NodeTypes.stmtNext(id, title, cat, color).in("Peripheral", PinType.TEXT, def);
    }

    private static String p(NodeGraph.Gen g) {
        return "_p" + g.id();
    }

    private static void open(NodeGraph.Gen g) {
        g.line("local " + p(g) + " = " + find(g, 1));
    }

    static void register() {
        // ---- monitor
        dev("mon_clear", "Monitor Clear", "Monitor", PERI, "monitor")
                .help("Clears a monitor and puts the cursor at 1,1. Peripheral is a name like monitor_0 or the type monitor.")
                .emit(g -> { open(g); g.line(p(g) + ".clear() " + p(g) + ".setCursorPos(1, 1)"); });
        dev("mon_scale", "Monitor Text Scale", "Monitor", PERI, "monitor").in("Scale 0.5-5", PinType.NUMBER, "1")
                .emit(g -> { open(g); g.line(p(g) + ".setTextScale(math.max(0.5, math.min(5, " + g.in(2) + ")))"); });
        dev("mon_write", "Monitor Write At", "Monitor", PERI, "monitor").in("X", PinType.NUMBER, "1").in("Y", PinType.NUMBER, "1").in("Text", PinType.TEXT, "hello")
                .help("Writes text at a column and row of the monitor.")
                .emit(g -> { open(g); g.line(p(g) + ".setCursorPos(" + g.in(2) + ", " + g.in(3) + ") " + p(g) + ".write(" + g.in(4) + ")"); });
        dev("mon_colors", "Monitor Colors", "Monitor", PERI, "monitor").in("Text color", PinType.TEXT, "white").in("Background", PinType.TEXT, "black").in("Fill screen", PinType.BOOL, "true")
                .help("Sets the colours for later writes. With Fill screen on it also clears the monitor so the whole background takes the new colour (this erases existing text). Colour names: white, orange, magenta, lightBlue, yellow, lime, pink, gray, lightGray, cyan, purple, blue, brown, green, red, black.")
                .emit(g -> {
                    open(g);
                    g.line(p(g) + ".setTextColor(colors[" + g.in(2) + "] or colors.white) " + p(g) + ".setBackgroundColor(colors[" + g.in(3) + "] or colors.black)");
                    g.line("if " + g.in(4) + " then " + p(g) + ".clear() " + p(g) + ".setCursorPos(1, 1) end");
                });
        dev("mon_bar", "Monitor Bar", "Monitor", PERI, "monitor").in("X", PinType.NUMBER, "1").in("Y", PinType.NUMBER, "1")
                .in("Width", PinType.NUMBER, "20").in("Value 0-1", PinType.NUMBER, "0.5").in("Color", PinType.TEXT, "lime")
                .help("Draws a progress bar: a grey track with a coloured fill. Good for energy, signal strength or fuel gauges.")
                .emit(g -> {
                    open(g);
                    String id = String.valueOf(g.id());
                    g.line("local _w" + id + " = math.max(1, math.floor(" + g.in(4) + "))");
                    g.line("local _f" + id + " = math.floor(math.max(0, math.min(1, " + g.in(5) + ")) * _w" + id + " + 0.5)");
                    g.line("local _bg" + id + " = " + p(g) + ".getBackgroundColor()");
                    g.line(p(g) + ".setCursorPos(" + g.in(2) + ", " + g.in(3) + ") " + p(g) + ".setBackgroundColor(colors.gray) " + p(g) + ".write(string.rep(\" \", _w" + id + "))");
                    g.line(p(g) + ".setCursorPos(" + g.in(2) + ", " + g.in(3) + ") " + p(g) + ".setBackgroundColor(colors[" + g.in(6) + "] or colors.lime) " + p(g) + ".write(string.rep(\" \", _f" + id + "))");
                    g.line(p(g) + ".setBackgroundColor(_bg" + id + ")");
                });
        dev("mon_size", "Monitor Size", "Monitor", PERI, "monitor").out("Width", PinType.NUMBER).out("Height", PinType.NUMBER)
                .emit(g -> { open(g); g.line("local " + g.var(1) + ", " + g.var(2) + " = " + p(g) + ".getSize()"); });
        NodeTypes.stmtNext("mon_touch", "Wait For Touch", "Monitor", PERI).out("X", PinType.NUMBER).out("Y", PinType.NUMBER).out("Monitor", PinType.TEXT)
                .help("Pauses until someone right-clicks an advanced monitor, then outputs the column, row and monitor name. Wire it to If nodes to build buttons.")
                .emit(g -> g.line("local _, " + g.var(3) + ", " + g.var(1) + ", " + g.var(2) + " = os.pullEvent(\"monitor_touch\")"));

        // ---- printer
        dev("prn_page", "Printer Print Page", "Printer", PERI, "printer").in("Title", PinType.TEXT, "Notes").in("Text", PinType.TEXT, "hello")
                .out("Printed", PinType.BOOL)
                .help("Prints one page: starts it, sets the title, writes the text (lines split at new lines, cut at the page height) and finishes it. Printed is false when out of ink or paper.")
                .emit(g -> {
                    open(g);
                    String id = String.valueOf(g.id());
                    g.line("local " + g.var(1) + " = " + p(g) + ".newPage()");
                    g.line("if " + g.var(1) + " then");
                    g.line("  " + p(g) + ".setPageTitle(" + g.in(2) + ")");
                    g.line("  local _pw" + id + ", _ph" + id + " = " + p(g) + ".getPageSize()");
                    g.line("  local _y" + id + " = 1");
                    g.line("  for _l" + id + " in ((" + g.in(3) + ") .. \"\\n\"):gmatch(\"(.-)\\n\") do");
                    g.line("    if _y" + id + " > _ph" + id + " then break end");
                    g.line("    " + p(g) + ".setCursorPos(1, _y" + id + ") " + p(g) + ".write(_l" + id + ") _y" + id + " = _y" + id + " + 1");
                    g.line("  end");
                    g.line("  " + g.var(1) + " = " + p(g) + ".endPage()");
                    g.line("end");
                });
        dev("prn_levels", "Printer Levels", "Printer", PERI, "printer").out("Ink", PinType.NUMBER).out("Paper", PinType.NUMBER)
                .emit(g -> { open(g); g.line("local " + g.var(1) + ", " + g.var(2) + " = " + p(g) + ".getInkLevel(), " + p(g) + ".getPaperLevel()"); });

        // ---- speaker
        dev("spk_note", "Speaker Play Note", "Speaker", PERI, "speaker").in("Instrument", PinType.TEXT, "harp").in("Volume 0-3", PinType.NUMBER, "1").in("Pitch 0-24", PinType.NUMBER, "12")
                .help("Instruments: harp, basedrum, snare, hat, bass, flute, bell, guitar, chime, xylophone, iron_xylophone, cow_bell, didgeridoo, bit, banjo, pling.")
                .emit(g -> { open(g); g.line(p(g) + ".playNote(" + g.in(2) + ", " + g.in(3) + ", " + g.in(4) + ")"); });
        dev("spk_sound", "Speaker Play Sound", "Speaker", PERI, "speaker").in("Sound", PinType.TEXT, "minecraft:entity.experience_orb.pickup")
                .in("Volume 0-3", PinType.NUMBER, "1").in("Pitch 0-2", PinType.NUMBER, "1")
                .emit(g -> { open(g); g.line(p(g) + ".playSound(" + g.in(2) + ", " + g.in(3) + ", " + g.in(4) + ")"); });

        // ---- Advanced Peripherals
        dev("chat_send", "Chat Box Broadcast", "Advanced Peripherals", AP, "chatBox").in("Message", PinType.TEXT, "hello").in("Prefix", PinType.TEXT, "RF")
                .help("Sends a chat message to everyone (Advanced Peripherals chat box).")
                .emit(g -> { open(g); g.line(p(g) + ".sendMessage(" + g.in(2) + ", " + g.in(3) + ")"); });
        dev("chat_to", "Chat Box Whisper", "Advanced Peripherals", AP, "chatBox").in("Message", PinType.TEXT, "hello").in("Player", PinType.TEXT, "").in("Prefix", PinType.TEXT, "RF")
                .emit(g -> { open(g); g.line(p(g) + ".sendMessageToPlayer(" + g.in(2) + ", " + g.in(3) + ", " + g.in(4) + ")"); });
        dev("player_online", "Online Players", "Advanced Peripherals", AP, "playerDetector").out("Players", PinType.TABLE)
                .emit(g -> { open(g); g.line("local " + g.var(1) + " = " + p(g) + ".getOnlinePlayers()"); });
        dev("player_range", "Players In Range", "Advanced Peripherals", AP, "playerDetector").in("Range blocks", PinType.NUMBER, "32").out("Players", PinType.TABLE)
                .emit(g -> { open(g); g.line("local " + g.var(1) + " = " + p(g) + ".getPlayersInRange(" + g.in(2) + ")"); });
        dev("energy_rate", "Energy Detector Rate", "Advanced Peripherals", AP, "energyDetector").out("FE per tick", PinType.NUMBER).out("Limit", PinType.NUMBER)
                .emit(g -> { open(g); g.line("local " + g.var(1) + ", " + g.var(2) + " = " + p(g) + ".getTransferRate(), " + p(g) + ".getTransferRateLimit()"); });
        dev("energy_limit", "Energy Detector Limit", "Advanced Peripherals", AP, "energyDetector").in("FE per tick", PinType.NUMBER, "1000")
                .emit(g -> { open(g); g.line(p(g) + ".setTransferRateLimit(" + g.in(2) + ")"); });
        dev("ri_set", "Redstone Integrator Set", "Advanced Peripherals", AP, "redstoneIntegrator").in("Side", PinType.TEXT, "top").in("On", PinType.BOOL, "true")
                .emit(g -> { open(g); g.line(p(g) + ".setOutput(" + g.in(2) + ", " + g.in(3) + ")"); });
        dev("ri_get", "Redstone Integrator Input", "Advanced Peripherals", AP, "redstoneIntegrator").in("Side", PinType.TEXT, "top").out("On", PinType.BOOL)
                .emit(g -> { open(g); g.line("local " + g.var(1) + " = " + p(g) + ".getInput(" + g.in(2) + ")"); });

        // ---- generic
        dev("call_peripheral", "Call Peripheral Method", "Peripherals", PERI, "").in("Method", PinType.TEXT, "getSize")
                .in("Arg 1", PinType.ANY, "").in("Arg 2", PinType.ANY, "").in("Arg 3", PinType.ANY, "").out("Result", PinType.ANY)
                .help("Calls any method of any peripheral (Create blocks, Advanced Peripherals bridges, modems...). Empty unwired arguments are left out. Result is the first return value.")
                .emit(g -> {
                    open(g);
                    StringBuilder args = new StringBuilder();
                    for (int i = 3; i <= 5; i++) {
                        String a = g.in(i);
                        if (a.equals("\"\"")) continue;
                        if (args.length() > 0) args.append(", ");
                        args.append(a);
                    }
                    g.line("local " + g.var(1) + " = " + p(g) + "[" + g.in(2) + "](" + args + ")");
                });
        NodeTypes.pureNode("peripheral_present", "Peripheral Present", "Peripherals", PERI).in("Peripheral", PinType.TEXT, "monitor").out("Present", PinType.BOOL)
                .expr((g, o) -> "(peripheral.isPresent(" + g.in(0) + ") or peripheral.find(" + g.in(0) + ") ~= nil)");
        NodeTypes.stmtNext("foreach_item", "For Each Item", "Peripherals", PERI).in("Table", PinType.TABLE).out("Next", PinType.EXEC)
                .out("Each", PinType.EXEC).out("Item", PinType.ANY).out("Index", PinType.NUMBER)
                .help("Runs Each for every entry of a table (such as a player list), then continues with Next.")
                .emit(g -> {
                    g.line("local " + g.var(2) + ", " + g.var(3) + " = \"\", 0");
                    g.line("for _i" + g.id() + ", _v" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  " + g.var(2) + ", " + g.var(3) + " = _v" + g.id() + ", _i" + g.id());
                    g.block("Each");
                    g.line("end");
                });
    }
}
