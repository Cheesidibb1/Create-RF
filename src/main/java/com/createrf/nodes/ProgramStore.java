package com.createrf.nodes;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Programs sent from the node editor, fetched by computers through the radio peripheral. This avoids pasting code into
 * a CC terminal, whose paste packet is size limited.
 */
public final class ProgramStore {
    private static final Map<String, String> PROGRAMS = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> e) {
            return size() > 64;
        }
    };

    private ProgramStore() {}

    public static synchronized void put(String name, String code) {
        PROGRAMS.put(name, code);
    }

    public static synchronized String get(String name) {
        return PROGRAMS.get(name);
    }
}
