package com.createrf.nodes;

import com.createrf.nodes.NodeGraph.Node;

/** Ready-made graphs for the editor's Example button. */
public final class NodeExamples {
    public static final String[] NAMES = {"Message logger", "Radar sweep logger", "Band scanner", "Signal monitor"};

    private NodeExamples() {}

    private static Node n(NodeGraph g, String type, double x, double y) {
        return g.add(NodeTypes.byId(type), x, y);
    }

    public static NodeGraph build(int which) {
        NodeGraph g = new NodeGraph();
        switch (which % NAMES.length) {
            case 0 -> {
                Node start = n(g, "start", 20, 20);
                Node freq = n(g, "set_freq", 170, 20);
                Node loop = n(g, "forever", 340, 20);
                Node wait = n(g, "wait_message", 510, 20);
                Node join = n(g, "join", 510, 160);
                Node print = n(g, "print", 680, 20);
                freq.values.put("Hz", "146.52M");
                join.values.put("A", "radio: ");
                g.connect(start.id, 0, freq.id, 0);
                g.connect(freq.id, 0, loop.id, 0);
                g.connect(loop.id, 0, wait.id, 0);
                g.connect(wait.id, 0, print.id, 0);
                g.connect(wait.id, 2, join.id, 1);
                g.connect(join.id, 0, print.id, 1);
            }
            case 1 -> {
                Node start = n(g, "start", 20, 20);
                Node freq = n(g, "tune_dish", 170, 20);
                Node loop = n(g, "forever", 340, 20);
                Node pulse = n(g, "pulse", 510, 20);
                Node each = n(g, "foreach_echo", 680, 20);
                Node join = n(g, "join", 680, 210);
                Node print = n(g, "print", 880, 20);
                loop.values.put("Delay (s)", "0.25");
                join.values.put("A", "echo ");
                g.connect(start.id, 0, freq.id, 0);
                g.connect(freq.id, 0, loop.id, 0);
                g.connect(loop.id, 0, pulse.id, 0);
                g.connect(pulse.id, 0, each.id, 0);
                g.connect(pulse.id, 1, each.id, 1);
                g.connect(each.id, 1, print.id, 0);
                g.connect(each.id, 3, join.id, 1);
                g.connect(join.id, 0, print.id, 1);
            }
            case 3 -> {
                // live signal meter on a monitor: text readout plus a progress bar
                Node start = n(g, "start", 20, 20);
                Node clear = n(g, "mon_clear", 170, 20);
                Node loop = n(g, "forever", 340, 20);
                Node sig = n(g, "get_signal", 510, 20);
                Node write = n(g, "mon_write", 690, 20);
                Node bar = n(g, "mon_bar", 890, 20);
                Node join = n(g, "join", 690, 230);
                Node math = n(g, "math", 510, 230);
                loop.values.put("Delay (s)", "0.5");
                join.values.put("A", "Signal level: ");
                math.values.put("Op + - * / % ^", "/");
                math.values.put("B", "15");
                write.values.put("Y", "1");
                bar.values.put("Y", "3");
                g.connect(start.id, 0, clear.id, 0);
                g.connect(clear.id, 0, loop.id, 0);
                g.connect(loop.id, 0, sig.id, 0);
                g.connect(sig.id, 0, write.id, 0);
                g.connect(write.id, 0, bar.id, 0);
                g.connect(sig.id, 4, join.id, 1);
                g.connect(join.id, 0, write.id, 4);
                g.connect(sig.id, 4, math.id, 0);
                g.connect(math.id, 0, bar.id, 5);
            }
            default -> {
                Node start = n(g, "start", 20, 20);
                Node loop = n(g, "forever", 170, 20);
                Node scan = n(g, "scan", 340, 20);
                Node peak = n(g, "find_peak", 520, 20);
                Node hz = n(g, "bin_freq", 520, 190);
                Node join = n(g, "join", 700, 190);
                Node print = n(g, "print", 700, 20);
                scan.values.put("Start Hz", "144M");
                scan.values.put("End Hz", "148M");
                scan.values.put("Bins", "64");
                hz.values.put("Start Hz", "144M");
                hz.values.put("End Hz", "148M");
                hz.values.put("Bins", "64");
                join.values.put("A", "strongest at ");
                g.connect(start.id, 0, loop.id, 0);
                g.connect(loop.id, 0, scan.id, 0);
                g.connect(scan.id, 0, peak.id, 0);
                g.connect(scan.id, 1, peak.id, 1);
                g.connect(peak.id, 0, print.id, 0);
                g.connect(peak.id, 1, hz.id, 3);
                g.connect(hz.id, 0, join.id, 1);
                g.connect(join.id, 0, print.id, 1);
            }
        }
        return g;
    }
}
