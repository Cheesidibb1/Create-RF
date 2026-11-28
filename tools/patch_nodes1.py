import os
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf", "nodes", "NodeTypes.java")
s = open(p, encoding="utf-8").read()

a = s.index('                .help("Pauses until the radio decodes a message')
b = s.index("        // ---- radio")
s = s[:a] + '''                .help("Pauses until the radio decodes a message, then outputs its details.")
                // event args: name, side, sender, text, hz, mode, snr, rssi, clean; outputs: Next=0 Sender=1 Text=2 Frequency=3 SNR=4 RSSI=5 Clean=6
                .emit(g -> g.line("local _, _, " + g.var(1) + ", " + g.var(2) + ", " + g.var(3) + ", _, " + g.var(4) + ", "
                        + g.var(5) + ", " + g.var(6) + " = os.pullEvent(\\"rf_message\\")"));

''' + s[b:]
s = s.replace('.emit(g -> g.line(ident(g.in(0)) + " = " + g.in(1)));', '.emit(g -> g.line(ident(g.in(1)) + " = " + g.in(2)));')
open(p, "w", encoding="utf-8").write(s)
print("ok")
