package com.createrf.nodes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A node program: nodes, wires and the Lua generator. Control flow follows EXEC wires from "On Start"; data pins are
 * evaluated by inlining pure nodes and by reading the local variables that impure nodes declare.
 */
public final class NodeGraph {
    public static final class Node {
        public final int id;
        public final NodeType type;
        public double x, y;
        public final Map<String, String> values = new LinkedHashMap<>();

        Node(int id, NodeType type, double x, double y) {
            this.id = id;
            this.type = type;
            this.x = x;
            this.y = y;
        }

        public String value(NodeType.Pin p) {
            String v = values.get(p.name());
            return v != null ? v : p.def();
        }
    }

    public record Link(int fromNode, int fromPin, int toNode, int toPin) {}

    public final List<Node> nodes = new ArrayList<>();
    public final List<Link> links = new ArrayList<>();
    private int nextId = 1;

    // ---- editing ------------------------------------------------------------------------------------------------

    public Node add(NodeType t, double x, double y) {
        Node n = new Node(nextId++, t, x, y);
        nodes.add(n);
        return n;
    }

    public Node node(int id) {
        for (Node n : nodes) if (n.id == id) return n;
        return null;
    }

    public void remove(Node n) {
        nodes.remove(n);
        links.removeIf(l -> l.fromNode == n.id || l.toNode == n.id);
    }

    /** Connects output {@code fp} of {@code fn} to input {@code tp} of {@code tn}. Returns false if the types do not fit. */
    public boolean connect(int fn, int fp, int tn, int tp) {
        Node a = node(fn), b = node(tn);
        if (a == null || b == null || fn == tn) return false;
        if (fp >= a.type.out.size() || tp >= b.type.in.size()) return false;
        NodeType.Pin from = a.type.out.get(fp), to = b.type.in.get(tp);
        if (!to.type().accepts(from.type())) return false;
        if (from.type() == PinType.EXEC) links.removeIf(l -> l.fromNode == fn && l.fromPin == fp);
        links.removeIf(l -> l.toNode == tn && l.toPin == tp);
        links.add(new Link(fn, fp, tn, tp));
        return true;
    }

    public void disconnectInput(int node, int pin) {
        links.removeIf(l -> l.toNode == node && l.toPin == pin);
    }

    public void disconnectOutput(int node, int pin) {
        links.removeIf(l -> l.fromNode == node && l.fromPin == pin);
    }

    public Link linkTo(int node, int pin) {
        for (Link l : links) if (l.toNode == node && l.toPin == pin) return l;
        return null;
    }

    public Link linkFrom(int node, int pin) {
        for (Link l : links) if (l.fromNode == node && l.fromPin == pin) return l;
        return null;
    }

    // ---- Lua generation -----------------------------------------------------------------------------------------

    private static final class Out {
        final StringBuilder sb = new StringBuilder();
        int indent;

        void line(String s) {
            sb.append("  ".repeat(indent)).append(s).append('\n');
        }
    }

    /** Per-node generation context handed to node emitters. */
    public final class Gen {
        private final Node node;
        private final Out out;
        private final int depth;

        Gen(Node node, Out out, int depth) {
            this.node = node;
            this.out = out;
            this.depth = depth;
        }

        public int id() {
            return node.id;
        }

        /** Lua expression for input {@code i}: the wired source, or the constant typed on the node. */
        public String in(int i) {
            NodeType.Pin p = node.type.in.get(i);
            Link l = linkTo(node.id, i);
            if (l != null) {
                Node s = node(l.fromNode);
                if (s != null) {
                    String e;
                    if (s.type.pure()) {
                        e = depth > 40 ? "nil" : s.type.expr.expr(new Gen(s, out, depth + 1), l.fromPin);
                    } else {
                        e = "v" + s.id + "_" + l.fromPin;
                    }
                    PinType st = s.type.out.get(l.fromPin).type();
                    if (p.type() == PinType.TEXT && st != PinType.TEXT) e = "tostring(" + e + ")";
                    return e;
                }
            }
            return literal(p.type(), node.value(p));
        }

        public String var(int outPin) {
            return "v" + node.id + "_" + outPin;
        }

        public void line(String s) {
            out.line(s);
        }

        /** Emits the chain wired to the named exec output, indented one level. */
        public void block(String execOut) {
            Node n = next(execOut);
            out.indent++;
            chain(n, out, depth);
            out.indent--;
        }

        Node next(String execOut) {
            int idx = node.type.outIndex(execOut);
            if (idx < 0) return null;
            Link l = linkFrom(node.id, idx);
            return l == null ? null : node(l.toNode);
        }

        public boolean connected(String execOut) {
            return next(execOut) != null;
        }
    }

    private void chain(Node n, Out out, int depth) {
        int guard = 0;
        while (n != null && guard++ < 1000) {
            if (n.type.emit == null) return;
            Gen g = new Gen(n, out, depth);
            n.type.emit.gen(g);
            n = g.next("Next");
        }
    }

