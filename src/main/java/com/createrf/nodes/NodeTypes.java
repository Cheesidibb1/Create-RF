package com.createrf.nodes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The node catalogue. Flow nodes are blue, radio green, logic and math amber, input/output purple. */
public final class NodeTypes {
    private static final Map<String, NodeType> ALL = new LinkedHashMap<>();

    private static final int FLOW = 0xFF3A7BD5, RADIO = 0xFF2E9E6B, RADAR = 0xFFC2603A, MATH = 0xFFB07A2E, IO = 0xFF8A4FBF, VAR = 0xFF5A6A7A;

    private NodeTypes() {}

    public static NodeType byId(String id) {
        return ALL.get(id);
    }

    public static List<NodeType> all() {
        return new ArrayList<>(ALL.values());
    }

    private static NodeType reg(NodeType t) {
        ALL.put(t.id, t);
        return t;
    }

    /** Statement node with an exec input; add the continuation with {@link #next}. */
    private static NodeType stmt(String id, String title, String cat, int color) {
        return reg(new NodeType(id, title, cat, color).in("In", PinType.EXEC));
    }

    private static NodeType next(NodeType t) {
        return t.out("Next", PinType.EXEC);
    }

    static NodeType stmtNext(String id, String title, String cat, int color) {
        return next(stmt(id, title, cat, color));
    }

    static NodeType pureNode(String id, String title, String cat, int color) {
        return pure(id, title, cat, color);
    }

    private static NodeType pure(String id, String title, String cat, int color) {
        return reg(new NodeType(id, title, cat, color));
    }

