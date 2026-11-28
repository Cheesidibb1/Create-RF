package com.createrf.nodes;

/** Pin data types of the node editor. EXEC pins carry control flow; ANY connects to every data type. */
public enum PinType {
    EXEC(0xFFFFFF), NUMBER(0x5CD0FF), TEXT(0xFFC857), BOOL(0xFF6B6B), TABLE(0xB48CFF), ANY(0xA0A8B0);

    public final int color;

    PinType(int color) {
        this.color = color;
    }

    public boolean isData() {
        return this != EXEC;
    }

    /** Whether a wire from an output of type {@code from} may feed an input of this type. */
    public boolean accepts(PinType from) {
        if (this == EXEC || from == EXEC) return this == from;
        return this == ANY || from == ANY || this == from || this == TEXT;
    }
}