    private static final Pattern NUM = Pattern.compile("-?\\d+(\\.\\d+)?([eE][-+]?\\d+)?");

    public static String literal(PinType t, String raw) {
        if (raw == null) raw = "";
        if (t != PinType.TEXT && t != PinType.ANY) raw = raw.trim();
        switch (t) {
            case NUMBER: {
                double v = parseNumber(raw);
                if (v == Math.rint(v) && Math.abs(v) < 1e15) return String.format(Locale.ROOT, "%d", (long) v);
                return String.format(Locale.ROOT, "%s", new java.math.BigDecimal(v).round(new java.math.MathContext(12)).stripTrailingZeros().toPlainString());
            }
            case BOOL:
                return raw.equalsIgnoreCase("true") || raw.equals("1") ? "true" : "false";
            case TABLE:
                return "{}";
            case ANY:
                if (NUM.matcher(raw).matches()) return raw;
                if (raw.equals("true") || raw.equals("false")) return raw;
                return quote(raw);
            default:
                return quote(raw);
        }
    }

    /** Accepts 146.52M / 7.1k / 2.4G style numbers as well as plain ones; unparsable input becomes 0. */
    public static double parseNumber(String s) {
        s = s.trim();
        if (s.isEmpty()) return 0;
        double mul = 1;
        char c = s.charAt(s.length() - 1);
        if (c == 'k' || c == 'K') mul = 1e3;
        else if (c == 'M') mul = 1e6;
        else if (c == 'G' || c == 'g') mul = 1e9;
        if (mul != 1) s = s.substring(0, s.length() - 1);
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v * mul : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '\\' -> b.append("\\\\");
                case '"' -> b.append("\\\"");
                case '\n' -> b.append("\\n");
                case '\r' -> { }
                default -> b.append(ch);
            }
        }
        return b.append('"').toString();
    }

    public String generate() {
        Out out = new Out();
        out.line("-- Generated by the Create RF node editor");
        out.line("local radio = peripheral.find(\"rf_radio\")");
        out.line("if not radio then error(\"attach a Create RF radio next to this computer\") end");
        out.line("");
        boolean any = false;
        for (Node n : nodes) {
            if (n.type.pure() || n.type.in.stream().anyMatch(p -> p.type() == PinType.EXEC)) continue;
            any = true;
            chain(n, out, 0);
            out.line("");
        }
        if (!any) out.line("-- Add an \"On Start\" node and wire a flow to it.");
        return out.sb.toString();
    }

    /**
     * One-line version for pasting: CC: Tweaked's terminal only accepts the first line of a paste, so comment lines
     * are dropped and the rest joined with spaces. Generated strings escape newlines, so this is safe.
     */
    public String generateOneLine() {
        StringBuilder sb = new StringBuilder();
        for (String line : generate().split("\n")) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("--")) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    // ---- persistence --------------------------------------------------------------------------------------------

    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        JsonArray ns = new JsonArray();
        for (Node n : nodes) {
            JsonObject o = new JsonObject();
            o.addProperty("id", n.id);
            o.addProperty("type", n.type.id);
            o.addProperty("x", n.x);
            o.addProperty("y", n.y);
            JsonObject vals = new JsonObject();
            n.values.forEach(vals::addProperty);
            o.add("values", vals);
            ns.add(o);
        }
        root.add("nodes", ns);
        JsonArray ls = new JsonArray();
        for (Link l : links) {
            JsonObject o = new JsonObject();
            o.addProperty("fn", l.fromNode);
            o.addProperty("fp", l.fromPin);
            o.addProperty("tn", l.toNode);
            o.addProperty("tp", l.toPin);
            ls.add(o);
        }
        root.add("links", ls);
        return root;
    }

    public static NodeGraph fromJson(JsonObject root) {
        NodeGraph g = new NodeGraph();
        int max = 0;
        for (JsonElement e : root.getAsJsonArray("nodes")) {
            JsonObject o = e.getAsJsonObject();
            NodeType t = NodeTypes.byId(o.get("type").getAsString());
            if (t == null) continue;
            Node n = new Node(o.get("id").getAsInt(), t, o.get("x").getAsDouble(), o.get("y").getAsDouble());
            if (o.has("values")) o.getAsJsonObject("values").entrySet().forEach(en -> n.values.put(en.getKey(), en.getValue().getAsString()));
            g.nodes.add(n);
            max = Math.max(max, n.id);
        }
        g.nextId = max + 1;
        for (JsonElement e : root.getAsJsonArray("links")) {
            JsonObject o = e.getAsJsonObject();
            g.connect(o.get("fn").getAsInt(), o.get("fp").getAsInt(), o.get("tn").getAsInt(), o.get("tp").getAsInt());
        }
        return g;
    }
}
