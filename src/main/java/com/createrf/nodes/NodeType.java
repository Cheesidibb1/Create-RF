package com.createrf.nodes;

import java.util.ArrayList;
import java.util.List;

/** Definition of one kind of node: its pins and how it turns into Lua. */
public final class NodeType {
    public record Pin(String name, PinType type, String def) {}

    /** Emits Lua statements for an impure node (and recurses into its exec outputs through the context). */
    @FunctionalInterface
    public interface Emit {
        void gen(NodeGraph.Gen g);
    }

    /** Produces a Lua expression for output {@code out} of a pure node. */
    @FunctionalInterface
    public interface Expr {
        String expr(NodeGraph.Gen g, int out);
    }

    public final String id;
    public final String title;
    public final String category;
    public final int color;
    public final List<Pin> in = new ArrayList<>();
    public final List<Pin> out = new ArrayList<>();
    public Emit emit;
    public Expr expr;
    public String help = "";

    public NodeType(String id, String title, String category, int color) {
        this.id = id;
        this.title = title;
        this.category = category;
        this.color = color;
    }

    public boolean pure() {
        return expr != null;
    }

    public NodeType in(String name, PinType t, String def) {
        in.add(new Pin(name, t, def));
        return this;
    }

    public NodeType in(String name, PinType t) {
        return in(name, t, "");
    }

    public NodeType out(String name, PinType t) {
        out.add(new Pin(name, t, ""));
        return this;
    }

    public NodeType help(String h) {
        this.help = h;
        return this;
    }

    public NodeType emit(Emit e) {
        this.emit = e;
        return this;
    }

    public NodeType expr(Expr e) {
        this.expr = e;
        return this;
    }

    /** Index of the first output pin with this name, or -1. */
    public int outIndex(String name) {
        for (int i = 0; i < out.size(); i++) if (out.get(i).name().equals(name)) return i;
        return -1;
    }
}