    static {
        // ---- flow
        reg(new NodeType("start", "On Start", "Flow", FLOW).out("Next", PinType.EXEC)
                .help("Entry point. The program runs the flow wired from here.")
                .emit(g -> { }));
        next(stmt("forever", "Repeat Forever", "Flow", FLOW)).in("Delay (s)", PinType.NUMBER, "0.1").out("Body", PinType.EXEC)
                .help("Runs Body again and again, sleeping Delay seconds each time.")
                .emit(g -> {
                    g.line("while true do");
                    g.block("Body");
                    g.line("  sleep(" + g.in(1) + ")");
                    g.line("end");
                });
        // forever has no continuation: drop its Next pin so nothing is wired after an infinite loop
        NodeType f = ALL.get("forever");
        f.out.remove(f.outIndex("Next"));

        next(stmt("if", "If", "Flow", FLOW)).in("Condition", PinType.BOOL, "true").out("True", PinType.EXEC).out("False", PinType.EXEC)
                .help("Runs True or False depending on Condition, then continues with Next.")
                .emit(g -> {
                    g.line("if " + g.in(1) + " then");
                    g.block("True");
                    if (g.connected("False")) {
                        g.line("else");
                        g.block("False");
                    }
                    g.line("end");
                });
        next(stmt("wait", "Wait", "Flow", FLOW)).in("Seconds", PinType.NUMBER, "1")
                .emit(g -> g.line("sleep(" + g.in(1) + ")"));
        next(stmt("wait_message", "Wait For Message", "Flow", FLOW))
                .out("Sender", PinType.TEXT).out("Text", PinType.TEXT).out("Frequency", PinType.NUMBER)
                .out("SNR dB", PinType.NUMBER).out("RSSI dBm", PinType.NUMBER).out("Clean", PinType.BOOL)
                .help("Pauses until the radio decodes a message, then outputs its details.")
                // event args: name, side, sender, text, hz, mode, snr, rssi, clean; outputs: Next=0 Sender=1 Text=2 Frequency=3 SNR=4 RSSI=5 Clean=6
                .emit(g -> g.line("local _, _, " + g.var(1) + ", " + g.var(2) + ", " + g.var(3) + ", _, " + g.var(4) + ", "
                        + g.var(5) + ", " + g.var(6) + " = os.pullEvent(\"rf_message\")"));

        // ---- radio
        next(stmt("select_radio", "Select Radio", "Radio", RADIO)).in("Radio", PinType.TEXT, "rf_radio_0")
                .help("Chooses which radio the following radio nodes control, by side or network name (see the peripherals command). rf_radio_0, rf_radio_1... mean the first, second... radio in alphabetical order of their names. Needed when a computer has two radios, such as a comm radio and a link radio.")
                .emit(g -> g.line("radio = (function(n) local w = peripheral.wrap(n) if w then return w end local t = {} for _, nm in ipairs(peripheral.getNames()) do if peripheral.getType(nm) == 'rf_radio' then t[#t + 1] = nm end end table.sort(t) local i = tonumber(string.match(n, 'rf_radio_(%d+)$')) if i and t[i + 1] then return peripheral.wrap(t[i + 1]) end error('no radio ' .. n .. '; radios found: ' .. (#t > 0 and table.concat(t, ', ') or 'none')) end)(" + g.in(1) + ")"));
        next(stmt("set_freq", "Set Frequency", "Radio", RADIO)).in("Hz", PinType.NUMBER, "146.52M")
                .help("Tunes the radio. Accepts 146.52M, 7.1M, 100k, 9.4G.")
                .emit(g -> g.line("radio.setFrequency(" + g.in(1) + ")"));
        next(stmt("set_mode", "Set Mode", "Radio", RADIO)).in("Mode", PinType.TEXT, "NFM")
                .help("CW, SSB, AM, NFM, WFM or DATA.")
                .emit(g -> g.line("radio.setMode(" + g.in(1) + ")"));
        next(stmt("set_power", "Set Power", "Radio", RADIO)).in("Watts", PinType.NUMBER, "5")
                .emit(g -> g.line("radio.setPower(" + g.in(1) + ")"));
        next(stmt("set_listen", "Set Listening", "Radio", RADIO)).in("On", PinType.BOOL, "true")
                .emit(g -> g.line("radio.setListening(" + g.in(1) + ")"));
        next(stmt("transmit", "Transmit", "Radio", RADIO)).in("Text", PinType.TEXT, "hello").in("On Hz", PinType.NUMBER, "0")
                .help("Sends a text transmission on the current frequency and mode, or on On Hz when that is not 0 (without retuning the radio).")
                .emit(g -> g.line("radio.transmit(" + g.in(1) + (g.in(2).equals("0") ? "" : ", " + g.in(2)) + ")"));
        next(stmt("listen_also", "Also Listen On", "Radio", RADIO)).in("Hz", PinType.NUMBER, "1.9821M")
                .help("Makes the radio hear this frequency as well as its tuned one (up to 8). Wait For Message then reports each message with its own frequency, so one radio can relay between two bands.")
                .emit(g -> g.line("radio.addListenFrequency(" + g.in(1) + ")"));
        next(stmt("get_signal", "Get Signal", "Radio", RADIO)).out("SNR dB", PinType.NUMBER).out("Sender", PinType.TEXT)
                .out("Text", PinType.TEXT).out("Level 0-15", PinType.NUMBER)
                .help("The most recent received message and its strength.")
                .emit(g -> {
                    g.line("local _s" + g.id() + " = radio.getSignal()");
                    g.line("local " + g.var(1) + ", " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + " = _s" + g.id() + ".snr, _s" + g.id()
                            + ".sender, _s" + g.id() + ".text, _s" + g.id() + ".level");
                });
        next(stmt("scan", "Spectrum Scan", "Radio", RADIO)).in("Start Hz", PinType.NUMBER, "144M").in("End Hz", PinType.NUMBER, "148M")
                .in("Bins", PinType.NUMBER, "64").out("Powers dBm", PinType.TABLE)
                .help("Received power per bin between the two frequencies. Index 1 is the lowest.")
                .emit(g -> g.line("local " + g.var(1) + " = radio.scan(" + g.in(1) + ", " + g.in(2) + ", " + g.in(3) + ")"));
        next(stmt("find_peak", "Find Peak", "Radio", RADIO)).in("Table", PinType.TABLE).out("Index", PinType.NUMBER).out("Value", PinType.NUMBER)
                .help("The index and value of the largest entry of a table, such as a scan.")
                .emit(g -> {
                    String t = g.in(1);
                    g.line("local _best" + g.id() + ", _bi" + g.id() + " = -1e9, 0");
                    g.line("for _i, _p in ipairs(" + t + ") do if _p > _best" + g.id() + " then _best" + g.id() + ", _bi" + g.id() + " = _p, _i end end");
                    g.line("local " + g.var(1) + ", " + g.var(2) + " = _bi" + g.id() + ", _best" + g.id());
                });
        pure("get_freq", "Get Frequency", "Radio", RADIO).out("Hz", PinType.NUMBER)
                .expr((g, o) -> "radio.getFrequency()");
        pure("bin_freq", "Bin To Frequency", "Radio", RADIO).in("Start Hz", PinType.NUMBER, "144M").in("End Hz", PinType.NUMBER, "148M")
                .in("Bins", PinType.NUMBER, "64").in("Index", PinType.NUMBER, "1").out("Hz", PinType.NUMBER)
                .help("Centre frequency of a Spectrum Scan bin.")
                .expr((g, o) -> "(" + g.in(0) + " + (" + g.in(3) + " - 0.5) * (" + g.in(1) + " - " + g.in(0) + ") / " + g.in(2) + ")");

        // ---- radar (radio with a dish)
        next(stmt("tune_dish", "Tune To Array", "Radar", RADAR))
                .help("Sets the carrier to the centre of the connected phased array. Radar only works inside the array's band, so run this before pulsing.")
                .emit(g -> g.line("radio.tuneToAperture()"));
        next(stmt("pulse", "Radar Pulse", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "512").out("Echoes", PinType.TABLE)
                .help("Fires one pulse along the dish boresight. Needs a dish on the radio. Returns {} when it cannot pulse.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.pulse, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\"radar: \" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");
                });
        next(stmt("foreach_echo", "For Each Echo", "Radar", RADAR)).in("Echoes", PinType.TABLE).out("Each", PinType.EXEC)
                .out("Kind", PinType.TEXT).out("Name", PinType.TEXT).out("Range m", PinType.NUMBER).out("Bearing", PinType.NUMBER)
                .out("Elevation", PinType.NUMBER).out("SNR dB", PinType.NUMBER).out("RCS dBsm", PinType.NUMBER)
                .help("Runs Each once per radar echo, then continues with Next.")
                .emit(g -> {
                    // outputs: Next=0, Each=1, Kind=2 ... RCS=8
                    // declared outside the loop so they stay usable after it (holding the last echo, or empty/0 when none)
                    g.line("local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7) + ", " + g.var(8)
                            + " = \"\", \"\", 0, 0, 0, 0, 0");
                    g.line("for _, _e" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7) + ", " + g.var(8)
                            + " = _e" + g.id() + ".kind, _e" + g.id() + ".name, _e" + g.id() + ".range, _e" + g.id() + ".bearing, _e" + g.id()
                            + ".elevation, _e" + g.id() + ".snr, _e" + g.id() + ".rcsDbsm");
                    g.block("Each");
                    g.line("end");
                });

        next(stmt("detect_blocks", "Detect Blocks", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Resolves single blocks inside the beam (needs a dish or phased array). Narrow beams resolve best. Each hit has block, structure, range, bearing, elevation, snr, x, y, z.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectBlocks, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\"radar: \" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");
                });
        next(stmt("detect_all", "Detect Everything", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Everything in the beam: blocks, sub-levels and entities. Each hit has type (BLOCK, STRUCTURE or ENTITY), block, structure, name, range, bearing, elevation, snr.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectAll, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\"radar: \" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");
                });
        next(stmt("detect_structures", "Detect Structures", "Radar", RADAR)).in("Range blocks", PinType.NUMBER, "256").out("Hits", PinType.TABLE)
                .help("Finds sub-levels and contraptions inside the beam, one hit each, with a name and centre position.")
                .emit(g -> {
                    g.line("local _ok" + g.id() + ", " + g.var(1) + " = pcall(radio.detectStructures, " + g.in(1) + ")");
                    g.line("if not _ok" + g.id() + " then print(\"radar: \" .. tostring(" + g.var(1) + ")) " + g.var(1) + " = {} end");
                });
        next(stmt("foreach_hit", "For Each Hit", "Radar", RADAR)).in("Hits", PinType.TABLE).out("Each", PinType.EXEC)
                .out("Block", PinType.TEXT).out("Structure", PinType.TEXT).out("Range m", PinType.NUMBER).out("Bearing", PinType.NUMBER)
                .out("Elevation", PinType.NUMBER).out("SNR dB", PinType.NUMBER)
                .help("Runs Each once per detected block or structure, then continues with Next. Structure is empty for plain blocks.")
                .emit(g -> {
                    // declared outside the loop so they stay usable after it (holding the last hit, or empty/0 when none)
                    g.line("local " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = \"\", \"\", 0, 0, 0, 0");
                    g.line("for _, _h" + g.id() + " in ipairs(" + g.in(1) + ") do");
                    g.line("  " + g.var(2) + ", " + g.var(3) + ", " + g.var(4) + ", " + g.var(5) + ", " + g.var(6) + ", " + g.var(7)
                            + " = _h" + g.id() + ".block or \"\", _h" + g.id() + ".structure or \"\", _h" + g.id() + ".range, _h" + g.id() + ".bearing, _h" + g.id()
                            + ".elevation, _h" + g.id() + ".snr");
                    g.block("Each");
                    g.line("end");
                });

        // ---- logic and math
        pure("number", "Number", "Math", MATH).in("Value", PinType.NUMBER, "0").out("Value", PinType.NUMBER).expr((g, o) -> g.in(0));
        pure("text", "Text", "Math", MATH).in("Value", PinType.TEXT, "").out("Value", PinType.TEXT).expr((g, o) -> g.in(0));
        pure("math", "Math", "Math", MATH).in("A", PinType.NUMBER, "0").in("Op + - * / % ^", PinType.TEXT, "+").in("B", PinType.NUMBER, "0")
                .out("Result", PinType.NUMBER)
                .expr((g, o) -> {
                    String op = rawOp(g, 1, "+-*/%^", "+");
                    return "(" + g.in(0) + " " + op + " " + g.in(2) + ")";
                });
        pure("compare", "Compare", "Math", MATH).in("A", PinType.NUMBER, "0").in("Op > < >= <= == ~=", PinType.TEXT, ">").in("B", PinType.NUMBER, "0")
                .out("Result", PinType.BOOL)
                .expr((g, o) -> "(" + g.in(0) + " " + rawCompare(g, 1) + " " + g.in(2) + ")");
        pure("logic", "And / Or", "Math", MATH).in("A", PinType.BOOL, "false").in("Op and or", PinType.TEXT, "and").in("B", PinType.BOOL, "false")
                .out("Result", PinType.BOOL)
                .expr((g, o) -> "(" + g.in(0) + (rawIs(g, 1, "or") ? " or " : " and ") + g.in(2) + ")");
        pure("starts_with", "Starts With", "Math", MATH).in("Text", PinType.TEXT, "").in("Prefix", PinType.TEXT, ">>").out("Result", PinType.BOOL)
                .help("True when Text begins with Prefix. Handy for marking relayed messages so a relay does not repeat them.")
                .expr((g, o) -> "(string.sub(" + g.in(0) + ", 1, #" + g.in(1) + ") == " + g.in(1) + ")");
        pure("text_after", "Text Skip", "Math", MATH).in("Text", PinType.TEXT, "").in("Skip", PinType.NUMBER, "1").out("Text", PinType.TEXT)
                .help("Text with the first Skip characters removed, e.g. to strip a tag like A| from a message.")
                .expr((g, o) -> "string.sub(" + g.in(0) + ", " + g.in(1) + " + 1)");
        pure("not", "Not", "Math", MATH).in("A", PinType.BOOL, "false").out("Result", PinType.BOOL).expr((g, o) -> "(not " + g.in(0) + ")");
        pure("join", "Join Text", "Math", MATH).in("A", PinType.TEXT, "").in("B", PinType.TEXT, "").out("Text", PinType.TEXT)
                .expr((g, o) -> "(" + g.in(0) + " .. " + g.in(1) + ")");
        pure("table_index", "Table Item", "Math", MATH).in("Table", PinType.TABLE).in("Index", PinType.NUMBER, "1").out("Item", PinType.ANY)
                .expr((g, o) -> g.in(0) + "[" + g.in(1) + "]");
        pure("table_len", "Table Count", "Math", MATH).in("Table", PinType.TABLE).out("Count", PinType.NUMBER)
                .expr((g, o) -> "#" + g.in(0));

        // ---- variables
        next(stmt("set_var", "Set Variable", "Variables", VAR)).in("Name", PinType.TEXT, "x").in("Value", PinType.ANY, "0")
                .emit(g -> g.line(ident(g.in(1)) + " = " + g.in(2)));
        pure("get_var", "Get Variable", "Variables", VAR).in("Name", PinType.TEXT, "x").out("Value", PinType.ANY)
                .expr((g, o) -> ident(g.in(0)));

        // ---- output
        next(stmt("print", "Print", "Output", IO)).in("Text", PinType.TEXT, "hello").emit(g -> g.line("print(" + g.in(1) + ")"));
        next(stmt("redstone", "Set Redstone", "Output", IO)).in("Side", PinType.TEXT, "top").in("Power 0-15", PinType.NUMBER, "15")
                .emit(g -> g.line("redstone.setAnalogOutput(" + g.in(1) + ", math.max(0, math.min(15, " + g.in(2) + ")))"));

        PeripheralNodes.register();
    }

    /** Operators must be one of a fixed set so a typed constant can never inject code. */
    private static String rawOp(NodeGraph.Gen g, int pin, String allowed, String def) {
        String e = g.in(pin);
        if (e.length() == 3 && e.charAt(0) == '"' && allowed.indexOf(e.charAt(1)) >= 0) return String.valueOf(e.charAt(1));
        return def;
    }

    private static String rawCompare(NodeGraph.Gen g, int pin) {
        String e = g.in(pin);
        for (String op : new String[]{">=", "<=", "==", "~=", ">", "<"}) if (e.equals("\"" + op + "\"")) return op;
        return ">";
    }

    private static boolean rawIs(NodeGraph.Gen g, int pin, String word) {
        return g.in(pin).equals("\"" + word + "\"");
    }

    /** Variable names are reduced to a valid Lua identifier from a quoted constant (wired names are not supported). */
    private static String ident(String quoted) {
        String s = quoted.length() >= 2 && quoted.charAt(0) == '"' ? quoted.substring(1, quoted.length() - 1) : "x";
        s = s.replaceAll("[^A-Za-z0-9_]", "_");
        if (s.isEmpty() || Character.isDigit(s.charAt(0))) s = "v_" + s;
        return "var_" + s;
    }
}
